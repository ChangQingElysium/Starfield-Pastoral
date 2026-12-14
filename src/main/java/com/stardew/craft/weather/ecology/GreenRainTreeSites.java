package com.stardew.craft.weather.ecology;

import com.google.gson.JsonParser;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.terrain.TerrainSoils;
import com.stardew.craft.building.runtime.BuildingProtection;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.tree.WildTrees;
import com.stardew.craft.tree.prefab.PrefabTreeManager;
import com.stardew.craft.tree.prefab.PrefabTreeRegistry;
import com.stardew.craft.util.StardewDeterministicRandom;
import com.stardew.craft.weather.WeatherManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Fixed Paths.GreenRain trees in the latest packaged valley, separate from random weed growth. */
public final class GreenRainTreeSites {
    private record Site(String region, BlockPos root) {}
    private static final List<Site> SITES = load();

    private GreenRainTreeSites() {}

    private static List<Site> load() {
        var records = new ArrayList<Site>();
        var input = GreenRainTreeSites.class.getResourceAsStream("/data/stardewcraft/weather/green_rain_tree_sites.json");
        try (var reader = new InputStreamReader(Objects.requireNonNull(input), StandardCharsets.UTF_8)) {
            for (var entry : JsonParser.parseReader(reader).getAsJsonArray()) {
                var obj = entry.getAsJsonObject();
                var xyz = obj.getAsJsonArray("root");
                records.add(new Site(obj.get("region").getAsString(),
                        new BlockPos(xyz.get(0).getAsInt(), xyz.get(1).getAsInt(), xyz.get(2).getAsInt())));
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Cannot load green rain tree positions", e);
        }
        return List.copyOf(records);
    }

    public static boolean isPublicFern(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.is(ModBlocks.GREEN_RAIN_TREE_12_ROOT.get()) && !state.is(ModBlocks.GREEN_RAIN_TREE_12_CROWN.get())
                && !state.is(ModBlocks.GREEN_RAIN_TREE_12_STUMP_CROWN.get())) return false;
        var tree = PrefabTreeRegistry.get(level).getByMember(pos);
        return tree != null && tree.isTemporaryGreenRainTree() && WildTrees.GREEN_12.id().equals(tree.species())
                && SITES.stream().anyMatch(site -> site.root().equals(tree.root()));
    }

    public static void bloom(ServerLevel level, ChunkPos arriving) {
        int day = StardewTimeManager.get().getAbsoluteDay();
        var registry = PrefabTreeRegistry.get(level);
        for (var site : SITES) {
            var pos = site.root();
            if (arriving != null && (Math.abs(arriving.x - (pos.getX() >> 4)) > 1 || Math.abs(arriving.z - (pos.getZ() >> 4)) > 1)) continue;
            if (registry.hasTriedSite(day, pos) || !WeatherManager.isGreenRainAt(level, pos)) continue;
            var random = StardewDeterministicRandom.createFromDoubles(level.getSeed(), day, pos.getX(), pos.getZ(), 0);
            var tree = site.region().equals("forest") || random.nextDouble() < .1 ? WildTrees.GREEN_12
                    : random.nextInt(2) == 0 ? WildTrees.GREEN_10 : WildTrees.GREEN_11;
            var layout = PrefabTreeManager.layout(pos, tree, 1);
            if (layout.isEmpty() || layout.keySet().stream().anyMatch(cell ->
                    level.getChunkSource().getChunkNow(cell.getX() >> 4, cell.getZ() >> 4) == null)) continue;
            registry.recordSite(day, pos);
            if (!TerrainSoils.treeGround(level.getBlockState(pos.below())) && !level.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)
                    && !level.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.DIRT)) continue;
            if (layout.keySet().stream().anyMatch(cell -> !level.isEmptyBlock(cell) || BuildingProtection.protects(level, cell))) continue;
            if (PrefabTreeManager.place(level, pos, tree, 1, true))
                registry.trackConversion(registry.getByRoot(pos), day, 1, site.region().equals("town"));
        }
    }
}
