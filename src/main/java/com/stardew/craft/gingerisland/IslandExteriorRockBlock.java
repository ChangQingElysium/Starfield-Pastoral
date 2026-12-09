package com.stardew.craft.gingerisland;

import com.stardew.craft.block.shape.StateShapeCache;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Existing authored exterior-rock modules with terrain occlusion instead of prop lighting. */
public final class IslandExteriorRockBlock extends GingerIslandStateDecorBlock {
    public static final EnumProperty<Half> HALF = BlockStateProperties.HALF;
    public IslandExteriorRockBlock(Properties properties, GingerIslandAssets.BlockAsset asset) {
        super(properties, asset);
        registerDefaultState(defaultBlockState().setValue(VARIANT, 0).setValue(HALF, Half.BOTTOM));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(VARIANT, HALF);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        if (state == null) return null;
        boolean top = context.getClickedFace() == Direction.DOWN || context.getClickedFace() != Direction.UP
                && context.getClickLocation().y - context.getClickedPos().getY() > .5;
        return state.setValue(HALF, top ? Half.TOP : Half.BOTTOM);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = super.getShape(state, level, pos, context);
        if (state.getValue(HALF) == Half.BOTTOM) return shape;
        return flipped.get(shape, source -> {
            VoxelShape result = Shapes.empty();
            for (var box : source.toAabbs()) result = Shapes.or(result,
                    Shapes.box(box.minX, 1 - box.maxY, box.minZ, box.maxX, 1 - box.minY, box.maxZ));
            return result.optimize();
        });
    }

    private final StateShapeCache<VoxelShape, VoxelShape> flipped = new StateShapeCache<>();

    @Override public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return getShape(state, level, pos, CollisionContext.empty());
    }

    @Override public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return !Block.isShapeFullBlock(getOcclusionShape(state, level, pos));
    }

    @Override public int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return Block.isShapeFullBlock(getOcclusionShape(state, level, pos)) ? level.getMaxLightLevel() : 0;
    }

    @Override public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return Block.isShapeFullBlock(getOcclusionShape(state, level, pos)) ? .2F : 1F;
    }
}
