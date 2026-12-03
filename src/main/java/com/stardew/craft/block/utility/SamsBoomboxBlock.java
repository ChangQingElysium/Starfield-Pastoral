package com.stardew.craft.block.utility;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Sam's furniture 1309. The transport buttons shake the receiver for half a second. */
public final class SamsBoomboxBlock extends MapDecorStaticBlock {
    private static final IntegerProperty SHAKE = IntegerProperty.create("shake", 0, 5);

    public SamsBoomboxBlock(Properties properties) {
        super(properties, "stardewcraft:decor/common/sams_boombox", 1, 0, 3, 15, 16, 12);
        registerDefaultState(defaultBlockState().setValue(SHAKE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SHAKE);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player instanceof net.minecraft.server.level.ServerPlayer listener) {
            server.playSound(null, pos, ModSounds.OPENBOX.get(), SoundSource.BLOCKS, 1, 1);
            server.setBlock(pos, state.setValue(SHAKE, 5), Block.UPDATE_CLIENTS);
            server.scheduleTick(pos, this, 2);
            com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(listener,
                    new com.stardew.craft.network.payload.SamBoomboxPlayback(pos));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int phase = state.getValue(SHAKE);
        if (phase == 0) return;
        level.setBlock(pos, state.setValue(SHAKE, phase - 1), Block.UPDATE_CLIENTS);
        if (phase > 1) level.scheduleTick(pos, this, 2);
    }

}
