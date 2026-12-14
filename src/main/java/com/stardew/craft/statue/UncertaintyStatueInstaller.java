package com.stardew.craft.statue;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;

import javax.annotation.Nonnull;

public final class UncertaintyStatueInstaller extends SavedData {
    private static final String DATA_NAME = "stardew_uncertainty_statue";
    private static final int SITE_VERSION = 4;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final BlockPos STATUE_POS = new BlockPos(4, 51, 57);

    private int placedVersion = 0;

    public UncertaintyStatueInstaller() {
    }

    public static UncertaintyStatueInstaller get(ServerLevel anyLevelInServer) {
        ServerLevel overworld = anyLevelInServer.getServer().getLevel(net.minecraft.world.level.Level.OVERWORLD);
        if (overworld == null) {
            return new UncertaintyStatueInstaller();
        }
        return overworld.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(factory()), com.stardew.craft.port.PortSavedData.constructor(factory()), DATA_NAME);
    }

    public void resetForMigration() {
        placedVersion = 0;
        setDirty();
    }

    public void ensurePlaced(ServerLevel stardewLevel) {
        if (placedVersion >= SITE_VERSION) {
            return;
        }
        if (!ModDimensions.STARDEW_VALLEY.equals(stardewLevel.dimension())) {
            return;
        }

        StardewCraft.LOGGER.info("[UNCERTAINTY_STATUE] Installing statue (version {} -> {})", placedVersion, SITE_VERSION);
        if (!placeStatue(stardewLevel)) {
            StardewCraft.LOGGER.warn("[UNCERTAINTY_STATUE] New footprint is obstructed; migration will retry on next installation check");
            return;
        }
        if (placedVersion == 0) clearOriginalRailEnds(stardewLevel);
        // v1 extended along X; v2 extended north. Keep any cell owned by the rotated statue.
        MapDecorStaticBlock.runWithDropsSuppressed(() -> {
            for (BlockPos oldColumn : new BlockPos[]{STATUE_POS.west(), STATUE_POS.east(), STATUE_POS.north()}) {
                for (int dy = 0; dy <= 1; dy++) {
                    BlockPos oldCell = oldColumn.above(dy);
                    BlockState oldState = stardewLevel.getBlockState(oldCell);
                    if (oldState.is(ModBlocks.UNCERTAINTY_STATUE.get())
                            && oldState.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.EXTENSION
                            && ((MapDecorStaticBlock) oldState.getBlock()).findMainPos(stardewLevel, oldCell, oldState) == null) {
                        MapDecorStaticBlock.replaceStructureCell(stardewLevel, oldCell, Blocks.AIR.defaultBlockState(), FLAGS);
                    }
                }
            }
        });
        placedVersion = SITE_VERSION;
        setDirty();
    }

    private static void clearOriginalRailEnds(ServerLevel level) {
        // The shipped pregen leaves a polished-tuff rail end at each side of the two source cells.
        for (var pos : new BlockPos[]{STATUE_POS.west(), STATUE_POS.east(2)}) {
            if (level.getBlockState(pos).is(Blocks.ANDESITE_WALL /* PORT(1.20.1): converted from polished_tuff_wall */)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
            }
        }
    }

    private static boolean placeStatue(ServerLevel level) {
        var statue = (MapDecorStaticBlock) ModBlocks.UNCERTAINTY_STATUE.get();
        var state = statue.defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.SOUTH);
        var previous = level.getBlockState(STATUE_POS);
        if (previous.is(statue) && previous.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN) return false;
        for (var pos : statue.placementPositions(STATUE_POS, Direction.SOUTH)) {
            var existing = level.getBlockState(pos);
            if (!existing.isAir() && !existing.is(statue)) return false;
            if (!pos.equals(STATUE_POS) && existing.is(statue)
                    && existing.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN) return false;
        }
        if (!previous.equals(state) && !level.setBlock(STATUE_POS, state, FLAGS)) return false;
        if (statue.placeExtensions(level, STATUE_POS, state)) return true;
        if (!previous.equals(state)) MapDecorStaticBlock.replaceStructureCell(level, STATUE_POS, previous, FLAGS);
        return false;
    }

    @Override
    @Nonnull
    public CompoundTag save(@Nonnull CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        tag.putInt("PlacedVersion", placedVersion);
        return tag;
    }

    private static UncertaintyStatueInstaller load(CompoundTag tag, HolderLookup.Provider provider) {
        UncertaintyStatueInstaller installer = new UncertaintyStatueInstaller();
        installer.placedVersion = tag.getInt("PlacedVersion");
        return installer;
    }

    public static com.stardew.craft.port.PortSavedData.Factory<UncertaintyStatueInstaller> factory() {
        return new com.stardew.craft.port.PortSavedData.Factory<>(UncertaintyStatueInstaller::new, UncertaintyStatueInstaller::load);
    }
}
