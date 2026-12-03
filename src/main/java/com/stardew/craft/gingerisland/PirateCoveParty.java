package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = "stardewcraft")
public final class PirateCoveParty {
    static final BlockPos TABLE = new BlockPos(260, 51, 1893);

    private PirateCoveParty() {}

    static boolean isPirateNight(ServerLevel level) {
        return isPartyTime(level) && IslandParrotWorks.RESORT.completed(level);
    }

    static boolean isPartyTime(ServerLevel level) {
        var clock = StardewTimeManager.get();
        return level.dimension() == ModDimensions.STARDEW_VALLEY && clock.getCurrentDay() % 2 == 0 && clock.getCurrentTime() >= 20 * 60
                && !WeatherManager.isRaining(level, TABLE);
    }

    @SubscribeEvent
    public static void updateRoom(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || level.getGameTime() % 20 != 0 || !level.isPositionEntityTicking(TABLE)) return;
        CoveBarrelMigration.update(level);
        CoveMoonlightJellies.update(level);
        boolean show = isPirateNight(level);
        ModBlocks.PIRATE_PARTY_RUG.get().updateRoom(level, show);
        ModBlocks.PIRATE_PARTY_SKIFF.get().updateRoom(level, show);
        ModBlocks.PIRATE_PARTY_CANNON.get().updateRoom(level, show);
        ModBlocks.PIRATE_PARTY_FLAG.get().updateRoom(level, show);
        ModBlocks.PIRATE_PARTY_BARREL.get().updateRoom(level, show);
        ModBlocks.PIRATE_WIDE_CASK.get().updateRoom(level, show);
        ModBlocks.PIRATE_LOW_CRATE.get().updateRoom(level, show);
        ModBlocks.PIRATE_PARTY_BAR.get().updateRoom(level, show);
        ModBlocks.PIRATE_ROUNDSHOT.get().updateRoom(level, show);
        ModBlocks.PIRATE_PARTY_PALM.get().updateRoom(level, show);
        PirateTableLantern.updateTable(level, show);
        ModBlocks.PIRATE_ROASTING_SPIT.get().updateRoom(level, show);
        ModBlocks.PIRATE_STAND_LAMP.get().updateRoom(level, show);
        ModBlocks.PIRATE_COVE_DARTBOARD.get().updateBoard(level, show);
        PirateDartman.update(level, show);
        PirateBartender.update(level, show);
        ModBlocks.PIRATE_WALL_GLOW.get().updateRoom(level, show);
        ModBlocks.PIRATE_FOOTBOARDS.get().updateRoom(level, show);
        PiratePatron.update(level, show);
        CoveParrot.populate(level, show);
    }
}
