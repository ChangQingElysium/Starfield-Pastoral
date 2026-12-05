package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;

/** Ballasted barrier. Keep its collision continuous over the two occupied cells. */
public final class CinemaTrafficConeBlock extends MapDecorStaticBlock {
    public CinemaTrafficConeBlock() {
        super(Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(1.0F).sound(SoundType.WOOD)
                        .noOcclusion().pushReaction(PushReaction.BLOCK),
                "stardewcraft:block/facade/cinema_traffic_cone/body", 1, 0, 1, 15, 24, 15);
    }

    @Override protected VoxelShape shapeForPart(Direction facing, CellOffset offset) {
        return Shapes.join(super.shapeForPart(facing, offset), Shapes.block(), BooleanOp.AND);
    }

    @Override protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        return super.canPlaceAtFacing(level, pos, facing, context)
                && level.getFluidState(pos).isEmpty() && level.getFluidState(pos.above()).isEmpty()
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                && (context.getPlayer()==null || context.getPlayer().mayUseItemAt(pos.above(), Direction.UP, context.getItemInHand()))
                && level.isUnobstructed(defaultBlockState(), pos, net.minecraft.world.phys.shapes.CollisionContext.empty())
                && level.isUnobstructed(null, shapeForPart(facing, new CellOffset(0, 1, 0)).move(pos.getX(), pos.getY() + 1, pos.getZ()));
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return super.canSurvive(state, level, pos) && (state.getValue(PART) != Part.MAIN
                || level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP));
    }
}
