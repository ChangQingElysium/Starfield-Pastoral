package com.stardew.craft.festival.nightmarket;

import com.stardew.craft.festival.FestivalDefinition;
import com.stardew.craft.festival.FestivalSessionState;
import com.stardew.craft.festival.PassiveFestivalHandler;
import com.stardew.craft.network.payload.NightMarketStatePayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.Collections;
import java.util.WeakHashMap;
import java.util.Set;

public final class NightMarketHandler implements PassiveFestivalHandler {
    private static final Set<ServerPlayer> MUSIC_SYNCED_PLAYERS = Collections.newSetFromMap(new WeakHashMap<>());

    @Override
    public String festivalId() {
        return NightMarketPainterService.FESTIVAL_ID;
    }

    @Override
    public void onOpen(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        syncMusicOpen(level);
    }

    @Override
    public void onMapOverlayApplied(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        install(level);
    }

    @Override
    public void onMapOverlayRestoreStarted(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        cleanup(level);
    }

    @Override
    public void onCleanup(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        cleanup(level);
    }

    private static void install(ServerLevel level) {
        NightMarketPainterService.install(level);
        NightMarketCoffeeService.install(level);
        NightMarketWarperService.install(level);
        NightMarketShopService.install(level);
        NightMarketSubmarineService.install(level);
        NightMarketMermaidService.install(level);
    }

    private static void cleanup(ServerLevel level) {
        NightMarketPainterService.cleanup(level);
        NightMarketCoffeeService.cleanup(level);
        NightMarketWarperService.cleanup(level);
        NightMarketShopService.cleanup(level);
        NightMarketSubmarineService.cleanup(level);
        NightMarketMermaidService.cleanup(level);
        PacketDistributor.sendToPlayersInDimension(level, new NightMarketStatePayload(false));
        MUSIC_SYNCED_PLAYERS.clear();
    }

    @Override
    public void tick(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        syncMusicOpen(level);
        NightMarketCoffeeService.tick(level);
        NightMarketSubmarineService.tick(level, session);
        NightMarketMermaidService.tick(level);
    }

    private static void syncMusicOpen(ServerLevel level) {
        MUSIC_SYNCED_PLAYERS.retainAll(level.players());
        level.players().forEach(player -> {
            if (MUSIC_SYNCED_PLAYERS.add(player)) {
                PacketDistributor.sendToPlayer(player, new NightMarketStatePayload(true, NightMarketSubmarineService.voyage(level)));
            }
        });
    }
}
