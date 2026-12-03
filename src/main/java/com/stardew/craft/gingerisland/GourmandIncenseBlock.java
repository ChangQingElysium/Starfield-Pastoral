package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** IslandFarmCave emits smoke every 1250 ms. Incense is not an open flame or a lamp. */
@com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber(modid = com.stardew.craft.StardewCraft.MODID)
public final class GourmandIncenseBlock extends MapDecorStaticBlock {
    private static final java.util.Map<ServerLevel, java.util.Set<Long>> LOADED = new java.util.IdentityHashMap<>();

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void chunkLoaded(net.minecraftforge.event.level.ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level
                && event.getChunk() instanceof net.minecraft.world.level.chunk.LevelChunk chunk)
            synchronized (LOADED) {
                LOADED.computeIfAbsent(level, ignored -> new java.util.LinkedHashSet<>()).add(chunk.getPos().toLong());
            }
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void levelUnloaded(net.minecraftforge.event.level.LevelEvent.Unload event) {
        synchronized (LOADED) { LOADED.remove(event.getLevel()); }
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void startExistingIncense(com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var chunks = new java.util.ArrayList<Long>();
        synchronized (LOADED) {
            var pending = LOADED.get(level);
            if (pending == null) return;
            var it = pending.iterator();
            while (it.hasNext() && chunks.size() < 2) { chunks.add(it.next()); it.remove(); }
            if (pending.isEmpty()) LOADED.remove(level);
        }
        for (long key : chunks) {
            var cp = new net.minecraft.world.level.ChunkPos(key);
            var chunk = level.getChunkSource().getChunkNow(cp.x, cp.z);
            if (chunk == null) continue;
            for (int i = 0; i < chunk.getSectionsCount(); i++) {
                var section = chunk.getSection(i);
                if (!section.maybeHas(s -> s.getBlock() instanceof GourmandIncenseBlock && s.getValue(PART) == Part.MAIN)) continue;
                int baseY = chunk.getSectionYFromSectionIndex(i) * 16;
                for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                    var state = section.getBlockState(x, y, z);
                    if (state.getBlock() instanceof GourmandIncenseBlock incense && state.getValue(PART) == Part.MAIN)
                        level.scheduleTick(new BlockPos(cp.getMinBlockX() + x, baseY + y, cp.getMinBlockZ() + z), incense, 25);
                }
            }
        }
    }

    public GourmandIncenseBlock(Properties properties, String model) { super(properties, model); }

    @Override protected boolean canPlaceAtFacing(Level level, BlockPos pos, net.minecraft.core.Direction facing,
            net.minecraft.world.item.context.BlockPlaceContext context) {
        if (!super.canPlaceAtFacing(level, pos, facing, context)) return false;
        return placementPositions(pos, facing).stream().allMatch(p -> level.getFluidState(p).isEmpty());
    }

    @Override public void onPlace(BlockState state, Level level, BlockPos pos,
                                     BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        if (!level.isClientSide && state.getValue(PART) == Part.MAIN)
            level.scheduleTick(pos, this, 25);
    }

    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(PART) != Part.MAIN) return;
        // The mouth is centered on X/Z; rotation does not move the socket.
        if (level.getFluidState(pos).isEmpty() && level.getFluidState(pos.above()).isEmpty())
            level.sendParticles(ParticleTypes.SMOKE, pos.getX() + .5, pos.getY() + 21.0 / 16,
                    pos.getZ() + .5, 0, 0, .015, 0, 1);
        level.scheduleTick(pos, this, 25);
    }
}
