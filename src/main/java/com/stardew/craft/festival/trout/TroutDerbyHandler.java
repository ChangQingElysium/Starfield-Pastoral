package com.stardew.craft.festival.trout;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.festival.FestivalDefinition;
import com.stardew.craft.festival.FestivalMapOverlayManager;
import com.stardew.craft.festival.FestivalSessionPhase;
import com.stardew.craft.festival.FestivalWorldData;
import com.stardew.craft.festival.FestivalSessionState;
import com.stardew.craft.festival.PassiveFestivalHandler;
import com.stardew.craft.npc.runtime.NpcScheduleRuntimeService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.server.ServerStartedEvent;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class TroutDerbyHandler implements PassiveFestivalHandler {
    private static final String DISPLAY_TAG = "stardewcraft_trout_derby_display";
    private static final AABB DISPLAY_CLEANUP_BOUNDS = new AABB(-150.0D, 64.0D, 81.0D, -135.0D, 69.0D, 89.0D);

    /** Restore the saved pre-festival terrain before applying the rebuilt booth on an existing visit. */
    @SubscribeEvent
    public static void restoreRetiredBooth(ServerStartedEvent event) {
        var level = event.getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        if (level == null) return;
        var data = FestivalWorldData.get(level);
        var overlay = data.getOverlayState("Forest-TroutDerby").orElse(null);
        if (overlay == null || overlay.runtimePatch() == null) return;
        var patch = overlay.runtimePatch();
        boolean oldCanopy = patch.entries().stream().anyMatch(entry -> {
            var pos = patch.origin().offset(entry.relativePos());
            if (!entry.festivalState().is(Blocks.LIME_WOOL) || pos.getZ() < 83 || pos.getZ() > 87) return false;
            int x = pos.getX();
            return switch (pos.getY()) {
                case 65 -> x == -145 || x == -138;
                case 66 -> x == -144 || x == -139;
                case 67 -> x >= -143 && x <= -140;
                default -> false;
            };
        });
        if (oldCanopy && FestivalMapOverlayManager.beginRestore(level, overlay.overlayId())) {
            data.getSession(TroutDerbyService.FESTIVAL_ID).ifPresent(session -> {
                if (session.phase() == FestivalSessionPhase.OPEN || session.phase() == FestivalSessionPhase.PREPARING_MAP)
                    session.setPhase(FestivalSessionPhase.SCHEDULED);
            });
            data.setDirty();
        }
    }

    @Override
    public String festivalId() {
        return TroutDerbyService.FESTIVAL_ID;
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
    public void onMapOverlayApplyStarted(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        cleanupDisplays(level);
    }

    @Override
    public void onMapOverlayApplied(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        cleanupDisplays(level);
        DerbyAnglers.refresh(level);
        DerbyAttendant.TROUT.refresh(level);
    }

    @Override
    public void onMapOverlayRestoreStarted(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        DerbyAnglers.clear(level);
        DerbyAttendant.TROUT.clear(level);
        cleanupDisplays(level);
    }

    @Override
    public void onMapOverlayRestored(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        cleanupDisplays(level);
    }

    @Override
    public void onCleanup(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        DerbyAnglers.clear(level);
        DerbyAttendant.TROUT.clear(level);
        cleanupDisplays(level);
        NpcScheduleRuntimeService.invalidateCache();
    }

    @Override
    public void tick(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        DerbyAnglers.tick(level);
        DerbyAttendant.TROUT.tick(level);
    }

    private static void cleanupDisplays(ServerLevel level) {
        level.getEntitiesOfClass(Display.ItemDisplay.class, DISPLAY_CLEANUP_BOUNDS, entity -> entity.getTags().contains(DISPLAY_TAG))
            .forEach(Entity::discard);
    }
}
