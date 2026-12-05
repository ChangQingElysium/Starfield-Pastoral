package com.stardew.craft.communitycenter.block;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import com.stardew.craft.communitycenter.CinemaConcessions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

public final class CinemaCheckoutBlock extends Block implements PortBlockInteraction {
    /** Points toward the staff aisle. The customer display looks the opposite way. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private final boolean register;
    private final VoxelShape[] shapes;

    public CinemaCheckoutBlock(String model, SoundType sound) {
        super(Properties.of().strength(-1, 3600000).noLootTable().noOcclusion()
                .sound(sound).pushReaction(PushReaction.BLOCK));
        this.register = model.equals("register");
        shapes = ModelVoxelShapeCache.horizontalShapes(
                "stardewcraft:block/cinema/checkout/" + model, Direction.NORTH);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes[ModelVoxelShapeCache.horizontalIndex(state.getValue(FACING))];
    }

    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override public BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!register) return InteractionResult.PASS;
        if (player instanceof ServerPlayer buyer) CinemaConcessions.open(buyer, pos);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
