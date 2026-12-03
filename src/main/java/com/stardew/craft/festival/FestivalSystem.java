package com.stardew.craft.festival;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.server.performance.PerformanceTiming;
import com.stardew.craft.server.performance.ServerPerformanceRecorder;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.AddReloadListenerEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class FestivalSystem {
    private FestivalSystem() {
    }

    @SubscribeEvent
    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new FestivalRegistry.ReloadListener());
        event.addListener(
                new FestivalMapOverlayRegistry.ReloadListener());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ActiveFestivalConfirmState.clearServerPrompts();
        EggFestivalService.onServerStopped();
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onServerTick(ServerTickEvent.Post event) {
        long startedAt = ServerPerformanceRecorder.startTiming();
        try {
            tickServer(event);
        } finally {
            ServerPerformanceRecorder.finishTiming(PerformanceTiming.FESTIVAL_TICK, startedAt);
        }
    }

    private static void tickServer(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        if (level == null) {
            return;
        }
        if (com.stardew.craft.time.StardewTimePauseService.shouldPauseLevel(level)) {
            return;
        }
        FestivalMapOverlayManager.tick(level);
        NightMarketBoatUpgrades.tick(level);
        FestivalService.advancePreparingSessions(level);
        FestivalService.tickPassiveFestivals(level);
        ActiveFestivalHandlers.tickAll(level);
        tickAddonMechanics(level);
    }

    private static void tickAddonMechanics(ServerLevel level) {
        FestivalWorldData data = FestivalWorldData.get(level);
        for (FestivalDefinition definition : FestivalRegistry.all()) {
            data.getSession(definition.id()).ifPresent(session -> {
                if (session.phase() != FestivalSessionPhase.OPEN
                        && session.phase()
                        != FestivalSessionPhase.MAIN_EVENT) {
                    return;
                }
                com.stardew.craft.api.v1.internal.festival
                        .StardewFestivalMechanicRegistry.tick(
                                level, definition, session);
            });
        }
    }
}
