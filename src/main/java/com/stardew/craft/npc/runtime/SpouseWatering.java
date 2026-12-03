package com.stardew.craft.npc.runtime;

import com.stardew.craft.api.v1.agriculture.StardewCropRuntime;
import com.stardew.craft.api.v1.agriculture.StardewCropTypes;
import com.stardew.craft.block.crop.FiberCropBlock;
import com.stardew.craft.block.crop.StardewCropBlock;
import com.stardew.craft.block.utility.GardenPotBlock;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmChoreTiles;
import com.stardew.craft.floor.SurfaceFloorData;
import com.stardew.craft.manager.CropGrowthManager;
import com.stardew.craft.tree.prefab.PrefabTreeRegistry;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;

final class SpouseWatering {
    private SpouseWatering() {}

    static SpouseChores.Result water(ServerLevel level, FarmInstance farm) {
        Predicate<BlockPos> outdoors = pos -> FarmChoreTiles.outdoors(level,farm,pos);
        var soilSet = new LinkedHashSet<BlockPos>();
        for (var tracked : CropGrowthManager.get(level).getAllCropPositions()) {
            var root = tracked.pos();
            if (!tracked.dimension().equals(level.dimension()) || !outdoors.test(root)) continue;
            // A late-arriving household can have a distant field outside the current player's view.
            if (!level.hasChunkAt(root)) level.getChunkAt(root);
            var crop = StardewCropRuntime.inspect(level, root);
            if (crop == null) continue;
            var block = level.getBlockState(root).getBlock();
            if (block instanceof FiberCropBlock) continue;
            if (crop.mature()) {
                var type = StardewCropTypes.definition(crop.typeId());
                boolean regrows = block instanceof StardewCropBlock core ? core.canRegrowForDisplay()
                        : type != null && type.data() != null && type.data().regrowDays() > 0;
                if (!regrows) continue;
            }
            for (var soil : crop.soilPositions()) {
                if (outdoors.test(soil) && farmland(level.getBlockState(soil))) soilSet.add(soil);
            }
        }
        if (soilSet.isEmpty()) return SpouseChores.Result.NONE;
        var soils = new ArrayList<>(soilSet);
        int features = Math.max(soils.size(), terrainCount(level, farm, outdoors));
        boolean foundWet = false;
        for (int attempt = 0; attempt < Math.min(50, features); attempt++) {
            int selected = level.random.nextInt(features);
            if (selected >= soils.size()) continue;
            var anchor = soils.get(selected);
            if (level.getBlockState(anchor).getValue(FarmBlock.MOISTURE) == 0) {
                waterAround(level, soils, anchor);
                return SpouseChores.Result.WATERED;
            }
            foundWet = true;
        }
        return foundWet ? SpouseChores.Result.ALREADY_WET : SpouseChores.Result.NONE;
    }

    static void waterAround(ServerLevel level, List<BlockPos> soils, BlockPos anchor) {
        for (var soil : soils) {
            int x = soil.getX() - anchor.getX(), z = soil.getZ() - anchor.getZ();
            if (x < -30 || x >= 30 || z < -30 || z >= 30) continue;
            var state = level.getBlockState(soil);
            if (farmland(state) && state.getValue(FarmBlock.MOISTURE) < FarmBlock.MAX_MOISTURE)
                level.setBlockAndUpdate(soil, state.setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE));
        }
    }

    private static boolean farmland(BlockState state) {
        return state.getBlock() instanceof FarmBlock && !(state.getBlock() instanceof GardenPotBlock);
    }

    private static int terrainCount(ServerLevel level, FarmInstance farm, Predicate<BlockPos> outdoors) {
        var min = farm.getFarmBoundsMin();
        var max = farm.getFarmBoundsMax();
        int count = FarmChoreTiles.countTerrain(level, farm) + Math.toIntExact(PrefabTreeRegistry.get(level).countRoots(outdoors));
        var floor = SurfaceFloorData.get(level);
        for (int cx = min.getX() >> 4; cx <= max.getX() >> 4; cx++)
            for (int cz = min.getZ() >> 4; cz <= max.getZ() >> 4; cz++)
                count += floor.countPaths(new ChunkPos(cx, cz), outdoors);
        return count;
    }
}
