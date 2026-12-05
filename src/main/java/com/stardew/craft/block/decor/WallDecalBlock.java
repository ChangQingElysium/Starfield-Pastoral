package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nonnull;

/** A thin decoration supported by every part of its wall footprint. */
public class WallDecalBlock extends MapDecorWallStaticBlock {
    private final boolean requiresFullBacking;

    /** Gallery paintings keep their model footprint and their original single wall anchor. */
    protected WallDecalBlock(Properties properties, String modelId, boolean boxCollision) {
        super(properties, modelId, boxCollision);
        this.requiresFullBacking = false;
    }

    public WallDecalBlock(Properties properties, String modelId) {
        this(properties, modelId, 4, 4, 28, 28);
    }

    public WallDecalBlock(Properties properties, String modelId, double minX, double minY, double maxX, double maxY) {
        this(properties, modelId, minX, minY, 15.5, maxX, maxY);
    }

    public WallDecalBlock(Properties properties, String modelId,
                          double minX, double minY, double minZ, double maxX, double maxY) {
        super(properties, modelId, minX, minY, minZ, maxX, maxY, 16);
        requiresFullBacking = true;
    }

    @Override
    protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        return context.getClickedFace().getAxis().isHorizontal()
                && super.canPlaceAtFacing(level, pos, facing, context)
                && placementPositions(pos, facing).stream().allMatch(cell -> level.getFluidState(cell).isEmpty());
    }

    @Override
    protected boolean canSurvive(@Nonnull BlockState state, @Nonnull LevelReader level, @Nonnull BlockPos pos) {
        if (!super.canSurvive(state, level, pos)) return false;
        if (!requiresFullBacking) return true;
        BlockPos main = state.getValue(PART) == Part.MAIN ? pos : findMainPos(level, pos, state);
        if (main == null) return false;
        Direction facing = state.getValue(FACING);
        for (BlockPos cell : placementPositions(main, facing)) {
            BlockPos support = cell.relative(facing.getOpposite());
            if (!level.getBlockState(support).isFaceSturdy(level, support, facing)) return false;
        }
        return true;
    }
}
