package com.stardew.craft.festival;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;

/** Only ordinary air is borrowed. A changed light level or a player's replacement block is left in place. */
final class MoonlightJellyLights {
    private final Map<BlockPos, Integer> placed = new HashMap<>();

    boolean isEmpty() { return placed.isEmpty(); }

    void refresh(ServerLevel level, Map<BlockPos, Integer> wanted) {
        boolean changed = false;
        var previous = placed.entrySet().iterator();
        while (previous.hasNext()) {
            var entry = previous.next();
            var pos = entry.getKey();
            if (!level.isLoaded(pos)) {
                if (!wanted.isEmpty()) continue;
                level.getChunkAt(pos);
            }
            var state = level.getBlockState(pos);
            boolean intact = state.equals(light(entry.getValue()));
            if (!intact || !wanted.containsKey(pos)) {
                if (intact) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                previous.remove();
                changed = true;
            }
        }
        for (var entry : wanted.entrySet()) {
            var pos = entry.getKey();
            if (!level.isLoaded(pos) || entry.getValue().equals(placed.get(pos))) continue;
            if (!placed.containsKey(pos) && !level.getBlockState(pos).is(Blocks.AIR)) continue;
            if (level.setBlock(pos, light(entry.getValue()), 3)) {
                placed.put(pos, entry.getValue());
                changed = true;
            }
        }
        if (changed) FestivalWorldData.get(level).setDirty();
    }

    private static BlockState light(int value) {
        return Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, value);
    }

    ListTag save() {
        var rows = new ListTag();
        placed.forEach((pos, value) -> {
            var row = new CompoundTag();
            row.putLong("Pos", pos.asLong());
            row.putInt("Light", value);
            rows.add(row);
        });
        return rows;
    }

    void load(ListTag rows) {
        for (var raw : rows) {
            var row = (CompoundTag) raw;
            int value = row.getInt("Light");
            if (row.contains("Pos", net.minecraft.nbt.Tag.TAG_LONG) && value > 0 && value <= 15) {
                placed.put(BlockPos.of(row.getLong("Pos")), value);
            }
        }
    }
}
