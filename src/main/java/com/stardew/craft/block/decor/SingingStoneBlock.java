package com.stardew.craft.block.decor;

import com.stardew.craft.item.ModItems;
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
import net.minecraft.world.phys.shapes.Shapes;

public final class SingingStoneBlock extends PaintedBookcaseBlock {
    private static final IntegerProperty SHAKE = IntegerProperty.create("shake", 0, 2);

    public SingingStoneBlock(Properties properties) {
        super(properties, "museum/singing_stone/original", Shapes.or(
                box(1, 0, 1, 15, 4, 15), box(6, 1, 0, 10, 3, 1),
                box(2, 4, 2, 14, 20, 14), box(3, 20, 3, 13, 22, 13),
                box(5, 22, 5, 11, 24, 11), box(7, 24, 7, 9, 26, 9)));
    }

    @Override
    protected IntegerProperty cellProperty() {
        return TwoHigh.SECTION;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SHAKE);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (player.getMainHandItem().is(ModItems.PAINTBRUSH.get())) return InteractionResult.PASS;
        BlockPos root = findMainPos(level, pos, state);
        if (root == null) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            // Original crystal cue uses 0..2300 cents in semitone steps, centred on 1200.
            float pitch = (float) Math.pow(2, (server.random.nextInt(24) - 12) / 12.0);
            server.playSound(null, root, ModSounds.CRYSTAL.get(), SoundSource.BLOCKS, 1, pitch);
            shake(server, root, 1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private void shake(ServerLevel level, BlockPos root, int phase) {
        for (BlockPos pos : new BlockPos[]{root, root.above()}) {
            BlockState cell = level.getBlockState(pos);
            if (cell.is(this)) level.setBlock(pos, cell.setValue(SHAKE, phase), Block.UPDATE_CLIENTS);
        }
        if (phase != 0) level.scheduleTick(root, this, 1);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        shake(level, pos, state.getValue(SHAKE) == 1 ? 2 : 0);
    }
}
