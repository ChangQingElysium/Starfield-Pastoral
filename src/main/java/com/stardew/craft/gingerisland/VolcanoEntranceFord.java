package com.stardew.craft.gingerisland;

import com.stardew.craft.time.StardewTimeManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;

/** Floor zero keeps its construction across days. Only its watered river tiles expire overnight. */
final class VolcanoEntranceFord {
    private final BlockPos origin;
    private final BlockPos drip;

    VolcanoEntranceFord(BlockPos origin) {
        this.origin = origin;
        this.drip = origin.offset(34, 5, 34);
    }
    private final Map<BlockPos, Integer> cooledOn = new HashMap<>();
    private int settledDay = Integer.MIN_VALUE;
    private int legacyChunks;
    private int legacyDay;
    private Map<Integer, List<BlockPos>> river;

    void load(CompoundTag rooms) {
        if (!rooms.contains("EntranceFord")) {
            if (rooms.getBoolean("Zero")) legacyChunks = 0xffff;
            return;
        }
        var tag = rooms.getCompound("EntranceFord");
        legacyChunks = tag.getInt("LegacyChunks");
        legacyDay = tag.getInt("LegacyDay");
        for (var raw : tag.getList("Tiles", Tag.TAG_COMPOUND)) {
            var tile = (CompoundTag) raw;
            var pos = BlockPos.of(tile.getLong("Pos"));
            if (VolcanoPassages.inside(pos, origin) && !pos.equals(drip)) cooledOn.put(pos, tile.getInt("Day"));
        }
    }

    void save(CompoundTag rooms) {
        var tag = new CompoundTag();
        var tiles = new ListTag();
        cooledOn.forEach((pos, day) -> {
            var entry = new CompoundTag();
            entry.putLong("Pos", pos.asLong());
            entry.putInt("Day", day);
            tiles.add(entry);
        });
        tag.put("Tiles", tiles);
        tag.putInt("LegacyChunks", legacyChunks);
        tag.putInt("LegacyDay", legacyDay);
        rooms.put("EntranceFord", tag);
    }

    void record(BlockPos surface) {
        if (surface.equals(drip)) return;
        cooledOn.put(surface.immutable(), StardewTimeManager.get().getAbsoluteDay());
        settledDay = Integer.MIN_VALUE;
    }

    boolean refresh(ServerLevel level) {
        if (legacyChunks == 0 && cooledOn.isEmpty()) return false;
        int today = StardewTimeManager.get().getAbsoluteDay();
        if (settledDay == today && legacyChunks == 0) return false;
        boolean pending = false;
        boolean changed = legacyChunks != 0 && adoptOldStones(level, today);
        // Keep a way back to shore when another player advances the day mid-crossing.
        // Preserving only the block underfoot would leave the player on an isolated stone.
        for (var player : level.players()) {
            if (!VolcanoPassages.inside(player.blockPosition(), origin)) continue;
            var feet = player.getBoundingBox();
            var min = BlockPos.containing(feet.minX - .05, feet.minY - 2.5, feet.minZ - .05);
            var max = BlockPos.containing(feet.maxX + .05, feet.minY + .1, feet.maxZ + .05);
            for (var underfoot : BlockPos.betweenClosed(min, max)) {
                if (cooledOn.containsKey(underfoot)) return changed;
            }
        }
        var it = cooledOn.entrySet().iterator();
        while (it.hasNext()) {
            var tile = it.next();
            var pos = tile.getKey();
            if (tile.getValue() == today) continue;
            if (!level.hasChunkAt(pos)) {
                pending = true;
                continue;
            }
            var state = level.getBlockState(pos);
            if (state.getBlock() instanceof CooledLavaBlock) {
                if (state.getValue(CooledLavaBlock.SURFACE)) level.removeBlock(pos, false);
                else if (pos.getY() == origin.getY() + 4) level.setBlockAndUpdate(pos, Blocks.LAVA.defaultBlockState());
            }
            it.remove();
            changed = true;
        }
        if (!pending && legacyChunks == 0) settledDay = today;
        return changed;
    }

    private boolean adoptOldStones(ServerLevel level, int today) {
        int before = legacyChunks;
        boolean first = legacyDay == 0;
        if (first) legacyDay = today;
        if (river == null) {
            var template = level.getStructureManager().get(ResourceLocation.parse("stardewcraft:ginger_island/volcano_zero"));
            if (template.isEmpty()) return first;
            river = new HashMap<>();
            for (var cell : template.get().filterBlocks(origin, new StructurePlaceSettings(), Blocks.LAVA)) {
                var pos = cell.pos();
                if (pos.getY() != origin.getY() + 4 || pos.above().equals(drip)) continue;
                int index = ((pos.getZ() - origin.getZ()) / 16) * 4 + (pos.getX() - origin.getX()) / 16;
                river.computeIfAbsent(index, unused -> new ArrayList<>()).add(pos);
            }
        }
        for (int i = 0; i < 16; i++) {
            int bit = 1 << i;
            if ((legacyChunks & bit) == 0) continue;
            var pool = river.get(i);
            if (pool != null) {
                if (!level.hasChunkAt(pool.get(0))) continue;
                for (var pos : pool) {
                    var water = level.getBlockState(pos);
                    var surface = level.getBlockState(pos.above());
                    if (water.is(Blocks.LAVA) && water.getFluidState().isSource()
                            && surface.getBlock() instanceof CooledLavaBlock && surface.getValue(CooledLavaBlock.SURFACE)) {
                        cooledOn.putIfAbsent(pos.above(), legacyDay);
                    } else if (water.getBlock() instanceof CooledLavaBlock && !water.getValue(CooledLavaBlock.SURFACE)) {
                        cooledOn.putIfAbsent(pos, legacyDay);
                    }
                }
            }
            legacyChunks &= ~bit;
        }
        if (legacyChunks == 0) river = null;
        return first || before != legacyChunks;
    }
}
