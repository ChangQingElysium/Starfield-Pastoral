package com.stardew.craft.communitycenter.block;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.event.InteriorPortalInteractionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

/** Structure-owned door and surround. Each segment uses the same guarded entrance as the porch. */
public final class CommunityCenterEntranceBlock extends Block implements PortBlockInteraction {
    public static final IntegerProperty SEGMENT = IntegerProperty.create("segment", 0, 8);

    public CommunityCenterEntranceBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(SEGMENT, 0)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SEGMENT, BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING,
                rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) return state;
        int segment = state.getValue(SEGMENT);
        return rotate(state, mirror.getRotation(state.getValue(BlockStateProperties.HORIZONTAL_FACING)))
                .setValue(SEGMENT, segment / 3 * 3 + 2 - segment % 3);
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        int segment = state.getValue(SEGMENT);
        if (!level.dimension().equals(ModDimensions.STARDEW_VALLEY)
                || !pos.equals(new BlockPos(55 - segment % 3, 67 + segment / 3, -50))) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) {
            InteriorPortalInteractionEvents.handlePortalInteraction(serverPlayer, "community_center_enter");
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
