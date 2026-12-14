package com.stardew.craft.block.utility;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import com.stardew.craft.block.shape.StateShapeCache;
import com.stardew.craft.blockentity.AutoPetterBlockEntity;
import com.stardew.craft.blockentity.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

@SuppressWarnings("null")
public class AutoPetterBlock extends MapUtilityStaticBlock implements EntityBlock {
    public static final BooleanProperty WORKING = BooleanProperty.create("working");

    private final StateShapeCache<BlockState, VoxelShape> restingShapes = new StateShapeCache<>();

    public AutoPetterBlock(Properties properties) {
        super(properties, "stardewcraft:block/utility/auto_petter_collision");
        registerDefaultState(defaultBlockState().setValue(WORKING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(WORKING);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return UtilityMachineRenderState.forWorkingState(state.getValue(WORKING), state.getValue(PART) == Part.EXTENSION);
    }

    @Override
    protected VoxelShape shapeForPart(Direction facing, CellOffset offset) {
        return clippedPartShape(facing, offset);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        boolean upper = state.getValue(PART) == Part.EXTENSION;
        var main = upper ? level.getBlockState(pos.below()) : state;
        if (!main.is(this)) return Shapes.empty();
        Direction facing = state.getValue(FACING);
        if (main.getValue(WORKING)) {
            // Moving hands use a steady swept volume so animal collisions never pulse mid-turn.
            return super.getShape(state, level, pos, context);
        }
        return restingShapes.get(state, key -> {
            var idle = rotateShapeForFacing(ModelVoxelShapeCache.shape("stardewcraft:block/utility/auto_petter"), facing);
            return Shapes.join(idle.move(0, upper ? -1 : 0, 0), Shapes.block(), BooleanOp.AND);
        });
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN ? new AutoPetterBlockEntity(pos, state) : null;
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || state.getValue(PART) == Part.EXTENSION || type != ModBlockEntities.AUTO_PETTER.get()) {
            return null;
        }
        return (world, pos, current, be) -> AutoPetterBlockEntity.serverTick(world, pos, current, (AutoPetterBlockEntity) be);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection();
        return canPlaceAtFacing(context.getLevel(), context.getClickedPos(), facing, context)
                ? defaultBlockState().setValue(FACING, facing) : null;
    }
}
