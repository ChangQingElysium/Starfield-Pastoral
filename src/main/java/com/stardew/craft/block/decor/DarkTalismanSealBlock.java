package com.stardew.craft.block.decor;

import com.mojang.serialization.MapCodec;
import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.item.PowerSpecialItemService;
import com.stardew.craft.manager.WitchWarpCaveService;
import com.stardew.craft.network.ObjectDialogueService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

/** Map-only Dark Talisman seal; access is enforced per player by the cave service. */
public final class DarkTalismanSealBlock extends HorizontalDirectionalBlock implements PortBlockInteraction {
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    private static final VoxelShape[][] OUTLINES = outlines();

    public DarkTalismanSealBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    private static VoxelShape[][] outlines() {
        var full = ModelVoxelShapeCache.shapeFromModelId("stardewcraft:block/dark_talisman_seal");
        var lower = Shapes.join(full, Shapes.block(), BooleanOp.AND);
        var upper = Shapes.join(full.move(0, -1, 0), Shapes.block(), BooleanOp.AND);
        return new VoxelShape[][]{
                ModelVoxelShapeCache.horizontalShapes(lower, Direction.NORTH),
                ModelVoxelShapeCache.horizontalShapes(upper, Direction.NORTH)
        };
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINES[state.getValue(HALF) == DoubleBlockHalf.LOWER ? 0 : 1]
                [ModelVoxelShapeCache.horizontalIndex(state.getValue(FACING))];
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos root = state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || !root.equals(WitchWarpCaveService.SEAL_POS)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer visitor && !PowerSpecialItemService.hasDarkTalisman(visitor)) {
            ObjectDialogueService.show(visitor, Component.literal("???"));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
