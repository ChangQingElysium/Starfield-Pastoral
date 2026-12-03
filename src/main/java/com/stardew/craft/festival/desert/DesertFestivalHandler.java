package com.stardew.craft.festival.desert;

import com.stardew.craft.festival.FestivalDefinition;
import com.stardew.craft.festival.FestivalSessionState;
import com.stardew.craft.festival.PassiveFestivalHandler;
import com.stardew.craft.festival.DesertFestivalBusLayout;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.festival.FestivalMapOverlayManager;
import com.stardew.craft.festival.FestivalSessionPhase;
import com.stardew.craft.festival.FestivalWorldData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraft.server.level.ServerPlayer;

@EventBusSubscriber(modid = com.stardew.craft.StardewCraft.MODID)
public final class DesertFestivalHandler implements PassiveFestivalHandler {
    @SubscribeEvent
    public static void updateVenueHud(com.stardew.craft.port.net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 10 == 0) DesertFestivalService.syncCurrencyHud(event.getServer());
    }

    /** The retired translated map authored a second Oasis door here. Restore
     * its persisted backup first, including a partially applied saved visit. */
    @SubscribeEvent
    public static void restoreRetiredLayout(ServerStartedEvent event) {
        var level = event.getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        if (level == null) return;
        var data = FestivalWorldData.get(level);
        var state = data.getOverlayState("DesertFestival").orElse(null);
        if (state == null || state.runtimePatch() == null) return;
        var patch = state.runtimePatch();
        var duplicateDoor = new BlockPos(-237, 64, -153).subtract(patch.origin());
        var retiredWestTurn = new BlockPos(-250, 64, -175).subtract(patch.origin());
        var splitNorthRail = new BlockPos(-243, 64, -177).subtract(patch.origin());
        var retiredPalm = new BlockPos(-253, 64, -205).subtract(patch.origin());
        var detachedNotice = new BlockPos(-245, 65, -213).subtract(patch.origin());
        var guildCurtain = new BlockPos(-230, 65, -211).subtract(patch.origin());
        // Saved part 826 drew both the guild curtain and the planter through the same cell.
        boolean retired = patch.entries().stream().anyMatch(entry ->
                (detachedNotice.equals(entry.relativePos()) && entry.festivalState().is(ModBlocks.DESERT_FESTIVAL_SCENERY.get()))
                || (guildCurtain.equals(entry.relativePos()) && entry.festivalState().is(ModBlocks.DESERT_FESTIVAL_SCENERY.get())
                    && entry.festivalState().getValue(DesertFestivalSceneryBlock.PART) == 826)
                || (retiredPalm.equals(entry.relativePos()) && entry.festivalState().is(ModBlocks.DESERT_FESTIVAL_SCENERY.get()))
                || (splitNorthRail.equals(entry.relativePos()) && entry.festivalState().is(ModBlocks.DESERT_FESTIVAL_SCENERY.get()))
                || (duplicateDoor.equals(entry.relativePos()) && entry.festivalState().is(ModBlocks.PURPLE_PANEL_DOOR.get()))
                || (retiredWestTurn.equals(entry.relativePos()) && entry.festivalState().is(ModBlocks.DESERT_FESTIVAL_SCENERY.get())));
        if (retired && FestivalMapOverlayManager.beginRestore(level, state.overlayId())) {
            data.getSession(DesertFestivalService.FESTIVAL_ID).ifPresent(session -> {
                if (session.phase() == FestivalSessionPhase.OPEN || session.phase() == FestivalSessionPhase.PREPARING_MAP)
                    session.setPhase(FestivalSessionPhase.SCHEDULED);
            });
            data.setDirty();
        }
    }

    @Override
    public String festivalId() {
        return DesertFestivalService.FESTIVAL_ID;
    }

    @Override
    public void onOpen(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        DesertFestivalService.syncCurrencyHud(level.getServer());
    }

    @Override
    public void tick(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        if (level.getGameTime() % 20 == 0) {
            DesertFestivalBusLayout.repair(level);
            DesertFestivalMap.updateGlobeLamps(level);
            DesertFestivalActors.refresh(level);
        }
        DesertFestivalCookService.tick(level);
        DesertFestivalSpecialInteractionService.syncFestivalTravelingCart(level);
        DesertFestivalRaceService.tick(level.getServer());
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (level.getGameTime() % 20 == 0) DesertFestivalMarlonChallengeService.joinOrCollect(player);
            DesertFestivalMakeoverService.tickPlayer(player);
        }
    }

    @Override
    public void onMapOverlayApplied(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        DesertFestivalBusLayout.repair(level);
        DesertFestivalService.setupFestivalInteractions(level);
    }

    @Override
    public void onMapOverlayRestored(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        // An older persisted runtime backup can contain the same retired bus construction.
        DesertFestivalBusLayout.repair(level);
    }

    @Override
    public void onCleanup(ServerLevel level, FestivalDefinition definition, FestivalSessionState session) {
        DesertFestivalService.cleanupFestivalInteractions(level);
        DesertFestivalActors.clear(level);
        DesertFestivalCookService.reset();
        DesertFestivalCactusGift.cleanup(level);
        DesertFestivalRaceService.closeForFestivalCleanup(level.getServer());
        DesertFestivalMineService.clearHudForAll(level.getServer());
        DesertFestivalService.clearCurrencyHud(level.getServer());
        CalicoEggExpiry.closeVenue(level, definition, session);
    }
}
