package com.stardew.craft.shop;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmhouseUpgrades;
import com.stardew.craft.farm.FarmhouseRenovation;
import com.stardew.craft.network.GlobalHudMessagePayload;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import com.stardew.craft.npc.runtime.NpcInteractionService;
import com.stardew.craft.network.payload.OpenRobinMenuPayload;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.api.v1.building.StardewBuildingBlueprints;
import com.stardew.craft.api.v1.building.StardewBuildingBuilders;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.player.PlayerDisplayName;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Robin's carpenter service. Handles counter detection, choice dialogue,
 * building purchase menu, and material shop.
 * Follows the same multi-option pattern as BlacksmithService.
 */
@SuppressWarnings("null")
public final class RobinService {

    // Counter AABB (world coordinates)
    private static final int COUNTER_MIN_X = 28, COUNTER_MAX_X = 33;
    private static final int COUNTER_MIN_Y = 51, COUNTER_MAX_Y = 53;
    private static final int COUNTER_MIN_Z = -120, COUNTER_MAX_Z = -117;

    public static final int ASK_UPGRADE = 4;
    public static final int CONFIRM_UPGRADE = 5;
    public static final int DECLINE_UPGRADE = 8;
    private static final WeakHashMap<ServerPlayer, UpgradeQuote> QUOTES = new WeakHashMap<>();

    public static final int ASK_RENOVATE = 6, CONFIRM_RENOVATION = 7, DECLINE_RENOVATION = 9, SELECT_RENOVATION = 16;
    private record RenovationSession(UUID home, int flags, int expires) {}
    private static final WeakHashMap<ServerPlayer, RenovationSession> RENOVATIONS = new WeakHashMap<>();

    private RobinService() {}

    /** @deprecated use {@link StardewBuildingBlueprints#forBuilder}. */
    @Deprecated(forRemoval = false)
    public static List<CarpenterBlueprint> getBlueprints() {
        return com.stardew.craft.building.BuildingBlueprintRegistry
                .forBuilder(StardewBuildingBuilders.ROBIN).stream()
                .map(CarpenterBlueprint::from)
                .toList();
    }

    private static final ShopCounterFront CUSTOMER_AREA = new ShopCounterFront(COUNTER_MIN_X, COUNTER_MIN_Y,
            COUNTER_MIN_Z, COUNTER_MAX_X, COUNTER_MAX_Y, COUNTER_MAX_Z);

    public static boolean isPlayerAtCounter(ServerPlayer player) {
        return CUSTOMER_AREA.contains(player);
    }

    /**
     * Entry point: called from NpcInteractionService when player interacts
     * with Robin at her counter.
     */
    public static InteractionResult handleCarpenterInteraction(ServerPlayer player, StardewNpcEntity robin) {
        robin.setYRot(0f);
        robin.setYHeadRot(0f);

        QUOTES.remove(player);
        RENOVATIONS.remove(player);
        if (materialsOnly(player)) {
            openCarpenterShop(player);
            return InteractionResult.SUCCESS;
        }
        var homes = FarmhouseUpgrades.get(player.server);
        var offer = homes.offer(player);
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        var id = FarmhouseUpgrades.residence(player,farm);
        var cabin = com.stardew.craft.building.runtime.BuildingWorldData.get(player.server).cabinRoom(id);
        int flags = homes.canRenovate(player,farm) ? (cabin == null ? homes.renovations(id) : cabin.flags()) : -1;
        PacketDistributor.sendToPlayer(player, new OpenRobinMenuPayload(offer == null ? 0 : offer.ordinal() + 1
                + (farm.getOwnerUUID().equals(player.getUUID()) ? 0 : FarmhouseUpgrades.Offer.values().length), flags, 0, 0,new byte[0],cabin != null));
        return InteractionResult.SUCCESS;
    }

    /**
     * Dispatches the player's menu choice.
     * Open the selected service or handle an upgrade quote.
     */
    public static void handleMenuChoice(ServerPlayer player, int choice) {
        if (choice == DECLINE_RENOVATION) {
            RENOVATIONS.remove(player);
            return;
        }
        if (choice == DECLINE_UPGRADE) {
            QUOTES.remove(player);
            return;
        }
        if (choice == 2 || !atRobinCounter(player)) return;
        if (materialsOnly(player)) {
            QUOTES.remove(player);
            RENOVATIONS.remove(player);
            openCarpenterShop(player);
            return;
        }
        switch (choice) {
            case 0 -> openCarpenterMenu(player);
            case 1 -> openCarpenterShop(player);
            case 3 -> com.stardew.craft.pet.PetManagement.openBowls(player);
            case ASK_UPGRADE -> quoteUpgrade(player);
            case CONFIRM_UPGRADE -> confirmUpgrade(player);
            case ASK_RENOVATE -> renovate(player, choice);
            default -> {
                if (choice >= SELECT_RENOVATION && choice < SELECT_RENOVATION + FarmhouseRenovation.values().length)
                    renovate(player, choice);
            }
        }
    }

    private static void renovate(ServerPlayer player, int choice) {
        if (!atRobinCounter(player)) return;
        var homes = FarmhouseUpgrades.get(player.server);
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        if (!homes.canRenovate(player, farm)) return;
        UUID id = FarmhouseUpgrades.residence(player,farm);
        var cabin = com.stardew.craft.building.runtime.BuildingWorldData.get(player.server).cabinRoom(id);
        int flags = cabin == null ? homes.renovations(id) : cabin.flags();
        int paid = cabin == null ? homes.paidRenovations(id) : cabin.paid();
        int tier = cabin == null ? homes.tier(id) : cabin.tier();
        int now = player.server.getTickCount();
        if (choice == ASK_RENOVATE) {
            RENOVATIONS.put(player, new RenovationSession(id, flags, now + 2400));
            PacketDistributor.sendToPlayer(player, new OpenRobinMenuPayload(0,flags,paid,1,new byte[0],cabin!=null,!homes.canModifyCrib(player.server,id)));
            return;
        }
        var session = RENOVATIONS.remove(player);
        if (session == null || !id.equals(session.home()) || flags != session.flags() || now > session.expires()) return;
        var selected = FarmhouseRenovation.values()[choice - SELECT_RENOVATION];
        if (!selected.available(flags)) return;
        if (selected == FarmhouseRenovation.CRIB && !homes.canModifyCrib(player.server,id)) {
            RENOVATIONS.put(player,new RenovationSession(id,flags,now+2400));
            PacketDistributor.sendToPlayer(player,new OpenRobinMenuPayload(0,flags,paid,1,new byte[0],cabin!=null,true));
            return;
        }
        var chunks = selected.affectedChunks(player.serverLevel(),farm,cabin,tier,flags);
        var site = com.stardew.craft.farm.RenovationSite.forHome(farm,cabin,selected,tier,flags);
        RenovationVisit.open(player,id,flags,selected.cost(flags,paid),selected,site,chunks);
    }

    private static boolean materialsOnly(ServerPlayer player) {
        var farm = FarmInstanceRegistry.get(player.server).getFarmForPlayer(player.getUUID());
        if (farm == null) return false;
        var buildings = com.stardew.craft.building.runtime.BuildingWorldData.get(player.server);
        return buildings.hasActiveConstruction(farm.getInstanceId())
                || buildings.upgradingCabin(FarmhouseUpgrades.residence(player,farm));
    }

    private static boolean atRobinCounter(ServerPlayer player) {
        return player.serverLevel().dimension() == ModDimensions.STARDEW_VALLEY && isPlayerAtCounter(player)
                && !player.serverLevel().getEntitiesOfClass(StardewNpcEntity.class, player.getBoundingBox().inflate(6),
                        npc -> npc.isAlive() && "robin".equals(npc.getNpcId())).isEmpty();
    }

    private static void quoteUpgrade(ServerPlayer player) {
        if (!atRobinCounter(player)) return;
        var server = player.serverLevel().getServer();
        var offer = FarmhouseUpgrades.get(server).offer(player);
        var farm = FarmInstanceRegistry.get(server).getFarmForPlayer(player.getUUID());
        if (offer == null || farm == null) return;
        if (offer == FarmhouseUpgrades.Offer.PAM_HOUSE)
            com.stardew.craft.communitycenter.state.CCStoryFlags.addFlag(player, "pamHouseUpgradeAsked");
        QUOTES.put(player, new UpgradeQuote(farm.getInstanceId(), FarmhouseUpgrades.residence(player,farm), offer, server.getTickCount() + 2400));
        PacketDistributor.sendToPlayer(player, new OpenRobinMenuPayload(-offer.ordinal() - 1));
    }

    private static void confirmUpgrade(ServerPlayer player) {
        var quote = QUOTES.remove(player);
        if (quote == null || !atRobinCounter(player)) return;
        var server = player.serverLevel().getServer();
        var farm = FarmInstanceRegistry.get(server).getFarmForPlayer(player.getUUID());
        if (quote.expiresAt() < server.getTickCount() || farm == null || !quote.farm().equals(farm.getInstanceId())
                || !quote.home().equals(FarmhouseUpgrades.residence(player,farm))) return;
        switch (FarmhouseUpgrades.get(server).purchase(player, quote.offer())) {
            case ACCEPTED -> {
                boolean farmhouse = quote.offer() != FarmhouseUpgrades.Offer.PAM_HOUSE;
                say(player, farmhouse ? "stardewcraft.robin.upgrade.accepted.house"
                        : "stardewcraft.robin.upgrade.accepted.pam");
                if (server.isDedicatedServer() || server.isPublished()) {
                    server.getPlayerList().broadcastSystemMessage(Component.translatable(
                            farmhouse ? "stardewcraft.robin.upgrade.announced" : "stardewcraft.robin.upgrade.announced.community", PlayerDisplayName.get(player)), false);
                }
            }
            case NOT_ENOUGH_MONEY -> say(player, "stardewcraft.robin.upgrade.money");
            case NOT_ENOUGH_MATERIAL -> say(player, "stardewcraft.robin.upgrade.material." + (quote.offer().ordinal() + 1));
            case SITE_CHANGED -> GlobalHudMessagePayload.sendTo(player,
                    Component.translatable("stardewcraft.robin.upgrade.site_changed"));
            case STALE -> GlobalHudMessagePayload.sendTo(player,
                    Component.translatable("building.stardewcraft.robin_busy"));
        }
    }

    private static void say(ServerPlayer player, String translation) {
        NpcInteractionService.sendDialogue(player, new OpenNpcDialogueScreenPayload("robin", translation, 0));
    }

    private record UpgradeQuote(UUID farm, UUID home, FarmhouseUpgrades.Offer offer, int expiresAt) {}

    // ──── Build (CarpenterMenu) ────

    private static void openCarpenterMenu(ServerPlayer player) {
        StardewBuildingBlueprints.open(
                player, StardewBuildingBuilders.ROBIN);
    }

    // ──── Shop (material purchase via ShopScreen) ────

    private static void openCarpenterShop(ServerPlayer player) {
        ShopRegistry.ShopDefinition shop = ShopRegistry.get("CarpenterShop");
        if (shop == null) return;

        int money = PlayerStardewDataAPI.getMoney(player);
        List<ShopItemEntry> items = ShopRegistry.getFilteredItemsForPlayer("CarpenterShop", shop, player);

        OpenShopScreenPayload payload = new OpenShopScreenPayload(
            "CarpenterShop", money, items,
            shop.ownerNpcId(), shop.ownerDialogue(),
            new ArrayList<>(shop.acceptedSellTypes())
        );
        PacketDistributor.sendToPlayer(player, payload);
    }
}
