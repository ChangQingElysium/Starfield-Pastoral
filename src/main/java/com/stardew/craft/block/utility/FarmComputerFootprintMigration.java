package com.stardew.craft.block.utility;

import com.stardew.craft.server.ServerScopedState;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.LevelEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/** Repair furniture whose authored footprint changed, after chunk loading. */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class FarmComputerFootprintMigration {
    private static final Map<ServerLevel, LinkedHashMap<Long, LevelChunk>> PENDING = ServerScopedState.track("FarmComputerFootprintMigration.PENDING", new IdentityHashMap<>());
    private FarmComputerFootprintMigration() {}

    @SubscribeEvent
    public static void loaded(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
            var pending = PENDING.computeIfAbsent(level, ignored -> new LinkedHashMap<>());
            if (hasInstrument(chunk)) {
                pending.remove(chunk.getPos().toLong());
                var previous = new LinkedHashMap<>(pending);
                pending.clear();
                pending.put(chunk.getPos().toLong(), chunk);
                pending.putAll(previous);
            }
            else pending.put(chunk.getPos().toLong(), chunk);
        }
    }

    @SubscribeEvent
    public static void unloaded(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var pending = PENDING.get(level);
        if (pending != null) pending.remove(event.getChunk().getPos().toLong(), event.getChunk());
    }

    @SubscribeEvent
    public static void unloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) PENDING.remove(level);
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var pending = PENDING.get(level);
        if (pending == null) return;
        // Never update neighbors from ChunkEvent.Load, which can run inside a managed chunk wait.
        var batch = new java.util.ArrayList<LevelChunk>();
        var iterator = pending.values().iterator();
        while (iterator.hasNext() && batch.size() < 2) {
            batch.add(iterator.next());
            iterator.remove();
        }
        if (pending.isEmpty()) PENDING.remove(level);
        for (var chunk : batch) {
            var current = level.getChunkSource().getChunkNow(chunk.getPos().x, chunk.getPos().z);
            if (current == null && hasInstrument(chunk)) {
                // A loaded event can arrive just before the chunk is published
                // to the full-chunk cache. Try again after publication.
                PENDING.computeIfAbsent(level, ignored -> new LinkedHashMap<>()).putIfAbsent(chunk.getPos().toLong(), chunk);
            }
            if (current != chunk) continue;
            for (int sectionIndex = 0; sectionIndex < chunk.getSectionsCount(); sectionIndex++) {
                var section = chunk.getSection(sectionIndex);
                if (!section.maybeHas(FarmComputerFootprintMigration::needsRepair)) continue;
                int baseY = chunk.getSectionYFromSectionIndex(sectionIndex) * 16;
                for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                    var state = section.getBlockState(x, y, z);
                    if (!needsRepair(state)) continue;
                    var pos = new BlockPos(chunk.getPos().getMinBlockX() + x, baseY + y, chunk.getPos().getMinBlockZ() + z);
                    var furniture = (MapDecorStaticBlock) state.getBlock();
                    if (isInstrument(state)) repairInstrument(level, furniture, pos, state);
                    else furniture.placeExtensions(level, pos, state);
                }
            }
        }
    }

    private static boolean hasInstrument(LevelChunk chunk) {
        for (var section : chunk.getSections()) {
            if (section.maybeHas(FarmComputerFootprintMigration::isInstrument)) return true;
        }
        return false;
    }

    private static boolean needsRepair(BlockState state) {
        var block = state.getBlock();
        return (block instanceof FarmComputerBlock || block instanceof MiniObeliskBlock
                || block instanceof FridgeBlock || isInstrument(state))
                && state.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN;
    }

    private static boolean isInstrument(BlockState state) {
        return state.is(ModBlocks.ELECTRIC_PIANO.get()) || state.is(ModBlocks.GUITAR.get());
    }

    private static void repairInstrument(ServerLevel level, MapDecorStaticBlock instrument, BlockPos main, BlockState state) {
        var facing = state.getValue(MapDecorStaticBlock.FACING);
        var extension = state.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
        for (var pos : instrument.placementPositions(main, facing)) {
            if (pos.equals(main)) continue;
            var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null) return;
            var previous = chunk.getBlockState(pos);
            if (!previous.isAir() && previous != extension) return;
        }
        if (!instrument.placeExtensions(level, main, state) || !state.is(ModBlocks.GUITAR.get())) return;

        // The old guitar extended horizontally behind its main block.
        var oldExtension = main.relative(facing.getOpposite());
        var chunk = level.getChunkSource().getChunkNow(oldExtension.getX() >> 4, oldExtension.getZ() >> 4);
        if (chunk != null && chunk.getBlockState(oldExtension) == extension) {
            MapDecorStaticBlock.replaceStructureCell(level, oldExtension,
                    net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        }
    }
}
