package com.stardew.craft.weather.ecology;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import com.stardew.craft.block.tree.NewTreePartBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Model sections keep their own chunk lighting and remain members of one registered tree. */
public final class GreenRainTreeBlocks {
    private GreenRainTreeBlocks() {}

    /** The first three original growth stages occupy the same planted cell. */
    public static final class Seedling extends com.stardew.craft.block.tree.WildTreeSaplingBlock {
        public static final IntegerProperty AGE = IntegerProperty.create("age", 0, 2);

        public Seedling(com.stardew.craft.tree.WildTrees.Def species, Properties properties) {
            super(species, 0, properties);
            registerDefaultState(defaultBlockState().setValue(AGE, 0));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(AGE);
        }

        @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return switch (state.getValue(AGE)) {
                case 0 -> box(5, 0, 5, 11, 3, 11);
                case 1 -> box(4, 0, 4, 12, 9, 12);
                default -> box(2, 0, 2, 14, 14, 14);
            };
        }
    }

    public static Block crown(BlockBehaviour.Properties props, int sections) {
        var section = IntegerProperty.create("section", 0, sections - 1);
        return new Block(props) {
            @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
                builder.add(section);
            }

            @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
                return ModelVoxelShapeCache.variantShape(BuiltInRegistries.BLOCK.getKey(this).toString(),
                        "section=" + state.getValue(section));
            }
        };
    }

    public static final class DeciduousRoot extends com.stardew.craft.block.tree.TreeMoss.Root {
        public static final BooleanProperty BARE = BooleanProperty.create("bare");

        public DeciduousRoot(Properties properties) {
            super(properties);
            registerDefaultState(defaultBlockState().setValue(BARE, false));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(BARE);
        }
    }

    public static final class DeciduousLog extends com.stardew.craft.block.tree.TreeMoss.Log {
        public static final IntegerProperty PART = IntegerProperty.create("bare_part", 0, 7);

        public DeciduousLog(Properties properties) {
            super(properties);
            registerDefaultState(defaultBlockState().setValue(PART, 0));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(PART);
        }
    }

    public static final class FernRoot extends NewTreePartBlock {
        public static final BooleanProperty FELLED = BooleanProperty.create("felled");

        public FernRoot(Properties properties) {
            super(properties, true);
            registerDefaultState(defaultBlockState().setValue(FELLED, false));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FELLED);
        }
    }
}
