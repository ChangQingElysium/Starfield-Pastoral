package com.stardew.craft.npc.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.content.DefinitionDiagnostic;
import com.stardew.craft.api.v1.npc.StardewNpcGiftTastePatchDefinition;
import com.stardew.craft.api.v1.world.StardewWorldAnchor;
import com.stardew.craft.npc.runtime.NpcLocationGraph;
import com.stardew.craft.world.WorldAnchorRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Data-driven manager for NPC/story resources.
 *
 * Expected folder layout:
 * - data/stardewcraft/npc/capabilities/*.json
 * - data/stardewcraft/npc/dialogue/*.json
 * - data/stardewcraft/npc/schedules/*.json
 * - data/stardewcraft/npc/tastes/*.json
 * - data/stardewcraft/npc/events/*.json
 */
public final class NpcDataManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private NpcDataManager() {
    }

    public static final class ReloadListener extends SimpleJsonResourceReloadListener {
        public ReloadListener() {
            super(GSON, "npc");
        }

        @Override
        @SuppressWarnings("null")
        protected void apply(Map<ResourceLocation, JsonElement> objects,
                             ResourceManager resourceManager,
                             ProfilerFiller profiler) {
            Map<String, NpcCapabilityProfile> capabilities =
                    new LinkedHashMap<>();
            Map<String, JsonObject> dialogues = new LinkedHashMap<>();
            Map<String, JsonObject> schedules = new LinkedHashMap<>();
            Map<String, JsonObject> tastes = new LinkedHashMap<>();
            Map<String, JsonObject> events = new LinkedHashMap<>();
            Map<String, ResourceLocation> capabilitySources =
                    new LinkedHashMap<>();
            Map<String, ResourceLocation> dialogueSources =
                    new LinkedHashMap<>();
            Map<String, ResourceLocation> scheduleSources =
                    new LinkedHashMap<>();
            Map<String, ResourceLocation> tasteSources =
                    new LinkedHashMap<>();
            Map<String, ResourceLocation> eventSources =
                    new LinkedHashMap<>();
            Set<String> locationMappings = new HashSet<>();
            Map<String, String> locationAliases = new HashMap<>();
            Map<String, NpcLocationAnchor> locationAnchors = new HashMap<>();
            Map<ResourceLocation, StardewNpcGiftTastePatchDefinition>
                    tastePatches = new LinkedHashMap<>();
            Map<ResourceLocation, String> tastePatchSources =
                    new LinkedHashMap<>();
            List<DefinitionDiagnostic> tastePatchDiagnostics =
                    new ArrayList<>();

            for (Map.Entry<ResourceLocation, JsonElement> entry :
                    objects.entrySet().stream()
                            .sorted(Map.Entry.comparingByKey(
                                    Comparator.comparing(
                                            ResourceLocation::toString)))
                            .toList()) {
                ResourceLocation id = entry.getKey();
                JsonElement element = entry.getValue();
                if (element == null || !element.isJsonObject()) {
                    // Other loaders also own resources below npc/ (e.g. friendship_gift_mail is an array).
                    String category=id.getPath().split("/",2)[0];
                    if(Set.of("taste_patches","capabilities","location_mappings","dialogue","schedules","tastes","events").contains(category)) {
                        StardewCraft.LOGGER.error("Rejected NPC reload: {}: expected an object",id);
                        return;
                    }
                    continue;
                }

                try {
                String path = id.getPath();
                JsonObject root = element.getAsJsonObject();
                String lowerPath = path.toLowerCase(Locale.ROOT);

                if (lowerPath.startsWith("taste_patches/")) {
                    NpcGiftTastePatchData.decode(
                            id,
                            root,
                            GSON,
                            tastePatches,
                            tastePatchSources,
                            tastePatchDiagnostics);
                    continue;
                }
                if (lowerPath.startsWith("capabilities/")) {
                    parseCapabilities(
                            root,
                            capabilities,
                            capabilitySources,
                            id,
                            tastePatchDiagnostics);
                    continue;
                }
                if (lowerPath.startsWith("location_mappings/")) {
                    parseLocationMappings(root, locationMappings, locationAliases, locationAnchors);
                    continue;
                }
                if (lowerPath.startsWith("dialogue/")) {
                    String npcId = extractNpcId(id, path, root, "npc_id");
                    if (npcId != null) {
                        putUniqueDocument(
                                "dialogue",
                                npcId,
                                root.deepCopy(),
                                id,
                                dialogues,
                                dialogueSources,
                                tastePatchDiagnostics);
                    }
                    continue;
                }
                if (lowerPath.startsWith("schedules/")) {
                    String npcId = extractNpcId(id, path, root, "npc_id");
                    if (npcId != null) {
                        putUniqueDocument(
                                "schedule",
                                npcId,
                                root.deepCopy(),
                                id,
                                schedules,
                                scheduleSources,
                                tastePatchDiagnostics);
                    }
                    continue;
                }
                if (lowerPath.startsWith("tastes/")) {
                    String npcId = extractNpcId(id, path, root, "npc_id");
                    if (npcId != null) {
                        putUniqueDocument(
                                "gift taste",
                                npcId,
                                filterTastesWithDiagnostics(npcId, root),
                                id,
                                tastes,
                                tasteSources,
                                tastePatchDiagnostics);
                    }
                    continue;
                }
                if (lowerPath.startsWith("events/")) {
                    String eventId = extractNpcId(id, path, root, "event_id");
                    if (eventId != null) {
                        putUniqueDocument(
                                "event",
                                eventId,
                                root.deepCopy(),
                                id,
                                events,
                                eventSources,
                                tastePatchDiagnostics);
                    }
                }
                } catch(RuntimeException invalid) {
                    StardewCraft.LOGGER.error("Rejected NPC reload: {}: {}",id,invalid.getMessage());
                    return;
                }
            }

            if (locationMappings.isEmpty()) {
                locationMappings.add("town");
            }

            Map<String, JsonObject> filteredSchedules = new HashMap<>();
            for (Map.Entry<String, JsonObject> entry : schedules.entrySet()) {
                try {
                    JsonObject filtered=NpcContentFilter.filterSchedules(entry.getValue(), locationMappings);
                    NpcScheduleCompiler.compile(filtered);
                    filteredSchedules.put(entry.getKey(),filtered);
                } catch (RuntimeException invalid) {
                    StardewCraft.LOGGER.error("Rejected NPC reload: invalid schedule {}: {}",entry.getKey(),invalid.getMessage());
                    return;
                }
            }

            Map<ResourceLocation, StardewWorldAnchor> legacyAnchors;
            try {
                NpcActivityCatalog.compile(events);
                NpcRoutePoints.compile(events);
                NpcRouteDataValidation.validate(events);
                legacyAnchors=legacyRouteAnchors(events);
                com.stardew.craft.npc.runtime.NpcQuestionAuthority.validate(events);
                com.stardew.craft.npc.runtime.NpcMotionProfile.compile(events);
                com.stardew.craft.npc.runtime.NpcNavigationPolicy.decode(events.get("npc_runtime"));
                com.stardew.craft.npc.runtime.NpcTravelStatus.decode(events.get("npc_runtime"));
            } catch (RuntimeException invalid) {
                StardewCraft.LOGGER.error("Rejected NPC reload: {}",invalid.getMessage());
                return;
            }

            applyTastePatches(
                    tastes,
                    tastePatches.entrySet().stream()
                            .sorted(Comparator
                                    .<Map.Entry<ResourceLocation,
                                            StardewNpcGiftTastePatchDefinition>>
                                            comparingInt(patch ->
                                                    patch.getValue()
                                                            .priority())
                                    .thenComparing(patch ->
                                            patch.getKey().toString()))
                            .toList(),
                    tastePatchDiagnostics);
            var tastePatchResult = NpcGiftTastePatchData.apply(
                    tastePatches,
                    tastePatchSources,
                    tastePatchDiagnostics);
            for (DefinitionDiagnostic diagnostic :
                    tastePatchResult.diagnostics()) {
                if (diagnostic.severity()
                        == DefinitionDiagnostic.Severity.ERROR) {
                    StardewCraft.LOGGER.error(
                            "[NPC data] {}",
                            diagnostic.message());
                } else {
                    StardewCraft.LOGGER.warn(
                            "[NPC data] {}",
                            diagnostic.message());
                }
            }
            if (!tastePatchResult.accepted()) {
                StardewCraft.LOGGER.error(
                        "[NPC data] Rejected reload; keeping "
                                + "the previous NPC snapshot");
                return;
            }

            NpcDataRegistry.replaceAll(capabilities, dialogues, filteredSchedules, tastes, events,
                    locationMappings, locationAliases, locationAnchors);
            WorldAnchorRegistry.replaceLegacyNpcAnchors(legacyAnchors);
            StardewCraft.LOGGER.info(
                    "[WorldAnchors] Projected {} legacy NPC route points",
                    legacyAnchors.size());
            NpcLocationGraph.reload();
            NpcDataDiagnostics.validateAndLog(capabilities, dialogues, filteredSchedules, tastes);
            StardewCraft.LOGGER.info(
                    "[NPC taste patches] Applied {} patches",
                    tastePatches.size());

        }

        static void putUniqueDocument(
                String kind,
                String logicalId,
                JsonObject document,
                ResourceLocation source,
                Map<String, JsonObject> output,
                Map<String, ResourceLocation> sources,
                List<DefinitionDiagnostic> diagnostics
        ) {
            ResourceLocation previous = sources.putIfAbsent(
                    logicalId, source);
            if (previous != null) {
                diagnostics.add(DefinitionDiagnostic.error(
                        source,
                        ResourceLocation.tryParse(logicalId),
                        "Duplicate NPC " + kind + " logical ID "
                                + logicalId + " from " + previous
                                + " and " + source));
                return;
            }
            output.put(logicalId, document);
        }

        static void applyTastePatches(
                Map<String, JsonObject> tastes,
                List<Map.Entry<ResourceLocation,
                        StardewNpcGiftTastePatchDefinition>> patches,
                List<DefinitionDiagnostic> diagnostics
        ) {
            for (var patchEntry : patches) {
                ResourceLocation patchId = patchEntry.getKey();
                StardewNpcGiftTastePatchDefinition patch =
                        patchEntry.getValue();
                String targetKey = storageKey(patch.npc());
                JsonObject target = tastes.get(targetKey);
                if (target == null) {
                    if (patch.required()) {
                        diagnostics.add(DefinitionDiagnostic.error(
                                patchId,
                                patch.npc(),
                                "Unknown NPC gift taste target "
                                        + patch.npc()));
                    }
                    continue;
                }
                if (!validatePatchItems(
                        patchId, patch, diagnostics)) {
                    continue;
                }
                JsonObject patched = target.deepCopy();
                for (String category :
                        StardewNpcGiftTastePatchDefinition.CATEGORIES) {
                    LinkedHashSet<String> items =
                            readTasteItems(patched, category);
                    patch.remove()
                            .getOrDefault(category, List.of())
                            .stream()
                            .map(ResourceLocation::toString)
                            .forEach(items::remove);
                    patch.add()
                            .getOrDefault(category, List.of())
                            .stream()
                            .map(ResourceLocation::toString)
                            .forEach(items::add);
                    JsonArray encoded = new JsonArray();
                    items.forEach(encoded::add);
                    patched.add(category, encoded);
                }
                tastes.put(targetKey, patched);
            }
        }

        private static boolean validatePatchItems(
                ResourceLocation patchId,
                StardewNpcGiftTastePatchDefinition patch,
                List<DefinitionDiagnostic> diagnostics
        ) {
            boolean valid = true;
            LinkedHashSet<ResourceLocation> referenced =
                    new LinkedHashSet<>();
            patch.add().values().forEach(referenced::addAll);
            patch.remove().values().forEach(referenced::addAll);
            for (ResourceLocation itemId : referenced) {
                if (!BuiltInRegistries.ITEM.containsKey(itemId)) {
                    diagnostics.add(DefinitionDiagnostic.error(
                            patchId,
                            patch.npc(),
                            "Unknown NPC gift taste item " + itemId));
                    valid = false;
                }
            }
            return valid;
        }

        private static LinkedHashSet<String> readTasteItems(
                JsonObject target,
                String category
        ) {
            LinkedHashSet<String> items = new LinkedHashSet<>();
            if (!target.has(category)
                    || !target.get(category).isJsonArray()) {
                return items;
            }
            for (JsonElement item :
                    target.getAsJsonArray(category)) {
                if (item.isJsonPrimitive()) {
                    items.add(item.getAsString()
                            .trim().toLowerCase(Locale.ROOT));
                }
            }
            return items;
        }

        private static String storageKey(ResourceLocation npcId) {
            return StardewCraft.MODID.equals(npcId.getNamespace())
                    ? npcId.getPath()
                    : npcId.toString();
        }

        static Map<ResourceLocation, StardewWorldAnchor> legacyRouteAnchors(
                Map<String, JsonObject> events
        ) {
            Map<ResourceLocation, StardewWorldAnchor> anchors =
                    new HashMap<>();
            ResourceLocation scheduleRole =
                    ResourceLocation.fromNamespaceAndPath(
                            StardewCraft.MODID, "npc_schedule");
            for (Map.Entry<String, JsonObject> event : events.entrySet()) {
                String eventId = event.getKey();
                if (!eventId.equals("npc_route_points")
                        && !eventId.endsWith(":npc_route_points")) {
                    continue;
                }
                JsonObject root = event.getValue();
                if (!root.has("points")
                        || !root.get("points").isJsonObject()) {
                    continue;
                }
                String namespace = eventId.indexOf(':') >= 0
                        ? eventId.substring(0, eventId.indexOf(':'))
                        : StardewCraft.MODID;
                for (Map.Entry<String, JsonElement> point
                        : root.getAsJsonObject("points").entrySet()) {
                    if (!point.getValue().isJsonObject()) {
                        continue;
                    }
                    JsonObject object = point.getValue().getAsJsonObject();
                    // Instance-local points acquire world coordinates from their schedule owner.
                    if (object.has("relative_to") || !object.has("x")
                            || !object.has("y")
                            || !object.has("z")) {
                        continue;
                    }
                    ResourceLocation pointId =
                            point.getKey().indexOf(':') >= 0
                                    ? ResourceLocation.tryParse(
                                            point.getKey().toLowerCase(
                                                    Locale.ROOT))
                                    : ResourceLocation.tryBuild(
                                            namespace,
                                            point.getKey().toLowerCase(
                                                    Locale.ROOT));
                    if (pointId == null) {
                        continue;
                    }
                    ResourceLocation dimension =
                            object.has("dimension")
                                    ? ResourceLocation.tryParse(
                                            object.get("dimension")
                                                    .getAsString())
                                    : ResourceLocation.fromNamespaceAndPath(
                                            StardewCraft.MODID,
                                            "stardew_valley");
                    if (dimension == null) {
                        continue;
                    }
                    boolean indoor = readBoolean(
                            object, "indoor", false);
                    ResourceLocation locationId =
                            object.has("location")
                                    ? ResourceLocation.tryParse(
                                            object.get("location")
                                                    .getAsString())
                                    : null;
                    boolean exact = readBoolean(object, "exact_position", false);
                    double x = object.get("x").getAsDouble();
                    double y = object.get("y").getAsDouble();
                    double z = object.get("z").getAsDouble();
                    if (!exact) {
                        x = centerLegacyAxis(x);
                        z = centerLegacyAxis(z);
                    }
                    anchors.put(pointId, new StardewWorldAnchor(
                            pointId,
                            dimension,
                            new Vec3(x, y, z),
                            object.has("yaw")
                                    ? object.get("yaw").getAsFloat()
                                    : 0.0F,
                            indoor,
                            readBoolean(
                                    object,
                                    "use_ground_height",
                                    false),
                            locationId,
                            Set.of(scheduleRole)));
                }
            }
            return Map.copyOf(anchors);
        }

        private static double centerLegacyAxis(double value) {
            return Math.rint(value) == value ? value + 0.5D : value;
        }

        private static String extractNpcId(ResourceLocation source, JsonObject root,
                                           String preferredKey) {
            String explicit = readString(root, preferredKey);
            if (explicit != null && !explicit.isBlank()) {
                return namespacedContentId(explicit, source);
            }
            return null;
        }

        private static String extractNpcId(ResourceLocation source, String path, JsonObject root,
                                           String preferredKey) {
            String explicit = extractNpcId(source, root, preferredKey);
            if (explicit != null) {
                return explicit;
            }

            String fileName = path;
            int slash = fileName.lastIndexOf('/');
            if (slash >= 0 && slash < fileName.length() - 1) {
                fileName = fileName.substring(slash + 1);
            }
            if (fileName.endsWith(".json")) {
                fileName = fileName.substring(0, fileName.length() - 5);
            }
            if (fileName.isBlank()) {
                return null;
            }
            return namespacedContentId(fileName, source);
        }

        private static void parseCapabilities(JsonObject root,
                                              Map<String, NpcCapabilityProfile> output,
                                              Map<String, ResourceLocation> sources,
                                              ResourceLocation resourceId,
                                              List<DefinitionDiagnostic> diagnostics) {
            if (!root.has("npcs") || !root.get("npcs").isJsonArray()) {
                return;
            }

            JsonArray npcs = root.getAsJsonArray("npcs");
            for (JsonElement element : npcs) {
                if (!element.isJsonObject()) {
                    continue;
                }

                JsonObject obj = element.getAsJsonObject();
                String npcId = readString(obj, "id");
                if (npcId == null || npcId.isBlank()) {
                    continue;
                }
                npcId = namespacedContentId(npcId, resourceId);

                boolean implemented = readBoolean(obj, "implemented", false);
                boolean pathingEnabled = readBoolean(obj, "pathing_enabled", true);
                String animationProfile = readString(obj, "animation_profile");
                if (animationProfile == null || animationProfile.isBlank()) {
                    animationProfile = NpcCapabilityProfile.ANIM_IDLE_WALK;
                }

                int age = readInt(obj, "age", NpcCapabilityProfile.AGE_ADULT);
                int manners = readInt(obj, "manners", NpcCapabilityProfile.MANNERS_NEUTRAL);
                int socialAnxiety = readInt(obj, "social_anxiety", NpcCapabilityProfile.SOCIAL_OUTGOING);
                int optimism = readInt(obj, "optimism", NpcCapabilityProfile.OPTIMISM_POSITIVE);
                int gender = readInt(obj, "gender", NpcCapabilityProfile.GENDER_MALE);
                boolean datable = readBoolean(obj, "datable", false);

                // 动画检查仅用于客户端动画播放决策，不再禁用服务端寻路。
                // 服务端不一定能加载客户端动画资源文件，不应据此阻断 pathing。
                boolean hasWalkAnimation = NpcAnimationInspector.hasWalkAnimation(npcId.trim().toLowerCase(Locale.ROOT));
                if (pathingEnabled && !hasWalkAnimation) {
                    animationProfile = NpcCapabilityProfile.ANIM_IDLE_ONLY;
                }

                NpcCapabilityProfile profile = new NpcCapabilityProfile(
                    npcId.trim(),
                    implemented,
                    pathingEnabled,
                    animationProfile.trim().toLowerCase(Locale.ROOT),
                    age,
                    manners,
                    socialAnxiety,
                    optimism,
                    gender,
                    datable,
                    obj.has("greeting") ? NpcCapabilityProfile.Greeting.valueOf(
                            obj.get("greeting").getAsString().toUpperCase(java.util.Locale.ROOT))
                            : NpcCapabilityProfile.Greeting.NONE
                );

                ResourceLocation previous = sources.putIfAbsent(
                        profile.npcId(), resourceId);
                if (previous != null) {
                    diagnostics.add(DefinitionDiagnostic.error(
                            resourceId,
                            ResourceLocation.tryParse(profile.npcId()),
                            "Duplicate NPC capability logical ID "
                                    + profile.npcId() + " from "
                                    + previous + " and " + resourceId));
                    continue;
                }
                output.put(profile.npcId(), profile);
            }
        }

        private static String namespacedContentId(String rawId, ResourceLocation source) {
            if (rawId == null || rawId.isBlank()) return null;
            String normalized = rawId.trim().toLowerCase(Locale.ROOT);
            if (normalized.indexOf(':') >= 0 || source == null
                    || StardewCraft.MODID.equals(source.getNamespace())) {
                return normalized;
            }
            return source.getNamespace().toLowerCase(Locale.ROOT) + ":" + normalized;
        }

        private static void parseLocationMappings(JsonObject root,
                                                  Set<String> locations,
                                                  Map<String, String> aliases,
                                                  Map<String, NpcLocationAnchor> anchors) {
            if (!root.has("locations") || !root.get("locations").isJsonArray()) {
                // Continue parsing aliases/anchors if provided.
            }

            if (root.has("locations") && root.get("locations").isJsonArray()) {
                JsonArray arr = root.getAsJsonArray("locations");
                for (JsonElement element : arr) {
                    if (!element.isJsonPrimitive()) {
                        continue;
                    }
                    String location = element.getAsString();
                    if (location == null || location.isBlank()) {
                        continue;
                    }
                    locations.add(location.trim().toLowerCase(Locale.ROOT));
                }
            }

            if (root.has("aliases") && root.get("aliases").isJsonObject()) {
                JsonObject aliasObj = root.getAsJsonObject("aliases");
                for (Map.Entry<String, JsonElement> entry : aliasObj.entrySet()) {
                    if (!entry.getValue().isJsonPrimitive()) {
                        continue;
                    }
                    String from = entry.getKey() == null ? "" : entry.getKey().trim().toLowerCase(Locale.ROOT);
                    String to = entry.getValue().getAsString() == null ? "" : entry.getValue().getAsString().trim().toLowerCase(Locale.ROOT);
                    if (from.isBlank() || to.isBlank()) {
                        continue;
                    }
                    aliases.put(from, to);
                    locations.add(from);
                    locations.add(to);
                }
            }

            if (root.has("anchors") && root.get("anchors").isJsonObject()) {
                JsonObject anchorObj = root.getAsJsonObject("anchors");
                for (Map.Entry<String, JsonElement> entry : anchorObj.entrySet()) {
                    if (!entry.getValue().isJsonObject()) {
                        continue;
                    }

                    String name = entry.getKey() == null ? "" : entry.getKey().trim().toLowerCase(Locale.ROOT);
                    if (name.isBlank()) {
                        continue;
                    }

                    JsonObject obj = entry.getValue().getAsJsonObject();
                    double x = readDouble(obj, "x", 0.0D);
                    double y = readDouble(obj, "y", 0.0D);
                    double z = readDouble(obj, "z", 0.0D);
                    if(!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z))
                        throw new IllegalArgumentException("anchors."+name+": coordinates must be finite");
                    boolean indoor = readBoolean(obj, "indoor", false);
                    boolean useGround = readBoolean(obj, "use_ground_height", !indoor);
                    String portalTarget = readString(obj, "portal_target");
                    boolean useScheduleTileOffset = readBoolean(obj, "use_schedule_tile_offset", false);
                    String outdoorDoorPoint = readString(obj, "outdoor_door_point");
                    String indoorEntryPoint = readString(obj, "indoor_entry_point");
                    String indoorExitPoint = readString(obj, "indoor_exit_point");

                    anchors.put(name, new NpcLocationAnchor(x, y, z, indoor, portalTarget, useGround, useScheduleTileOffset, outdoorDoorPoint, indoorEntryPoint, indoorExitPoint));
                    locations.add(name);
                }
            }
        }

        private static JsonObject filterTastesWithDiagnostics(String npcId, JsonObject source) {
            JsonObject filtered = NpcContentFilter.filterTastes(source);
            logDroppedTasteTokens(npcId, source, filtered, "loved");
            logDroppedTasteTokens(npcId, source, filtered, "liked");
            logDroppedTasteTokens(npcId, source, filtered, "neutral");
            logDroppedTasteTokens(npcId, source, filtered, "disliked");
            logDroppedTasteTokens(npcId, source, filtered, "hated");
            return filtered;
        }

        private static void logDroppedTasteTokens(String npcId,
                                                  JsonObject source,
                                                  JsonObject filtered,
                                                  String category) {
            if (!source.has(category) || !source.get(category).isJsonArray()) {
                return;
            }

            Set<String> kept = new HashSet<>();
            if (filtered.has(category) && filtered.get(category).isJsonArray()) {
                JsonArray keptArray = filtered.getAsJsonArray(category);
                for (JsonElement keptEl : keptArray) {
                    if (!keptEl.isJsonPrimitive()) {
                        continue;
                    }
                    kept.add(keptEl.getAsString().toLowerCase(Locale.ROOT));
                }
            }

            List<String> dropped = new ArrayList<>();
            JsonArray sourceArray = source.getAsJsonArray(category);
            for (JsonElement sourceEl : sourceArray) {
                if (!sourceEl.isJsonPrimitive()) {
                    continue;
                }
                String rawToken = sourceEl.getAsString();
                String resolved = NpcContentFilter.resolveExistingItemId(rawToken);
                if (resolved == null || !kept.contains(resolved.toLowerCase(Locale.ROOT))) {
                    dropped.add(rawToken);
                }
            }

            if (!dropped.isEmpty()) {
            }
        }

        private static String readString(JsonObject obj, String key) {
            if (!obj.has(key) || !obj.get(key).isJsonPrimitive()) {
                return null;
            }
            try {
                return obj.get(key).getAsString();
            } catch (Exception ignored) {
                return null;
            }
        }

        private static boolean readBoolean(JsonObject obj, String key, boolean fallback) {
            if (!obj.has(key) || !obj.get(key).isJsonPrimitive()) {
                return fallback;
            }
            try {
                return obj.get(key).getAsBoolean();
            } catch (Exception ignored) {
                return fallback;
            }
        }

        private static double readDouble(JsonObject obj, String key, double fallback) {
            if (!obj.has(key) || !obj.get(key).isJsonPrimitive()) {
                return fallback;
            }
            try {
                return obj.get(key).getAsDouble();
            } catch (Exception ignored) {
                return fallback;
            }
        }

        private static int readInt(JsonObject obj, String key, int fallback) {
            if (!obj.has(key) || !obj.get(key).isJsonPrimitive()) {
                return fallback;
            }
            try {
                return obj.get(key).getAsInt();
            } catch (Exception ignored) {
                return fallback;
            }
        }
    }
}
