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

    /** The authored copy only. Use the positional overload for an island instance. */
    static boolean isPirateNight(ServerLevel level) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY && isPirateNight(level, TABLE);
    }

    /** The authored copy only. Use the positional overload for an island instance. */
    static boolean isPartyTime(ServerLevel level) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY && isPartyTime(level, TABLE);
    }

    /** Party night on the island copy containing {@code at} (a real position in either island dimension). */
    static boolean isPirateNight(ServerLevel level, BlockPos at) {
        return isPartyTime(level, at) && resortCompleted(level, IslandInstanceSlots.translation(level, at));
    }

    static boolean isPartyTime(ServerLevel level, BlockPos at) {
        var clock = StardewTimeManager.get();
        var offset = IslandInstanceSlots.translation(level, at);
        return island(level) && clock.getCurrentDay() % 2 == 0 && clock.getCurrentTime() >= 20 * 60
                && !WeatherManager.isRaining(level, TABLE.offset(offset));
    }

    private static boolean island(ServerLevel level) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY || level.dimension() == IslandInstanceSlots.DIMENSION;
    }

    /** The farm owning the resort of the island copy containing {@code at}. */
    static java.util.Optional<com.stardew.craft.farm.FarmInstance> resortFarm(ServerLevel level, BlockPos at) {
        if (level.dimension() != IslandInstanceSlots.DIMENSION) return IslandParrotWorks.RESORT.farm(level);
        return IslandContext.farm(level, IslandParrotWorks.RESORT.perch.offset(IslandInstanceSlots.translation(level, at)));
    }

    private static boolean resortCompleted(ServerLevel level, BlockPos offset) {
        if (level.dimension() != IslandInstanceSlots.DIMENSION) return IslandParrotWorks.RESORT.completed(level);
        return IslandContext.farm(level, IslandParrotWorks.RESORT.perch.offset(offset))
                .map(IslandParrotWorks.RESORT::completed).orElse(false);
    }

    private static void repairCove(ServerLevel level) {
        repairCove(level, BlockPos.ZERO);
    }

    private static void repairCove(ServerLevel level, BlockPos offset) {
        var key = new net.minecraft.resources.ResourceLocation("stardewcraft", "ginger_island/cove_floor_and_falls");
        if (level.dimension() == IslandInstanceSlots.DIMENSION) {
            var farm = IslandContext.farmInstance(level, TABLE.offset(offset));
            if (farm.isEmpty()) return;
            key = key.withSuffix("/" + farm.get());
        }
        var storage = level.getServer().getCommandStorage();
        if (storage.get(key).getBoolean("installed")) return;
        var gap = new BlockPos(263, 50, 1890).offset(offset);
        var lip = new BlockPos(250, 50, 1891).offset(offset);
        if (!level.isPositionEntityTicking(gap) || !level.isPositionEntityTicking(lip)) return;
        var soil = level.getBlockState(gap.west());
        if (level.isEmptyBlock(gap) && soil.is(ModBlocks.MINE_EARTH_SOIL.get())
                && level.getBlockState(gap.below()).is(soil.getBlock())
                && level.getBlockState(gap.above()).is(GingerIslandBlocks.get("ginger_pirate_treasure_table")))
            level.setBlockAndUpdate(gap, soil);

        // Seed the missing first flowing step above the lower pool. The upper
        // sources alone do not restart this fall in an installed region.
        var water = net.minecraft.world.level.material.Fluids.WATER;
        for (int dz = 0; dz < 3; dz++) {
            var source = lip.south(dz);
            if (level.getFluidState(source).is(water) && level.isEmptyBlock(source.east())
                    && level.getFluidState(source.east().below()).is(water))
                level.setBlockAndUpdate(source.east(), water.getFlowing(7, false).createLegacyBlock());
        }
        var record = new net.minecraft.nbt.CompoundTag();
        record.putBoolean("installed", true);
        storage.set(key, record);
    }

    @SubscribeEvent
    public static void updateRoom(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 0) return;
        if (level.dimension() == ModDimensions.STARDEW_VALLEY) {
            if (level.isPositionEntityTicking(TABLE)) updateSite(level, BlockPos.ZERO);
        } else if (level.dimension() == IslandInstanceSlots.DIMENSION) {
            var sites = IslandInstanceSlots.get(level.getServer());
            var seen = new java.util.HashSet<BlockPos>();
            for (var player : level.players()) {
                var offset = IslandInstanceSlots.translation(level, player.blockPosition());
                if (sites.owner(player.blockPosition()).isEmpty() || !seen.add(offset)) continue;
                var table = TABLE.offset(offset);
                if (level.hasChunkAt(table) && level.isPositionEntityTicking(table)) updateSite(level, offset);
            }
        }
    }

    private static void updateSite(ServerLevel level, BlockPos offset) {
        repairCove(level, offset);
        CoveBarrelMigration.update(level, offset);
        if (level.dimension() == ModDimensions.STARDEW_VALLEY) CoveMoonlightJellies.update(level);
        else CoveMoonlightJellies.update(level, offset, resortCompleted(level, offset));
        boolean show = isPirateNight(level, TABLE.offset(offset));
        ModBlocks.PIRATE_PARTY_RUG.get().updateRoom(level, offset, show);
        ModBlocks.PIRATE_PARTY_SKIFF.get().updateRoom(level, offset, show);
        ModBlocks.PIRATE_PARTY_CANNON.get().updateRoom(level, offset, show);
        ModBlocks.PIRATE_PARTY_FLAG.get().updateRoom(level, offset, show);
        ModBlocks.PIRATE_PARTY_BARREL.get().updateRoom(level, offset, show);
        ModBlocks.PIRATE_WIDE_CASK.get().updateRoom(level, offset, show);
        ModBlocks.PIRATE_LOW_CRATE.get().updateRoom(level, offset, show);
        ModBlocks.PIRATE_PARTY_BAR.get().updateRoom(level, offset, show);
        ModBlocks.PIRATE_ROUNDSHOT.get().updateRoom(level, offset, show);
        ModBlocks.PIRATE_PARTY_PALM.get().updateRoom(level, offset, show);
        PirateTableLantern.updateTable(level, offset, show);
        ModBlocks.PIRATE_ROASTING_SPIT.get().updateRoom(level, offset, show);
        ModBlocks.PIRATE_STAND_LAMP.get().updateRoom(level, offset, show);
        ModBlocks.PIRATE_COVE_DARTBOARD.get().updateBoard(level, offset, show);
        PirateDartman.update(level, offset, show);
        PirateBartender.update(level, offset, show);
        ModBlocks.PIRATE_WALL_GLOW.get().updateRoom(level, offset, show);
        ModBlocks.PIRATE_FOOTBOARDS.get().updateRoom(level, offset, show);
        PiratePatron.update(level, offset, show);
        CoveParrot.populate(level, offset, show);
    }
}
