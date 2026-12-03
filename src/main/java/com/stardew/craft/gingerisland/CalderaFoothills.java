package com.stardew.craft.gingerisland;

import com.stardew.craft.core.ModDimensions;
import java.util.HashSet;
import java.util.LinkedHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.ChunkEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Incremental update for already-generated chunks. Work stops when a chunk unloads. */
@EventBusSubscriber(modid = "stardewcraft")
public final class CalderaFoothills extends SavedData {
    private final HashSet<Long> prepared = new HashSet<>();
    private final LinkedHashMap<Long,Integer> pending = new LinkedHashMap<>();

    private static CalderaFoothills data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(CalderaFoothills::new, (tag, lookup) -> {
            var result = new CalderaFoothills();
            for (long key : tag.getLongArray("Prepared")) result.prepared.add(key);
            return result;
        })), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(CalderaFoothills::new, (tag, lookup) -> {
            var result = new CalderaFoothills();
            for (long key : tag.getLongArray("Prepared")) result.prepared.add(key);
            return result;
        })), "caldera_southern_flank");
    }

    @Override public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        tag.putLongArray("Prepared", prepared.stream().mapToLong(Long::longValue).toArray());
        return tag;
    }

    @SubscribeEvent public static void onLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(ModDimensions.LEGACY_CALDERA)
                || !(level.getChunkSource().getGenerator() instanceof CalderaTerrain)) return;
        var pos = event.getChunk().getPos();
        if (!CalderaTerrain.inFoothills(pos)) return;
        var migration = data(level);
        if (event.isNewChunk()) {
            if (migration.prepared.add(pos.toLong())) migration.setDirty();
        } else if (!migration.prepared.contains(pos.toLong())) {
            migration.pending.putIfAbsent(pos.toLong(), 0);
        }
    }

    @SubscribeEvent public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(ModDimensions.LEGACY_CALDERA)) return;
        var migration = data(level);
        if (migration.pending.isEmpty()) return;
        var it = migration.pending.entrySet().iterator();
        var entry = it.next();
        var cp = new ChunkPos(entry.getKey());
        var chunk = level.getChunkSource().getChunkNow(cp.x, cp.z);
        if (chunk == null) { it.remove(); return; }
        int i = entry.getValue();
        long deadline = System.nanoTime() + 2_000_000;
        do {
            CalderaTerrain.restoreFoothillColumn(level, chunk, cp.getMinBlockX() + (i & 15), cp.getMinBlockZ() + (i >> 4));
            i++;
        } while (i < 256 && System.nanoTime() < deadline);
        if (i == 256) {
            CalderaTerrain.restoreFoothillPlants(level, cp);
            migration.prepared.add(entry.getKey());
            migration.setDirty();
            it.remove();
        } else entry.setValue(i);
    }
}
