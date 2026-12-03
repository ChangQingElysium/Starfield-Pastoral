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

/** Map-owned pieces of the fair's shooting gallery. Bounds come from the same profiles as its models. */
public final class FairGallerySceneryBlock extends Block {
    private static final int SKY_CEILING = 80;
    private static final VoxelShape[] SHAPES = FairSceneryShapes.load("gallery_shapes");
    public static final IntegerProperty TILE = IntegerProperty.create("tile", 0, SHAPES.length - 1);

    public FairGallerySceneryBlock() {
        super(Properties.of().noOcclusion().noLootTable().strength(-1, 3600000).sound(SoundType.SAND)
                .pushReaction(PushReaction.BLOCK).lightLevel(state -> state.getValue(TILE) <= SKY_CEILING ? 15 : 0)
                .emissiveRendering((state, world, pos) -> state.getValue(TILE) <= SKY_CEILING));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TILE);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(TILE)];
    }

    @Override public String getDescriptionId() {
        return "stardewcraft.fair.slingshot.title";
    }
}
