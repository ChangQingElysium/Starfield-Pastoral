package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.Shapes;

public final class CinemaBillboardBlock extends RoadsideBillboardBlock {
    public CinemaBillboardBlock() {
        super(Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(3.0F).sound(SoundType.METAL)
                        .noOcclusion().pushReaction(PushReaction.BLOCK),
                "stardewcraft:block/cinema/billboard/held",
                Shapes.or(Block.box(0, 0, 0, 64, 2, 12), Block.box(0, 32, 2, 64, 80, 9),
                        Block.box(19, 42, 1, 46, 55, 3), Block.box(2, 41, 8, 62, 44, 11),
                        Block.box(2, 67, 8, 62, 70, 11), Block.box(6, 4, 5, 10, 32, 9),
                        Block.box(54, 4, 5, 58, 32, 9), Block.box(5, 2, 4, 11, 4, 10), Block.box(53, 2, 4, 59, 4, 10)));
    }

    @Override protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        return super.canPlaceAtFacing(level, pos, facing, context) && placementPositions(pos, facing).stream()
                .allMatch(cell -> level.getFluidState(cell).isEmpty());
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return super.canSurvive(state, level, pos) && (localOffset(state.getValue(CELL)).getY() != 0
                || level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP));
    }
}
