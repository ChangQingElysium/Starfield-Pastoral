package com.stardew.craft.block.festival;

import com.stardew.craft.block.shape.ModelVoxelShapeCache;
import com.stardew.craft.festival.desert.DesertFestivalWillyFishingService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Two columns of the seasonal noticeboard, each split at the native lighting cell boundary. */
public final class DesertFishingBoardBlock extends Block {
    private static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final IntegerProperty PART = IntegerProperty.create("part", 0, 3);
    private static final VoxelShape[][] SHAPES = new VoxelShape[4][4];

    static {
        for (int part = 0; part < 4; part++) {
            boolean left = part % 2 == 0;
            boolean upper = part >= 2;
            var board = box(left ? 2 : 0, upper ? 0 : 4, 5, left ? 16 : 14, upper ? 11 : 16, 9);
            var post = box(left ? 5 : 8, 0, 9, left ? 8 : 11, upper ? 8 : 16, 12);
            var brace = box(left ? 8 : 0, upper ? 4 : 6, 9, left ? 16 : 8, upper ? 6 : 8, 11);
            for (int turn = 0; turn < 4; turn++) SHAPES[part][turn] = ModelVoxelShapeCache.rotateY(Shapes.or(board, post, brace), turn);
        }
    }

    public DesertFishingBoardBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PART);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(PART)][ModelVoxelShapeCache.horizontalIndex(state.getValue(FACING))];
    }

    @Override
    protected boolean canBeReplaced(BlockState state, Fluid fluid) { return false; }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer guest) DesertFestivalWillyFishingService.openChallengeBoard(guest);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
