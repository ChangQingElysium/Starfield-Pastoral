package com.stardew.craft.gingerisland;

import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Retire orphan canopy/forge-envelope cells after loading, without chunk tickets or moving MAIN. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class ParrotPlatformFootprintMigration {
    private static final Map<ServerLevel, LinkedHashSet<Long>> PENDING = ServerScopedState.track("ParrotPlatformFootprintMigration.PENDING", new IdentityHashMap<>());
    private ParrotPlatformFootprintMigration() {}

    @SubscribeEvent public static void loaded(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk)
            PENDING.computeIfAbsent(level, ignored -> new LinkedHashSet<>()).add(chunk.getPos().toLong());
    }

    @SubscribeEvent public static void unloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) PENDING.remove(level);
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var pending = PENDING.get(level);
        if (pending == null) return;
        var centers = new java.util.ArrayList<ChunkPos>();
        var iterator = pending.iterator();
        while (iterator.hasNext() && centers.size() < 2) {
            centers.add(new ChunkPos(iterator.next())); iterator.remove();
        }
        if (pending.isEmpty()) PENDING.remove(level);
        var visited = new LinkedHashSet<Long>();
        for (ChunkPos center : centers) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            int x = center.x + dx, z = center.z + dz;
            if (!visited.add(ChunkPos.asLong(x, z))) continue;
            // Revisit neighbours when a previously missing owner chunk loads.
            var chunk = level.getChunkSource().getChunkNow(x, z);
            if (chunk != null) clean(level, chunk);
        }
    }

    private static void clean(ServerLevel level, LevelChunk chunk) {
        for (int sectionIndex = 0; sectionIndex < chunk.getSectionsCount(); sectionIndex++) {
            var section = chunk.getSection(sectionIndex);
            if (!section.maybeHas(state -> (state.getBlock() instanceof ParrotPlatformBlock
                    || state.getBlock() instanceof CrystalCaveStatueBlock
                    || state.getBlock() instanceof IslandWorkstationBlock station && station.isForge())
                    && state.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.EXTENSION)) continue;
            int baseY = chunk.getSectionYFromSectionIndex(sectionIndex) * 16;
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                var state = section.getBlockState(x, y, z);
                if (!(state.getBlock() instanceof ParrotPlatformBlock)
                        && !(state.getBlock() instanceof CrystalCaveStatueBlock)
                        && !(state.getBlock() instanceof IslandWorkstationBlock station && station.isForge())) continue;
                var pos = new BlockPos(chunk.getPos().getMinBlockX() + x, baseY + y, chunk.getPos().getMinBlockZ() + z);
                boolean obsolete = state.getBlock() instanceof ParrotPlatformBlock platform
                        ? platform.canDiscardOrphan(level, pos, state)
                        : state.getBlock() instanceof CrystalCaveStatueBlock statue ? statue.canDiscardOrphan(level,pos,state)
                        : ((IslandWorkstationBlock) state.getBlock()).canDiscardOrphan(level, pos, state);
                if (obsolete)
                    MapDecorStaticBlock.runWithDropsSuppressed(() -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2 | 16));
            }
        }
    }
}
