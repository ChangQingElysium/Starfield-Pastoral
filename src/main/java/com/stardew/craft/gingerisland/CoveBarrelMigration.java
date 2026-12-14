package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Migrate only identifiable scene parts at the seven former cask sites. */
final class CoveBarrelMigration {
    private static final List<BlockPos> FIXED = List.of(new BlockPos(250,50,1907), new BlockPos(250,50,1912),
            new BlockPos(261,50,1902), new BlockPos(265,51,1889), new BlockPos(266,50,1904), new BlockPos(268,50,1908));
    private static final BlockPos BAR = new BlockPos(263,51,1896);
    private static final List<BlockPos> LIGHTS = List.of(new BlockPos(238,55,1893), new BlockPos(252,55,1896),
            new BlockPos(258,55,1905), new BlockPos(268,54,1908), new BlockPos(262,54,1917));

    static void update(ServerLevel level) {
        update(level, BlockPos.ZERO);
    }

    static void update(ServerLevel level, BlockPos offset) {
        var bar = BAR.offset(offset);
        var lights = LIGHTS.stream().map(pos -> pos.offset(offset)).toList();
        if (level.hasChunkAt(bar.east()) && level.isPositionEntityTicking(bar.east())) clearSide(level, bar);
        for (var authored : FIXED) {
            var foot = authored.offset(offset);
            if (!level.hasChunkAt(foot) || !level.hasChunkAt(foot.east())
                    || !level.isPositionEntityTicking(foot) || !level.isPositionEntityTicking(foot.east())) continue;
            if (!legacy(level.getBlockState(foot), MapDecorStaticBlock.Part.MAIN)) continue;
            if (lights.stream().anyMatch(pos -> !level.hasChunkAt(pos) || !level.isPositionEntityTicking(pos))) continue;
            var lamp = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
            for (var pos : lights) {
                if (level.isEmptyBlock(pos) && lamp.canSurvive(level,pos)) level.setBlockAndUpdate(pos,lamp);
            }
            var barrel = ModBlocks.BARREL.get().defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.NORTH);
            var head = level.getBlockState(foot.above());
            if (!head.isAir() && !legacy(head, MapDecorStaticBlock.Part.EXTENSION)) continue;
            clearSide(level, foot);
            write(level, foot, barrel);
            write(level, foot.above(), barrel.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION));
        }
    }

    private static void clearSide(ServerLevel level, BlockPos foot) {
        for (var pos : List.of(foot.east(), foot.east().above())) {
            if (legacy(level.getBlockState(pos), MapDecorStaticBlock.Part.EXTENSION)) write(level, pos, Blocks.AIR.defaultBlockState());
        }
    }

    private static boolean legacy(BlockState state, MapDecorStaticBlock.Part part) {
        return state.is(ModBlocks.PIRATE_WIDE_CASK.get()) && state.getValue(MapDecorStaticBlock.PART) == part
                && state.getValue(MapDecorStaticBlock.FACING) == Direction.NORTH;
    }

    private static void write(ServerLevel level, BlockPos pos, BlockState state) {
        MapDecorStaticBlock.replaceStructureCell(level,pos,state,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }
}
