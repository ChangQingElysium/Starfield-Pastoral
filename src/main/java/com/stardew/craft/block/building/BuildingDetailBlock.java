package com.stardew.craft.block.building;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** One cell of a building fixture. Keep authored part numbers local when rotating the prefab. */
public class BuildingDetailBlock extends FacingBuildingBlock {
    private final Map<BlockState, VoxelShape> shapes = new IdentityHashMap<>();

    public BuildingDetailBlock(Properties properties, String blockId) {
        this(properties, state -> ModelVoxelShapeCache.variantShape(blockId, "facing=south"));
    }

    protected BuildingDetailBlock(Properties properties, Function<BlockState, VoxelShape> southShape) {
        super(properties);
        for (BlockState state : getStateDefinition().getPossibleStates()) {
            if (state.getValue(FACING) != Direction.SOUTH) {
                continue;
            }
            VoxelShape shape = southShape.apply(state);
            if (shape.isEmpty()) {
                throw new IllegalStateException("Missing building collision for " + state.getValues());
            }
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                int turns = ModelVoxelShapeCache.horizontalIndex(facing);
                shapes.put(state.setValue(FACING, facing), ModelVoxelShapeCache.rotateY(shape, turns).optimize());
            }
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state);
    }

    public static final class TwelveCells extends BuildingDetailBlock {
        private static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 11);

        public TwelveCells(Properties properties, String modelPrefix) {
            super(properties, state -> ModelVoxelShapeCache.requiredShape(modelPrefix + state.getValue(CELL)));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(CELL);
        }
    }

    public static final class SixCells extends BuildingDetailBlock {
        private static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 5);

        public SixCells(Properties properties, String modelPrefix) {
            super(properties, state -> ModelVoxelShapeCache.requiredShape(modelPrefix + state.getValue(CELL)));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(CELL);
        }
    }

    public static final class NineCells extends BuildingDetailBlock {
        private static final IntegerProperty CELL = IntegerProperty.create("cell", 0, 8);

        public NineCells(Properties properties, String modelPrefix) {
            super(properties, state -> ModelVoxelShapeCache.requiredShape(modelPrefix + state.getValue(CELL)));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(CELL);
        }
    }
}
