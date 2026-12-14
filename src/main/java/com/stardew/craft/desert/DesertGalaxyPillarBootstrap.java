package com.stardew.craft.desert;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.GalaxyPillarBlock;
import com.stardew.craft.core.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

import static com.stardew.craft.block.decor.MapDecorStaticBlock.PART;
import static com.stardew.craft.block.decor.MapDecorStaticBlock.Part;

public final class DesertGalaxyPillarBootstrap {
    public static final BlockPos NORTH_PILLAR_POS = new BlockPos(-201, 64, -200);
    public static final BlockPos EAST_PILLAR_POS = new BlockPos(-198, 64, -205);
    public static final BlockPos WEST_PILLAR_POS = new BlockPos(-195, 64, -200);
    public static final BlockPos RITUAL_TRIGGER_POS = new BlockPos(-198, 64, -202);

    private DesertGalaxyPillarBootstrap() {}

    public static Direction facingAt(BlockPos root, Direction legacyFacing) {
        if (root.equals(NORTH_PILLAR_POS)) return Direction.SOUTH;
        if (root.equals(EAST_PILLAR_POS)) return Direction.WEST;
        if (root.equals(WEST_PILLAR_POS)) return Direction.EAST;
        return legacyFacing;
    }

    public static void ensurePlaced(ServerLevel level, String reason) {
        // All three authored roots are in the same chunk. Install after its map is available.
        if (!ModDimensions.STARDEW_VALLEY.equals(level.dimension()) || !level.hasChunkAt(NORTH_PILLAR_POS)
                || DesertMapBootstrap.isPlacementInProgress()) return;
        for (var pos : new BlockPos[]{NORTH_PILLAR_POS, EAST_PILLAR_POS, WEST_PILLAR_POS}) {
            restore(level, pos, facingAt(pos, Direction.NORTH));
        }
    }

    public static void tick(ServerLevel level) {
        if (level.getGameTime() % 20 == 0) ensurePlaced(level, "level_tick");
    }

    public static void restore(ServerLevel level, BlockPos origin, Direction facing) {
        var pillar = (GalaxyPillarBlock) ModBlocks.GALAXY_PILLAR.get();
        var root = level.getBlockState(origin);
        if (!root.isAir() && (!root.is(pillar) || root.getValue(PART) != Part.MAIN)) return;
        if (root.isAir() && !level.getBlockState(origin.below()).is(ModBlocks.SAND.get())) return;

        Direction oldFacing = root.is(pillar) ? root.getValue(GalaxyPillarBlock.FACING) : facing;
        for (int i = 0; i < GalaxyPillarBlock.HEIGHT; i++) {
            var pos = origin.above(i);
            var current = level.getBlockState(pos);
            var expected = pillar.section(i, facing);
            if (current.equals(expected)) continue;
            if (i > 0 && !current.isAir()) {
                if (!current.is(pillar) || current.getValue(PART) != Part.EXTENSION
                        || (current.getValue(GalaxyPillarBlock.FACING) != oldFacing && current.getValue(GalaxyPillarBlock.FACING) != facing)
                        || (current.getValue(GalaxyPillarBlock.CELL) != 0 && current.getValue(GalaxyPillarBlock.CELL) != i)) break;
            }
            level.setBlock(pos, expected, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }
}
