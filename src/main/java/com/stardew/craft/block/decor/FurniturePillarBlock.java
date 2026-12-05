package com.stardew.craft.block.decor;

import com.stardew.craft.blockentity.PillarGeoBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class FurniturePillarBlock extends PaintedBookcaseBlock {
    public static final IntegerProperty HEIGHT_INDEX = IntegerProperty.create("cell", 0, 2);

    public FurniturePillarBlock(Properties properties) {
        this(properties, "ceramic_pillar", box(0, 0, 0, 16, 48, 16));
    }

    private FurniturePillarBlock(Properties properties, String id, VoxelShape shape) {
        super(properties, "pillars/" + id + "/original", shape);
    }

    @Override
    protected IntegerProperty cellProperty() {
        return HEIGHT_INDEX;
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacent, Direction side) {
        if (adjacent.getBlock() instanceof FurniturePillarBlock) {
            // Every foot covers the crown below. A narrow gold crown leaves the foot's rim visible.
            if (side == Direction.UP) return adjacent.getValue(HEIGHT_INDEX) == 0;
            if (side == Direction.DOWN) return !(adjacent.getBlock() instanceof Gold)
                    && adjacent.getValue(HEIGHT_INDEX) == 2;
            // Only the foot of a gold column reaches the horizontal cell boundary.
            return adjacent.is(this) && adjacent.getValue(HEIGHT_INDEX).equals(state.getValue(HEIGHT_INDEX));
        }
        return super.skipRendering(state, adjacent, side);
    }

    /** Keep the original root entity so existing columns can upgrade their two unnumbered cells. */
    public static final class Gold extends FurniturePillarBlock implements EntityBlock {
        public Gold(Properties properties) {
            super(properties, "pillar", Shapes.or(box(0, 0, 0, 16, 2, 16), box(2, 2, 2, 14, 13, 14),
                    box(4, 13, 4, 12, 43, 12), box(1, 43, 1, 15, 48, 15)));
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return state.getValue(PART) == Part.MAIN ? new PillarGeoBlockEntity(pos, state) : null;
        }

        @Override
        protected CellOffset findOffsetForExtension(BlockGetter level, BlockPos pos, BlockState state) {
            if (state.getValue(HEIGHT_INDEX) != 0) return super.findOffsetForExtension(level, pos, state);
            for (int dy = 1; dy <= 2; dy++) {
                BlockState below = level.getBlockState(pos.below(dy));
                if (!below.is(this) || below.getValue(FACING) != state.getValue(FACING)) break;
                if (below.getValue(PART) == Part.MAIN) return new CellOffset(0, dy, 0);
            }
            return null;
        }

        @Override
        protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
            // Legacy map placements did not require a supporting floor.
            return state.getValue(PART) == Part.MAIN || findOffsetForExtension(level, pos, state) != null;
        }
    }
}
