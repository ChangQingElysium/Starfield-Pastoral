package com.stardew.craft.festival.squid;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.festival.FestivalDefinition;
import com.stardew.craft.festival.FestivalMapOverlayManager;
import com.stardew.craft.festival.FestivalWorldData;
import com.stardew.craft.festival.FestivalSessionPhase;
import com.stardew.craft.festival.FestivalSessionState;
import com.stardew.craft.festival.FestivalService;
import com.stardew.craft.festival.trout.DerbyAttendant;
import com.stardew.craft.festival.trout.DerbyAnglers;
import com.stardew.craft.festival.PassiveFestivalHandler;
import com.stardew.craft.npc.runtime.NpcScheduleRuntimeService;
import net.minecraft.server.level.ServerLevel;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.server.ServerStartedEvent;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class SquidFestHandler implements PassiveFestivalHandler {
    /** Reopen a saved visit after its own pre-festival terrain has been restored. */
    @SubscribeEvent
    public static void refreshSavedVenue(ServerStartedEvent event) {
        var level = event.getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        if (level == null) return;
        var data = FestivalWorldData.get(level);
        var overlay = data.getOverlayState("Beach-SquidFest").orElse(null);
        if (overlay == null || overlay.runtimePatch() == null) return;
        var patch = overlay.runtimePatch();
        var oldRidge = new BlockPos(31, 63, 98).subtract(patch.origin());
        if (patch.length() >= 29 && patch.entries().stream().noneMatch(e -> e.relativePos().equals(oldRidge)
                && e.festivalState().is(Blocks.LIGHT_BLUE_WOOL))) return;
        if (FestivalMapOverlayManager.beginRestore(level, overlay.overlayId())) {
            data.getSession(SquidFestService.FESTIVAL_ID).ifPresent(session -> {
                if (session.phase() == FestivalSessionPhase.OPEN || session.phase() == FestivalSessionPhase.PREPARING_MAP)
                    session.setPhase(FestivalSessionPhase.SCHEDULED);
            });
            data.setDirty();
        }
    }

    @Override
    public String festivalId() {
        return SquidFestService.FESTIVAL_ID;
    }

    @Override
    public void onNewDay(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        NpcScheduleRuntimeService.invalidateCache();
    }

    @Override
    public void onOpen(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        NpcScheduleRuntimeService.invalidateCache();
    }

    @Override
    public void onMapOverlayApplied(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        DerbyAttendant.SQUID.refresh(level);
        DerbyAnglers.refresh(level, DerbyAnglers.WINTER_STATIONS);
    }

    @Override
    public void onMapOverlayRestoreStarted(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        DerbyAttendant.SQUID.clear(level);
        DerbyAnglers.clear(level, DerbyAnglers.WINTER_STATIONS);
    }

    @Override
    public void tick(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        if (FestivalService.isPassiveVenuePresent(level, festivalId())) {
            DerbyAttendant.SQUID.tick(level);
            DerbyAnglers.tick(level, DerbyAnglers.WINTER_STATIONS);
        }
    }

    @Override
    public void onCleanup(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        DerbyAttendant.SQUID.clear(level);
        DerbyAnglers.clear(level, DerbyAnglers.WINTER_STATIONS);
        NpcScheduleRuntimeService.invalidateCache();
    }
}
