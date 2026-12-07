package com.stardew.craft.integration.jei.archive;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.npc.StardewNpcProfiles;
import com.stardew.craft.mining.MineMonsterNames;
import com.stardew.craft.monster.MonsterSourceLoot;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.subtypes.UidContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Villagers and monsters as JEI ingredients (learned from Lookup Anything: every living thing gets an archive).
 * They show in the ingredient list with our portrait face / our 3D model; R or U on one opens its archive page.
 */
public final class ArchiveBeings {
    public record Villager(String id) {}

    public record Monster(String id) {}

    /** One monster definition of ours: data/stardewcraft/monsters/&lt;id&gt;.json. */
    public record MonsterInfo(String id, String family, boolean mine, int health, int damage, int defense, int experience,
                              List<Drop> drops) {}

    public record Drop(ItemStack stack, double chance) {}

    /** Adventurer's Guild slayer goal (data/stardewcraft/adventurers_guild/monster_slayer_goals.json). */
    public record SlayerGoal(String id, String nameKey, int kills, List<String> tags, ItemStack reward) {}

    public static final IIngredientType<Villager> VILLAGER = () -> Villager.class;
    public static final IIngredientType<Monster> MONSTER = () -> Monster.class;

    private static Map<String, MonsterInfo> monsters;
    private static List<SlayerGoal> goals;
    private static final Map<String, LivingEntity> ENTITIES = new HashMap<>();
    private static final java.util.Set<String> BROKEN = new java.util.HashSet<>();
    private static Object entityLevel;
    private static final Map<String, int[]> TEXTURE_SIZES = new HashMap<>();

    private ArchiveBeings() {
    }

    // ---- lists -------------------------------------------------------------------------------------------

    /** Villagers that have a portrait of ours, in name order. */
    public static List<Villager> villagers() {
        List<String> ids = new ArrayList<>();
        for (ResourceLocation id : StardewNpcProfiles.ids()) {
            var definition = StardewNpcProfiles.resolve(id).orElse(null);
            if (definition == null || !definition.profile().implemented()) continue;
            String path = id.getPath().toLowerCase(Locale.ROOT);
            if (portraitSize(path) != null && !ids.contains(path)) ids.add(path);
        }
        ids.sort(java.util.Comparator.comparing(com.stardew.craft.client.NpcDisplayNames::sortKey));
        return ids.stream().map(Villager::new).toList();
    }

    public static List<Monster> monsterList() {
        return monsters().keySet().stream().map(Monster::new).toList();
    }

    public static Map<String, MonsterInfo> monsters() {
        if (monsters == null) monsters = readMonsters();
        return monsters;
    }

    public static List<SlayerGoal> goals() {
        if (goals == null) goals = readGoals();
        return goals;
    }

    /** The slayer goal this monster counts toward, matched by its sd_mob_ tag (id or family). */
    public static SlayerGoal goalOf(MonsterInfo info) {
        for (SlayerGoal goal : goals()) {
            for (String tag : goal.tags()) {
                String t = tag.startsWith("sd_mob_") ? tag.substring(7) : tag;
                if (t.equals(info.id()) || t.equals(info.family()) || info.id().endsWith("_" + t)
                        || (t.equals("dino") && info.id().equals("pepper_rex"))) return goal;
            }
        }
        return null;
    }

    public static Component villagerName(String id) {
        return ItemArchiveCategory.npcName(id);
    }

    public static Component monsterName(String id) {
        String key = "entity.stardewcraft." + id;
        return I18n.exists(key) ? Component.translatable(key) : MineMonsterNames.displayName(id);
    }

    // ---- drawing -----------------------------------------------------------------------------------------

    public static ResourceLocation portrait(String npcId) {
        return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/portraits/" + npcId + ".png");
    }

    /** Texture size of a portrait sheet (read once from the PNG header), or null when we have none. */
    public static int[] portraitSize(String npcId) {
        return TEXTURE_SIZES.computeIfAbsent(npcId, id -> {
            var resource = Minecraft.getInstance().getResourceManager().getResource(portrait(id));
            if (resource.isEmpty()) return null;
            try (InputStream in = resource.get().open()) {
                byte[] head = in.readNBytes(24);
                if (head.length < 24) return null;
                int w = ((head[16] & 0xFF) << 24) | ((head[17] & 0xFF) << 16) | ((head[18] & 0xFF) << 8) | (head[19] & 0xFF);
                int h = ((head[20] & 0xFF) << 24) | ((head[21] & 0xFF) << 16) | ((head[22] & 0xFF) << 8) | (head[23] & 0xFF);
                return new int[]{w, h};
            } catch (Exception e) {
                return null;
            }
        });
    }

    /** The neutral 64×64 portrait frame, drawn at size×size. */
    public static void drawPortrait(GuiGraphics g, String npcId, int x, int y, int size) {
        int[] tex = portraitSize(npcId);
        if (tex == null) return;
        g.blit(portrait(npcId), x, y, size, size, 0, 0, 64, 64, tex[0], tex[1]);
    }

    /**
     * The villager's little sprite head (the social page mugshot, 16x24): its top 16x16 square at a whole-pixel
     * scale. False when this villager has no mugshot.
     */
    /** A villager's small head (the social-page sprite) in a 16 px box, or the portrait shrunk when there is none. */
    public static void drawFace(GuiGraphics g, String npcId, int x, int y) {
        if (!drawMugshot(g, npcId, x, y, 16)) drawPortrait(g, npcId, x, y, 16);
    }

    public static boolean drawMugshot(GuiGraphics g, String npcId, int x, int y, int size) {
        var display = com.stardew.craft.api.v1.npc.StardewNpcDisplays.resolve(npcId);
        if (display == null || display.mugshotTexture() == null) return false;
        int top = MUGSHOTS.computeIfAbsent(npcId, id -> headTop(display.mugshotTexture()));
        if (top < 0) return false;
        g.blit(display.mugshotTexture(), x, y, size, size, 0, top, 16, 16,
                display.mugshotSheetWidth(), display.mugshotSheetHeight());
        return true;
    }

    /** Mugshot row the 16x16 window starts at: just above the hair, so seated or short villagers keep their face. */
    private static int headTop(ResourceLocation texture) {
        var resource = Minecraft.getInstance().getResourceManager().getResource(texture);
        if (resource.isEmpty()) return -1;
        try (InputStream in = resource.get().open(); var image = com.mojang.blaze3d.platform.NativeImage.read(in)) {
            for (int row = 0; row < image.getHeight(); row++) {
                for (int col = 0; col < Math.min(16, image.getWidth()); col++) {
                    if ((image.getPixelRGBA(col, row) >>> 24) != 0) return Math.max(0, Math.min(Math.min(8, image.getHeight() - 16), row - 1));
                }
            }
            return 0;
        } catch (Exception e) {
            return -1;
        }
    }

    private static final Map<String, Integer> MUGSHOTS = new java.util.concurrent.ConcurrentHashMap<>();

    /** Our monster model, feet at (x, bottom), fitted into a box of the given size. False when it cannot be drawn. */
    public static boolean drawMonster(GuiGraphics g, String id, float x, float bottom, float box) {
        LivingEntity entity = entity(id);
        if (entity == null) return false;
        try {
            float extent = Math.max(0.3f, Math.max(entity.getBbWidth(), entity.getBbHeight()));
            float scale = box / extent;
            Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI).rotateY((float) Math.toRadians(-30));
            Quaternionf camera = new Quaternionf().rotateX((float) Math.toRadians(-10));
            pose.mul(camera);
            entity.setYBodyRot(0);
            entity.setYHeadRot(0);
            entity.setYRot(0);
            entity.setXRot(0);
            InventoryScreen.renderEntityInInventory(g, x, bottom, scale, new Vector3f(), pose, camera, entity);
            return true;
        } catch (RuntimeException e) {
            BROKEN.add(id);
            StardewCraft.LOGGER.debug("Archive: cannot draw monster {}", id, e);
            return false;
        }
    }

    private static LivingEntity entity(String id) {
        var level = Minecraft.getInstance().level;
        if (level == null || BROKEN.contains(id)) return null;
        if (entityLevel != level) {
            ENTITIES.clear();
            entityLevel = level;
        }
        return ENTITIES.computeIfAbsent(id, key -> {
            ResourceLocation rl = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, key);
            if (!BuiltInRegistries.ENTITY_TYPE.containsKey(rl)) {
                BROKEN.add(key);
                return null;
            }
            try {
                EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(rl);
                return type.create(level) instanceof LivingEntity living ? living : null;
            } catch (RuntimeException e) {
                BROKEN.add(key);
                return null;
            }
        });
    }

    // ---- JEI helpers and renderers ----------------------------------------------------------------------

    public static final class VillagerHelper implements IIngredientHelper<Villager> {
        @Override public IIngredientType<Villager> getIngredientType() { return VILLAGER; }
        @Override public String getDisplayName(Villager v) { return villagerName(v.id()).getString(); }
        @Override public String getUniqueId(Villager v, UidContext context) { return "villager:" + v.id(); }
        @Override public ResourceLocation getResourceLocation(Villager v) { return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "villager/" + v.id()); }
        @Override public Villager copyIngredient(Villager v) { return v; }
        @Override public String getErrorInfo(Villager v) { return v == null ? "null villager" : "villager " + v.id(); }
    }

    public static final class MonsterHelper implements IIngredientHelper<Monster> {
        @Override public IIngredientType<Monster> getIngredientType() { return MONSTER; }
        @Override public String getDisplayName(Monster m) { return monsterName(m.id()).getString(); }
        @Override public String getUniqueId(Monster m, UidContext context) { return "monster:" + m.id(); }
        @Override public ResourceLocation getResourceLocation(Monster m) { return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "monster/" + m.id()); }
        @Override public Monster copyIngredient(Monster m) { return m; }
        @Override public String getErrorInfo(Monster m) { return m == null ? "null monster" : "monster " + m.id(); }
    }

    public static final class VillagerRenderer implements IIngredientRenderer<Villager> {
        @Override public void render(GuiGraphics g, Villager v) {
            if (!drawMugshot(g, v.id(), 0, 0, 16)) drawPortrait(g, v.id(), 0, 0, 16); // like the social page
        }

        @Override public List<Component> getTooltip(Villager v, TooltipFlag flag) {
            return List.of(villagerName(v.id()), ItemArchiveCategory.tr("villager").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }

    public static final class MonsterRenderer implements IIngredientRenderer<Monster> {
        @Override public void render(GuiGraphics g, Monster m) {
            if (!drawMonster(g, m.id(), 8, 15, 14)) {
                MonsterInfo info = monsters().get(m.id());
                if (info != null && !info.drops().isEmpty()) g.renderItem(info.drops().get(0).stack(), 0, 0);
            }
        }

        @Override public List<Component> getTooltip(Monster m, TooltipFlag flag) {
            return List.of(monsterName(m.id()), ItemArchiveCategory.tr("monster").withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }

    // ---- data --------------------------------------------------------------------------------------------

    private static Map<String, MonsterInfo> readMonsters() {
        Map<String, MonsterInfo> out = new LinkedHashMap<>();
        for (String id : monsterIds()) {
            JsonObject json = json("/data/stardewcraft/monsters/" + id + ".json");
            if (json == null) continue;
            List<Drop> drops = new ArrayList<>();
            if (json.has("drops")) {
                for (JsonElement element : json.getAsJsonArray("drops")) {
                    JsonObject drop = element.getAsJsonObject();
                    String raw = drop.get("item").getAsString();
                    ItemStack stack;
                    try {
                        stack = raw.startsWith("-")
                                ? MonsterSourceLoot.item(raw.equals("-4") ? "382" : raw.equals("-6") ? "384" : raw.substring(1), 1)
                                : new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(raw)));
                    } catch (RuntimeException e) {
                        continue;
                    }
                    if (!stack.isEmpty()) drops.add(new Drop(stack, drop.get("chance").getAsDouble()));
                }
            }
            out.put(id, new MonsterInfo(id, string(json, "family", id), json.has("mine_monster") && json.get("mine_monster").getAsBoolean(),
                    integer(json, "health"), integer(json, "damage"), integer(json, "resilience"), integer(json, "experience"), List.copyOf(drops)));
        }
        return out;
    }

    private static List<SlayerGoal> readGoals() {
        List<SlayerGoal> out = new ArrayList<>();
        JsonElement root = jsonElement("/data/stardewcraft/adventurers_guild/monster_slayer_goals.json");
        if (root == null || !root.isJsonArray()) return out;
        for (JsonElement element : root.getAsJsonArray()) {
            try {
                JsonObject goal = element.getAsJsonObject();
                List<String> tags = new ArrayList<>();
                goal.getAsJsonArray("monster_tags").forEach(t -> tags.add(t.getAsString()));
                ItemStack reward = ItemStack.EMPTY;
                if (goal.has("rewards")) {
                    for (JsonElement r : goal.getAsJsonArray("rewards")) {
                        JsonObject data = r.getAsJsonObject().getAsJsonObject("data");
                        if (data != null && data.has("item")) {
                            reward = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(data.get("item").getAsString())));
                            break;
                        }
                    }
                }
                out.add(new SlayerGoal(goal.get("id").getAsString(), string(goal, "translation_key", ""), goal.get("required_kills").getAsInt(),
                        List.copyOf(tags), reward));
            } catch (RuntimeException e) {
                StardewCraft.LOGGER.debug("Archive: skipping slayer goal", e);
            }
        }
        return out;
    }

    private static List<String> monsterIds() {
        List<String> ids = jsonNames("/data/" + StardewCraft.MODID + "/monsters/green_slime.json");
        if (ids.isEmpty()) ids.addAll(new java.util.TreeSet<>(MineMonsterNames.ALL_IDS));
        return ids;
    }

    /** Names (without .json) of the JSON files beside a known file on our own class path; empty if not listable. */
    static List<String> jsonNames(String knownFile) {
        List<String> ids = new ArrayList<>();
        try {
            // Locate the folder from a known file on our own class path: works for NeoForge and Fabric, jar or folder.
            java.net.URI uri = java.util.Objects.requireNonNull(ArchiveBeings.class.getResource(knownFile)).toURI();
            Path file;
            try {
                file = Path.of(uri);
            } catch (java.nio.file.FileSystemNotFoundException e) {
                java.nio.file.FileSystems.newFileSystem(uri, java.util.Map.of());
                file = Path.of(uri);
            }
            Path dir = file.getParent();
            try (var files = Files.list(dir)) {
                files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json")).sorted()
                        .forEach(n -> ids.add(n.substring(0, n.length() - 5)));
            }
        } catch (Exception e) {
            StardewCraft.LOGGER.debug("Archive: {} folder not listable", knownFile, e);
            ids.clear();
        }
        return ids;
    }

    private static String string(JsonObject json, String key, String fallback) {
        return json.has(key) && !json.get(key).isJsonNull() ? json.get(key).getAsString() : fallback;
    }

    private static int integer(JsonObject json, String key) {
        return json.has(key) && json.get(key).isJsonPrimitive() ? json.get(key).getAsInt() : 0;
    }

    static JsonObject json(String path) {
        JsonElement element = jsonElement(path);
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
    }

    static JsonElement jsonElement(String path) {
        try (InputStream stream = ArchiveBeings.class.getResourceAsStream(path)) {
            if (stream == null) return null;
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (Exception e) {
            StardewCraft.LOGGER.warn("Archive: cannot read {}", path, e);
            return null;
        }
    }
}
