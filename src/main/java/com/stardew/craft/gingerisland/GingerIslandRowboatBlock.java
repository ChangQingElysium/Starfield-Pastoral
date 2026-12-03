package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** One decorative rowboat: beached at its base, or with a shallow submerged keel. */
public final class GingerIslandRowboatBlock extends MapDecorStaticBlock {
    public static final BooleanProperty AFLOAT = BooleanProperty.create("afloat");
    private final String beachedModel;
    private final BoatCellCollision collision = new BoatCellCollision();

    public GingerIslandRowboatBlock(Properties properties, String model) {
        super(properties, model);
        beachedModel = model;
        registerDefaultState(defaultBlockState().setValue(AFLOAT, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(AFLOAT);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(AFLOAT,
                context.getLevel().getFluidState(context.getClickedPos().below()).is(FluidTags.WATER));
    }

    private String model(BlockState state) {
        return beachedModel + (state.getValue(AFLOAT) ? "_afloat" : "");
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        BlockPos main = findMainPos(level, pos, state);
        if (main == null) return Shapes.empty();
        BlockState actual = main.equals(pos) ? state : level.getBlockState(main);
        VoxelShape whole = rotateShapeForFacing(ModelVoxelShapeCache.shapeFromModelId(model(actual)), actual.getValue(FACING));
        BlockPos offset = main.subtract(pos);
        return whole.move(offset.getX(), offset.getY(), offset.getZ());
    }

    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return collision.shape(this, state, level, pos, this::model, () -> getShape(state, level, pos, context));
    }
}
