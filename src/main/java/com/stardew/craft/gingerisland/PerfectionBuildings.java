package com.stardew.craft.gingerisland;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.utility.WizardBuildingBlock;
import com.stardew.craft.block.utility.WizardBuildingKind;
import com.stardew.craft.farm.FarmInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;

/** Counts actual placed buildings, including unloaded chunks of an existing farm. */
final class PerfectionBuildings {
    private static final int BATCH_SIZE = 24;
    private static final Map<ServerLevel, Map<UUID, CompletableFuture<EnumSet<WizardBuildingKind>>>> RUNNING =
            new WeakHashMap<>();
    private static final String BUILDING_ENTITY = "stardewcraft:wizard_building";

    private PerfectionBuildings() {}

    static CompletableFuture<EnumSet<WizardBuildingKind>> survey(ServerLevel level, FarmInstance farm) {
        var active = RUNNING.computeIfAbsent(level, ignored -> new HashMap<>());
        var existing = active.get(farm.getInstanceId());
        if (existing != null) return existing;

        BlockPos min = farm.getFarmBoundsMin();
        BlockPos max = farm.getFarmBoundsMax();
        var chunks = new ArrayList<ChunkPos>();
        for (int x = SectionPos.blockToSectionCoord(min.getX()); x <= SectionPos.blockToSectionCoord(max.getX()); x++) {
            for (int z = SectionPos.blockToSectionCoord(min.getZ()); z <= SectionPos.blockToSectionCoord(max.getZ()); z++) {
                chunks.add(new ChunkPos(x, z));
            }
        }
        var result = new CompletableFuture<EnumSet<WizardBuildingKind>>();
        active.put(farm.getInstanceId(), result);
        result.whenComplete((kinds, error) -> active.remove(farm.getInstanceId(), result));
        scanBatch(level, farm, chunks, 0, EnumSet.noneOf(WizardBuildingKind.class), result);
        return result;
    }

    private static void scanBatch(ServerLevel level, FarmInstance farm, List<ChunkPos> chunks, int start,
                                  EnumSet<WizardBuildingKind> found,
                                  CompletableFuture<EnumSet<WizardBuildingKind>> result) {
        if (start >= chunks.size()) {
            result.complete(found);
            return;
        }
        int end = Math.min(start + BATCH_SIZE, chunks.size());
        var unloaded = new HashMap<ChunkPos, CompletableFuture<Optional<CompoundTag>>>();
        for (var pos : chunks.subList(start, end)) {
            var live = level.getChunkSource().getChunkNow(pos.x, pos.z);
            if (live != null) countLive(live, farm, found);
            else unloaded.put(pos, level.getChunkSource().chunkMap.read(pos));
        }
        var pending = unloaded.values().toArray(CompletableFuture[]::new);
        CompletableFuture.allOf(pending).whenCompleteAsync((ignored, failure) -> {
            if (failure != null) {
                result.completeExceptionally(failure);
                return;
            }
            try {
                unloaded.forEach((pos, future) -> {
                    var live = level.getChunkSource().getChunkNow(pos.x, pos.z);
                    if (live != null) countLive(live, farm, found);
                    else future.join().ifPresent(tag -> countStored(tag, farm, found));
                });
                scanBatch(level, farm, chunks, end, found, result);
            } catch (RuntimeException error) {
                result.completeExceptionally(error);
            }
        }, level.getServer());
    }

    private static void countLive(LevelChunk chunk, FarmInstance farm, EnumSet<WizardBuildingKind> found) {
        for (var pos : chunk.getBlockEntitiesPos()) {
            if (!farm.contains(pos)) continue;
            var state = chunk.getBlockState(pos);
            if (state.getBlock() instanceof WizardBuildingBlock block
                    && state.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN) {
                found.add(block.kind());
            }
        }
    }

    private static void countStored(CompoundTag tag, FarmInstance farm, EnumSet<WizardBuildingKind> found) {
        for (Tag element : tag.getList("block_entities", Tag.TAG_COMPOUND)) {
            CompoundTag entity = (CompoundTag) element;
            if (!BUILDING_ENTITY.equals(entity.getString("id"))) continue;
            var pos = new BlockPos(entity.getInt("x"), entity.getInt("y"), entity.getInt("z"));
            if (!farm.contains(pos)) continue;
            var name = storedBlock(tag, pos);
            for (var kind : WizardBuildingKind.values()) {
                if (name.equals("stardewcraft:" + kind.id())) found.add(kind);
            }
        }
    }

    static String storedBlock(CompoundTag chunk, BlockPos pos) {
        for (Tag entry : chunk.getList("sections", Tag.TAG_COMPOUND)) {
            CompoundTag section = (CompoundTag) entry;
            if (section.getByte("Y") != SectionPos.blockToSectionCoord(pos.getY())) continue;
            var states = section.getCompound("block_states");
            var palette = states.getList("palette", Tag.TAG_COMPOUND);
            int index = 0;
            if (palette.size() > 1) {
                long[] packed = states.getLongArray("data");
                int bits = Math.max(4, Integer.SIZE - Integer.numberOfLeadingZeros(palette.size() - 1));
                int perLong = Long.SIZE / bits;
                int coordinate = (pos.getY() & 15) * 256 + (pos.getZ() & 15) * 16 + (pos.getX() & 15);
                int word = coordinate / perLong;
                if (word >= packed.length) return "";
                index = (int) ((packed[word] >>> ((coordinate % perLong) * bits)) & ((1L << bits) - 1));
            }
            if (index >= palette.size()) return "";
            var state = palette.getCompound(index);
            return "extension".equals(state.getCompound("Properties").getString("part")) ? "" : state.getString("Name");
        }
        return "";
    }
}
