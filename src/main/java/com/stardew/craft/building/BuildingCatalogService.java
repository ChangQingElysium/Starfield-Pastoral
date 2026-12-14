package com.stardew.craft.building;

import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.api.v1.building.StardewBuildingBlueprint;
import com.stardew.craft.network.payload.OpenCarpenterMenuPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.shop.CarpenterBlueprint;
import com.stardew.craft.building.runtime.BuildingUpgradePermitItem;
import com.stardew.craft.building.runtime.BuildingBlueprintItem;
import com.stardew.craft.building.runtime.BuildingManagerItem;
import com.stardew.craft.building.runtime.BuildingWorldData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Short-lived server authorization for one exact building catalog view. */
public final class BuildingCatalogService {
    private static final long SESSION_TICKS = 20L * 60L;
    private static final Map<UUID, Session> SESSIONS =
            ServerScopedState.track("BuildingCatalogService.SESSIONS", new ConcurrentHashMap<>());

    private BuildingCatalogService() {
    }

    // Offers are fresh per player. Only disclose the first usable match for each page,
    // preferring a paid plan over a self-build manager. Never copy or redeem the item.
    private static void describeStoredItems(ServerPlayer player, com.stardew.craft.farm.FarmInstance farm,
                                            List<CarpenterBlueprint> offers) {
        var data = BuildingWorldData.get(player.server);
        var registry = com.stardew.craft.farm.FarmInstanceRegistry.get(player.server);
        for (var chest : com.stardew.craft.inventory.FarmBackpack.storageChests(player, farm.getSpawnPoint())) {
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                var stack = chest.getItem(slot);
                var item = stack.getItem();
                ResourceLocation family;
                if (item instanceof BuildingBlueprintItem plan) {
                    family = plan.family();
                    if (BuildingBlueprintItem.isMove(stack) || !data.permitsPlacement(BuildingBlueprintItem.permit(stack),
                            farm.getInstanceId(), plan.family(), player.getUUID(), registry)) continue;
                } else if (item instanceof BuildingUpgradePermitItem upgrade) {
                    family = upgrade.family();
                    if (!data.permitsUpgrade(BuildingBlueprintItem.permit(stack), farm.getInstanceId(),
                            upgrade.family(), upgrade.targetTier())) continue;
                } else if (item instanceof BuildingManagerItem manager) family = manager.family();
                else continue;
                String result = BuiltInRegistries.ITEM.getKey(item).toString();
                for (var offer : offers) {
                    var tag = offer.presentation();
                    // The catalog lists the manager even when Robin delivers a prefab plan.
                    if (item instanceof BuildingUpgradePermitItem) {
                        if (!result.equals(offer.resultItemId())) continue;
                    } else if (!family.toString().equals(offer.id()) || offer.isUpgrade()) continue;
                    String previous = tag.getString("StoredItem");
                    if (!previous.isEmpty() && (item instanceof BuildingManagerItem || previous.equals(result))) continue;
                    tag.putString("StoredItem", result);
                    tag.putLong("StoredChest", chest.getBlockPos().asLong());
                }
            }
        }
    }

    public static boolean open(
            ServerPlayer player,
            ResourceLocation builder
    ) {
        return open(player, builder, false);
    }

    public static boolean openPhonePrices(ServerPlayer player) {
        return open(player, com.stardew.craft.api.v1.building.StardewBuildingBuilders.ROBIN, true);
    }

    private static boolean open(ServerPlayer player, ResourceLocation builder, boolean phone) {
        List<StardewBuildingBlueprint> available =
                BuildingBlueprintRegistry.availableFor(player, builder);
        var finishes = !phone && builder.equals(com.stardew.craft.api.v1.building.StardewBuildingBuilders.ROBIN)
                ? com.stardew.craft.building.runtime.CabinAppearance.choices(player) : java.util.List.<com.stardew.craft.building.runtime.CabinAppearance>of();
        if (available.isEmpty() && finishes.isEmpty()) {
            return false;
        }
        long revision = BuildingBlueprintRegistry.revision();
        var farm = com.stardew.craft.farm.FarmInstanceRegistry.get(player.server)
                .getFarmForPlayer(player.getUUID());
        boolean robinBusy = builder.equals(com.stardew.craft.api.v1.building.StardewBuildingBuilders.ROBIN)
                && farm != null
                && com.stardew.craft.building.runtime.BuildingWorldData.get(player.server)
                        .hasActiveConstruction(farm.getInstanceId());
        LinkedHashSet<ResourceLocation> ids = new LinkedHashSet<>();
        var replacements = new java.util.HashMap<ResourceLocation, Replacement>();
        List<CarpenterBlueprint> clientBlueprints = available.stream()
                .map(blueprint -> {
                    var page = CarpenterBlueprint.from(blueprint);
                    if (!phone && farm != null && BuiltInRegistries.ITEM.get(blueprint.definition().resultItem()) instanceof BuildingUpgradePermitItem item) {
                        UUID paid = BuildingWorldData.get(player.server).upgradePermit(farm.getInstanceId(), item.family(), item.targetTier());
                        if (paid != null) {
                            // A stale free request must never resolve to a paid purchase, even after reopening.
                            var action = new ResourceLocation("stardewcraft", "reissue/" + paid);
                            replacements.put(action, new Replacement(blueprint.id(), paid));
                            ids.add(action);
                            var replacement = page.replacement(action);
                            if (com.stardew.craft.building.runtime.BuildingPurchaseService.carriesPermit(player, item, paid))
                                replacement.presentation().putBoolean("PermitCarried", true);
                            return replacement;
                        }
                    }
                    ids.add(blueprint.id());
                    return page;
                })
                .collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
        for (var finish : finishes) {
            ids.add(finish.id());
            clientBlueprints.add(finish.preview(player));
        }
        if (!phone && farm != null) describeStoredItems(player, farm, clientBlueprints);
        if (phone) SESSIONS.remove(player.getUUID());
        else SESSIONS.put(player.getUUID(), new Session(
                builder,
                revision,
                Set.copyOf(ids), Map.copyOf(replacements),
                player.serverLevel().getGameTime() + SESSION_TICKS));
        if (!ids.isEmpty()) {
            // The catalog uses sprites. A held cabin blueprint requests its own full 3D preview on aim.
            for (var family : ids) if (!com.stardew.craft.building.runtime.UtilityBuildings.authoredCabin(family)
                    && com.stardew.craft.building.runtime.PrefabDefinitions.available(family))
                com.stardew.craft.building.runtime.BuildingPreviewService.sendTemplate(player, family, 1);
        }
        PacketDistributor.sendToPlayer(player,
                new OpenCarpenterMenuPayload(
                        builder.toString(),
                        PlayerStardewDataAPI.getMoney(player),
                        clientBlueprints,
                        revision,
                        robinBusy, phone));
        return true;
    }

    public static java.util.Optional<ResourceLocation> authorizedBuilder(ServerPlayer player,ResourceLocation blueprint,long revision){
        var session=SESSIONS.get(player.getUUID());
        return session!=null&&authorizes(player,session.builder(),blueprint,revision)?java.util.Optional.of(session.builder()):java.util.Optional.empty();
    }

    public static boolean authorizes(
            ServerPlayer player,
            ResourceLocation builder,
            ResourceLocation blueprint,
            long revision
    ) {
        Session session = SESSIONS.get(player.getUUID());
        if (session == null
                || session.expiresAtTick()
                        < player.serverLevel().getGameTime()
                || !session.builder().equals(builder)
                || session.revision() != revision
                || revision != BuildingBlueprintRegistry.revision()
                || !session.blueprintIds().contains(blueprint)) {
            SESSIONS.remove(player.getUUID());
            return false;
        }
        return true;
    }

    public record Replacement(ResourceLocation offer, UUID paid) {}

    public static Replacement replacement(ServerPlayer player, ResourceLocation action) {
        var session = SESSIONS.get(player.getUUID());
        return session == null ? null : session.replacements().get(action);
    }

    private record Session(
            ResourceLocation builder,
            long revision,
            Set<ResourceLocation> blueprintIds,
            Map<ResourceLocation, Replacement> replacements,
            long expiresAtTick
    ) {
    }
}
