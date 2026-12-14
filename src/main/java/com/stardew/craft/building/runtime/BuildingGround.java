package com.stardew.craft.building.runtime;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmDebrisPlacementRules;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.mining.StructureLoader;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** The land under an embedded prefab floor stays at its world coordinates across transfers. */
final class BuildingGround {
    private BuildingGround() {}

    static Set<BlockPos> footprint(ServerLevel level, BuildingRecord record) {
        var cells = new HashSet<BlockPos>();
        for (var pos : BuildingTransfer.nativeCells(level, record, record.tier()).keySet())
            if (pos.getY() <= record.anchor().getY()) cells.add(pos);
        return cells;
    }

    static void remember(ServerLevel level, BuildingRecord record) {
        var data = BuildingWorldData.get(level.getServer());
        if (data.ground(record.id()) != null || data.find(record.id()) == null) return;
        var ground = new CompoundTag();
        for (var pos : footprint(level, record)) {
            if (level.getBlockEntity(pos) == null)
                ground.put(Long.toString(pos.asLong()), NbtUtils.writeBlockState(level.getBlockState(pos)));
        }
        data.rememberGround(record.id(), ground);
    }

    private static Map<BlockPos, BlockState> originalSoil(ServerLevel level, FarmInstance farm, Set<BlockPos> positions) {
        if (farm == null || !farm.isInitialized() || level.dimension() != ModDimensions.STARDEW_VALLEY) return Map.of();
        var states = StructureLoader.readSchematicCells(level, farm.getFarmLayout().schematic(), farm.getOrigin(), positions);
        return states.entrySet().stream()
                .filter(e -> FarmDebrisPlacementRules.groundKind(e.getValue()) != FarmDebrisPlacementRules.GroundKind.OTHER)
                .collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    // A building placed before ground snapshots can only recover authored soil, never a
    // player's old paving. Never conjure buildings, containers or ores from the layout.
    static CompoundTag uncovered(ServerLevel level, BuildingRecord record, Set<BlockPos> old) {
        var saved = BuildingWorldData.get(level.getServer()).ground(record.id());
        var ground = new CompoundTag();
        var missing = new HashSet<BlockPos>();
        for (var pos : old) {
            String key = Long.toString(pos.asLong());
            if (saved != null && saved.contains(key)) ground.put(key, saved.getCompound(key).copy());
            else missing.add(pos);
        }
        if (!missing.isEmpty()) {
            var farm = FarmInstanceRegistry.get(level.getServer()).getFarmByInstanceId(record.farmId());
            var soil = originalSoil(level, farm, missing);
            for (var pos : missing) ground.put(Long.toString(pos.asLong()),
                    NbtUtils.writeBlockState(soil.getOrDefault(pos, Blocks.DIRT.defaultBlockState())));
        }
        return ground;
    }

    static void plan(ServerLevel level, BuildingRecord before, BuildingRecord after, CompoundTag extras) {
        if (before.mode() != BuildingRecord.Mode.PREFAB) return;
        var old = footprint(level, before);
        var next = footprint(level, after);
        var restore = uncovered(level, before, old);
        var underneath = new CompoundTag();
        for (var pos : old) {
            if (!next.contains(pos)) continue;
            String key = Long.toString(pos.asLong());
            underneath.put(key, restore.getCompound(key));
            restore.remove(key);
        }
        for (var pos : next) {
            if (old.contains(pos) || level.getBlockEntity(pos) != null) continue;
            underneath.put(Long.toString(pos.asLong()), NbtUtils.writeBlockState(level.getBlockState(pos)));
        }
        extras.put("RestoreGround", restore);
        extras.put("NextGround", underneath);
    }

    static void restore(ServerLevel level, BuildingRecord before, CompoundTag ground) {
        for (String key : ground.getAllKeys()) {
            var pos = BlockPos.of(Long.parseLong(key));
            if (!before.claim().contains(pos) || !level.isEmptyBlock(pos)) continue;
            var state = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), ground.getCompound(key));
            level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        }
    }
}
