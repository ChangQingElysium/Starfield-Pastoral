package com.stardew.craft.festival;

import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.network.payload.OpenShopScreenPayload;
import com.stardew.craft.network.payload.CloseFestivalShopPayload;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.shop.ShopRegistry;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/** The shop action belongs to the temporary festival map and the visiting farmer. */
public enum ActiveFestivalShop {
    EGG(EggFestivalService.FESTIVAL_ID, "Festival_EggFestival_Pierre",
            EggFestivalStall::atCounter),
    FLOWER(FlowerDanceService.FESTIVAL_ID, "Festival_FlowerDance_Pierre",
            p -> FlowerDanceService.PIERRE_SHOP_ZONE.contains(p.position())),
    LUAU(LuauFestivalService.FESTIVAL_ID, "Festival_Luau_Pierre",
            p -> LuauFestivalService.inPierreShopZone(p.position())),
    JELLIES(MoonlightJelliesFestivalService.FESTIVAL_ID, "Festival_DanceOfTheMoonlightJellies_Pierre",
            MoonlightJelliesFestivalService::atPierreCounter),
    FAIR(FairFestivalService.FESTIVAL_ID, FairFestivalService.STAR_TOKEN_SHOP_ID,
            FairBoothVendor.PRIZES::atCounter),
    SPIRITS(SpiritEveFestivalService.FESTIVAL_ID, "Festival_SpiritsEve_Pierre",
            SpiritEveFestivalService::atPierreCounter),
    ICE(FestivalOfIceService.FESTIVAL_ID, "Festival_FestivalOfIce_TravelingMerchant",
            IceFestivalMerchant::atCounter),
    WINTER_STAR(WinterStarFestivalService.FESTIVAL_ID, "Festival_FeastOfTheWinterStar_Pierre",
            p -> WinterStarNpcService.counter(com.stardew.craft.time.StardewTimeManager.get().getCurrentYear()).contains(p.position()));

    private final String festivalId;
    private final String shopId;
    private final Predicate<ServerPlayer> atCounter;
    // The menu lives on this connection. Reconnecting or loading a save requires opening the counter again.
    private static final Map<ServerPlayer, Visit> OPEN_COUNTERS = new WeakHashMap<>();
    private record Visit(ActiveFestivalShop shop, FestivalSessionState session) {}

    ActiveFestivalShop(String festivalId, String shopId, Predicate<ServerPlayer> atCounter) {
        this.festivalId = festivalId;
        this.shopId = shopId;
        this.atCounter = atCounter;
    }

    public static ActiveFestivalShop forShop(String canonicalShopId) {
        for (var counter : values()) if (counter.shopId.equals(canonicalShopId)) return counter;
        return null;
    }

    private Visit visit(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isSpectator() || !isAtCounter(player)
                || ServerCutsceneTracker.isActive(player.getUUID())) return null;
        var handler = ActiveFestivalHandlers.get(festivalId).orElseThrow();
        if (!handler.isParticipant(player) || handler.blocksNpcInteractionDuringMainEvent()) return null;
        if (FestivalService.isDebugActiveFestival(festivalId)) return new Visit(this, null);
        var session = FestivalWorldData.get(player.serverLevel()).getSession(festivalId).orElse(null);
        return session != null && session.phase() == FestivalSessionPhase.OPEN ? new Visit(this, session) : null;
    }

    public boolean isAtCounter(ServerPlayer player) {
        return player != null && player.level().dimension() == com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                && atCounter.test(player);
    }

    boolean canOpen(ServerPlayer player) {
        return visit(player) != null;
    }

    public boolean open(ServerPlayer player) {
        var visit = visit(player);
        if (visit == null) return false;
        var definition = ShopRegistry.get(shopId);
        if (definition == null) return false;
        var stock = ShopRegistry.getFilteredItemsForPlayer(shopId, definition, player);
        int balance = this == FAIR ? PlayerStardewDataAPI.getFairStarTokens(player) : PlayerStardewDataAPI.getMoney(player);
        OPEN_COUNTERS.put(player, visit);
        PacketDistributor.sendToPlayer(player, new OpenShopScreenPayload(shopId, balance, stock,
                definition.ownerNpcId(), definition.ownerDialogue(), List.copyOf(definition.acceptedSellTypes())));
        return true;
    }

    public boolean canTrade(ServerPlayer player) {
        var opened = OPEN_COUNTERS.get(player);
        if (opened == null || opened.shop() != this) return false;
        if (opened.equals(visit(player))) return true;
        leave(player);
        return false;
    }

    static void leave(ServerPlayer player) {
        var opened = OPEN_COUNTERS.remove(player);
        if (opened != null) opened.shop().dismiss(player);
    }

    private void dismiss(ServerPlayer player) {
        if (player != null && player.connection != null && !player.hasDisconnected()) {
            PacketDistributor.sendToPlayer(player, new CloseFestivalShopPayload(shopId));
        }
    }

    static void closeSession(FestivalSessionState session) {
        OPEN_COUNTERS.entrySet().removeIf(entry -> {
            var opened = entry.getValue();
            if (opened.session() != session) return false;
            opened.shop().dismiss(entry.getKey());
            return true;
        });
    }
}
