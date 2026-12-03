package com.stardew.craft.communitycenter.block;

import com.stardew.craft.communitycenter.CinemaConcessions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

/** A counter sample belongs to the foyer and is never a food pickup. */
public final class CinemaConcessionBlock extends Block implements PortBlockInteraction {
    public static final BooleanProperty PIZZA = BooleanProperty.create("pizza");
    private static final VoxelShape PLATE = box(1, 0, 1, 15, 2.5, 15);
    private static final VoxelShape CARTON = box(4, 0, 4, 12, 14, 12);

    public CinemaConcessionBlock() {
        super(Properties.of().noOcclusion().noLootTable().strength(-1, 3600000)
                .sound(SoundType.WOOL).pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(PIZZA, false)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(PIZZA, BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(PIZZA) ? PLATE : CARTON;
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer buyer) CinemaConcessions.open(buyer, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
