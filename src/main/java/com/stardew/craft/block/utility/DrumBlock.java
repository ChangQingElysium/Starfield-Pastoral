package com.stardew.craft.block.utility;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.event.FarmAreaProtectionEvents;
import com.stardew.craft.npc.runtime.NpcInteractionService;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

public final class DrumBlock extends Block implements PortBlockInteraction {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty TONE = IntegerProperty.create("tone", 0, 6);
    // Each step lasts 200 ms. The first lifts the drum, the rest complete the one-second retrigger delay.
    public static final IntegerProperty PULSE = IntegerProperty.create("pulse", 0, 5);
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 4, 16);
    private static final List<Supplier<SoundEvent>> VOICES = List.of(ModSounds.DRUMKIT0, ModSounds.DRUMKIT1,
            ModSounds.DRUMKIT2, ModSounds.DRUMKIT3, ModSounds.DRUMKIT4, ModSounds.DRUMKIT5, ModSounds.DRUMKIT6);

    public DrumBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(TONE, 0).setValue(PULSE, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TONE, PULSE);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
                                               LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (side == Direction.DOWN && !state.canSurvive(level, pos)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, side, neighbor, level, pos, neighborPos);
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                          Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) {
            if (level.dimension() == ModDimensions.STARDEW_VALLEY && !serverPlayer.isCreative()
                    && !FarmAreaProtectionEvents.canModifyAt(serverPlayer, pos)) return InteractionResult.FAIL;
            strike(serverPlayer.serverLevel(), pos, state.cycle(TONE));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public void playFromAdjacentTile(ServerPlayer player, BlockPos pos, BlockState state) {
        if (state.getValue(PULSE) == 0 && !NpcInteractionService.isInNpcDialogue(player)
                && !ServerCutsceneTracker.isActive(player.getUUID())) {
            strike(player.serverLevel(), pos, state);
        }
    }

    private void strike(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state.setValue(PULSE, 5), Block.UPDATE_CLIENTS);
        level.playSound(null, pos, VOICES.get(state.getValue(TONE)).get(), SoundSource.BLOCKS, 1, 1);
        level.scheduleTick(pos, this, 4);
    }

    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int pulse = state.getValue(PULSE);
        if (pulse == 0) return;
        level.setBlock(pos, state.setValue(PULSE, pulse - 1), Block.UPDATE_CLIENTS);
        if (pulse > 1) level.scheduleTick(pos, this, 4);
    }
}
