package com.stardew.craft.block.building;

import com.stardew.craft.blockentity.HutchSlimeBallEntity;
import com.stardew.craft.event.FarmAreaProtectionEvents;
import com.stardew.craft.farm.SlimeHutchRoom;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.time.StardewSimulationTaskScheduler;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import com.stardew.craft.weather.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

public final class HutchSlimeBallBlock extends Block implements EntityBlock, PortBlockInteraction {
    public static final IntegerProperty FRAME = IntegerProperty.create("frame", 0, 5);
    private static final VoxelShape BODY = box(1,0,1,15,16,15);

    public HutchSlimeBallBlock(Properties properties) { super(properties); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FRAME); }
    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new HutchSlimeBallEntity(pos, state); }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return BODY; }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer actor)) return InteractionResult.SUCCESS;
        if (FarmAreaProtectionEvents.isOnProtectedFarm(actor, pos)) return InteractionResult.FAIL;
        var room = SlimeHutchRoom.at(server, pos);
        if (room == null || !server.getBlockState(pos).is(this) || !server.removeBlock(pos, false)) return InteractionResult.FAIL;
        var local = pos.subtract(room.origin());
        var random = StardewDeterministicRandom.createFromDoubles(StardewTimeManager.get().getAbsoluteDay(),
                server.getSeed(), local.getX() * 77.0, (local.getZ() + 3) * 777.0, 2);
        int count = 10 + random.nextInt(11);
        for (int i = 0; i < count; i++) popResource(server, pos, new ItemStack(ModItems.SLIME_ITEM.get()));
        while (random.nextDouble() < .33) popResource(server, pos, new ItemStack(ModItems.PETRIFIED_SLIME.get()));
        burst(server, pos, actor);
        return InteractionResult.CONSUME;
    }

    private static void burst(ServerLevel level, BlockPos pos, ServerPlayer actor) {
        level.playSound(null, pos, ModSounds.MONSTER_SLIME_HIT.get(), SoundSource.BLOCKS, 1, 1);
        StardewSimulationTaskScheduler.schedule(level, 1, () ->
                level.playSound(null, pos, ModSounds.SLIMEDEAD.get(), SoundSource.BLOCKS, 1, 1));
        StardewSimulationTaskScheduler.schedule(level, 2, () ->
                level.playSound(null, pos, ModSounds.MONSTER_SLIME_HIT.get(), SoundSource.BLOCKS, 1, 1));
        var particle = ModParticles.HUTCH_BURST.get();
        double x = pos.getX()+.5, y = pos.getY()+.5, z = pos.getZ()+.5;
        // Count-zero packets carry the animation delay in milliseconds. Only the collector sees the five local copies.
        level.sendParticles(actor, particle, false, x, y+.125, z, 0, 0, 0, 0, 1);
        for (int i = 0; i < 4; i++) {
            double dx = (level.random.nextInt(65)-32)/64.0;
            double dy = (level.random.nextInt(65)-32)/64.0;
            level.sendParticles(actor, particle, false, x+dx, y+.125+dy, z, 0, i*100, 0, 0, 1);
        }
        level.sendParticles(particle, x-.25, y, z, 0, 0, 0, 0, 1);
        level.sendParticles(particle, x, y-.25, z, 0, 100, 0, 0, 1);
        level.sendParticles(particle, x+.25, y, z, 0, 200, 0, 0, 1);
    }
}
