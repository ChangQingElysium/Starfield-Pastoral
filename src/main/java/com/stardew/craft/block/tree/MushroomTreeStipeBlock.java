package com.stardew.craft.block.tree;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class MushroomTreeStipeBlock extends NewTreePartBlock {
    public MushroomTreeStipeBlock(Properties properties) {
        super(properties, false);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return ModelVoxelShapeCache.variantShape("stardewcraft:mushroom_tree_root", "");
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getShape(state, level, pos, context);
    }

    public static final class Stem extends MushroomTreeStipeBlock {
        public static final BooleanProperty UPPER = BooleanProperty.create("upper");

        public Stem(Properties properties) {
            super(properties);
            registerDefaultState(defaultBlockState().setValue(UPPER, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(UPPER);
        }

        @Override
        public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return ModelVoxelShapeCache.variantShape("stardewcraft:mushroom_tree_stem", "upper=" + state.getValue(UPPER));
        }
    }
}
