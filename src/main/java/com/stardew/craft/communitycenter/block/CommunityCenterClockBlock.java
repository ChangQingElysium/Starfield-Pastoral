package com.stardew.craft.communitycenter.block;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/** Wall-mounted architectural clock. The clicked face is the center of the dial. */
public final class CommunityCenterClockBlock extends MapDecorStaticBlock implements EntityBlock {
    private static final VoxelShape CASE = Shapes.or(
            box(-15, -2, 7, 31, 18, 16), box(-11, -9, 7, 27, 25, 16),
            box(-5, -13, 7, 21, 29, 16), box(0, -15, 7, 16, 31, 16),
            box(6, 6, 4.75, 10, 10, 7));

    public CommunityCenterClockBlock() {
        super(Properties.of().strength(1.5F, 3.0F).sound(SoundType.COPPER)
                .noOcclusion().pushReaction(PushReaction.BLOCK), "stardewcraft:block/community_center/clock/case");
    }

    @Override protected VoxelShape canonicalShape() { return CASE; }

    @Override public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        if (!face.getAxis().isHorizontal()) return null;
        BlockPos center = context.getClickedPos();
        BlockState state = defaultBlockState().setValue(FACING, face);
        return state.canSurvive(context.getLevel(), center)
                && canPlaceAtFacing(context.getLevel(), center, face, context) ? state : null;
    }

    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(PART) != Part.MAIN) return super.canSurvive(state, level, pos);
        Direction face = state.getValue(FACING);
        BlockPos wall = pos.relative(face.getOpposite());
        return level.getBlockState(wall).isFaceSturdy(level, wall, face);
    }

    @Override public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN ? new Movement(pos, state) : null;
    }

    public static final class Movement extends BlockEntity {
        public Movement(BlockPos pos, BlockState state) {
            super(ModBlockEntities.COMMUNITY_CENTER_CLOCK.get(), pos, state);
        }
    }
}
