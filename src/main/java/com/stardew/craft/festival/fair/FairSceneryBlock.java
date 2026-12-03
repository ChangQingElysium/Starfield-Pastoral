package com.stardew.craft.festival.fair;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Split native models owned by the seasonal town template. Each family has its own tile palette. */
public abstract class FairSceneryBlock extends Block {
    protected FairSceneryBlock(SoundType sound) {
        super(Properties.of().noOcclusion().noLootTable().strength(-1, 3600000)
                .sound(sound).pushReaction(PushReaction.BLOCK));
    }

    protected abstract IntegerProperty tile();
    protected abstract VoxelShape[] shapes();

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(tile());
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes()[state.getValue(tile())];
    }


    public static final class CraftExhibit extends FairSceneryBlock {
        private static final VoxelShape[] SHAPES = FairSceneryShapes.load("craft_exhibits");
        private static final IntegerProperty TILE = IntegerProperty.create("tile", 0, SHAPES.length - 1);
        public CraftExhibit() { super(SoundType.WOOD); }
        @Override protected IntegerProperty tile() { return TILE; }
        @Override protected VoxelShape[] shapes() { return SHAPES; }
    }

    public static final class Pavilion extends FairSceneryBlock {
        private static final VoxelShape[] SHAPES = FairSceneryShapes.load("pavilion");
        private static final IntegerProperty TILE = IntegerProperty.create("tile", 0, SHAPES.length - 1);
        public Pavilion() { super(SoundType.WOOL); }
        @Override protected IntegerProperty tile() { return TILE; }
        @Override protected VoxelShape[] shapes() { return SHAPES; }
    }

    public static final class EntranceBanner extends FairSceneryBlock {
        private static final VoxelShape[] SHAPES = FairSceneryShapes.load("entrance_banner");
        private static final IntegerProperty TILE = IntegerProperty.create("tile", 0, SHAPES.length - 1);
        public EntranceBanner() { super(SoundType.WOOL); }
        @Override protected IntegerProperty tile() { return TILE; }
        @Override protected VoxelShape[] shapes() { return SHAPES; }
    }
}
