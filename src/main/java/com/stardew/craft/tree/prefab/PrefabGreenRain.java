package com.stardew.craft.tree.prefab;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.manager.WildTreeSeedManager;
import com.stardew.craft.tree.WildTrees;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.HashSet;
import java.util.Map;

/** Swap authored prefabs on their existing root, retaining the planted variant and harvested stump. */
final class PrefabGreenRain {
    private PrefabGreenRain() {}

    static void reconcile(ServerLevel level, PrefabTreeRegistry registry, PrefabTreeInstance tree, int rainDay) {
        boolean ordinary = tree.species().equals("oak") || tree.species().equals("maple");
        boolean today = tree.conversionDay == rainDay && rainDay != 0;
        if (!ordinary && today) return;
        if (ordinary && !today) {
            registry.finishConversion(tree);
            return;
        }

        var original = PrefabTrees.defById(tree.species());
        var target = ordinary ? (original == WildTrees.OAK ? WildTrees.GREEN_10 : WildTrees.GREEN_11)
                : original == WildTrees.GREEN_10 ? WildTrees.OAK : WildTrees.MAPLE;
        int targetVariant = today ? 1 : Math.max(1, tree.originalVariant);
        var root = tree.root();
        boolean remove = !today && tree.removeAfterRain;
        var before = tree.felled() ? Map.of(root, original.modernRoot().get().defaultBlockState())
                : PrefabTreeManager.layout(root, original, tree.variant());
        var after = remove ? Map.<BlockPos,BlockState>of() : tree.felled()
                ? Map.of(root, target.modernRoot().get().defaultBlockState()) : PrefabTreeManager.layout(root, target, targetVariant);
        if (before.isEmpty() || !remove && after.isEmpty()) return;
        if (!loaded(level, tree.members()) || !loaded(level, after.keySet())) return;

        var owned = new HashSet<BlockPos>();
        for (var pos : tree.members()) {
            var expected = before.get(pos);
            var state = level.getBlockState(pos);
            if (expected != null && state.is(expected.getBlock())
                    || tree.felled() && state.is(ModBlocks.GREEN_RAIN_TREE_12_STUMP_CROWN.get())) owned.add(pos);
        }
        if (ordinary) {
            // A blocked crown stays the ordinary tree, with all of its previous cells intact.
            if (!owned.contains(root) || after.keySet().stream().anyMatch(pos -> !owned.contains(pos) && !level.isEmptyBlock(pos))) {
                registry.finishConversion(tree);
                return;
            }
        }
        boolean restoreRoot = !remove && owned.contains(root);
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (var pos : owned) {
            if (!restoreRoot || !after.containsKey(pos)) level.removeBlock(pos, false);
        }
        WildTreeSeedManager.get(level).untrackTree(level, root);
        registry.unregister(tree);
        if (!restoreRoot) return;

        var placed = new HashSet<BlockPos>();
        for (var entry : after.entrySet()) {
            var pos = entry.getKey();
            if (!owned.contains(pos) && !level.isEmptyBlock(pos)) continue;
            var state = entry.getValue();
            if (state.hasProperty(BlockStateProperties.PERSISTENT)) state = state.setValue(BlockStateProperties.PERSISTENT, true);
            if (state.hasProperty(com.stardew.craft.block.tree.TreeMoss.MOSSY))
                state = state.setValue(com.stardew.craft.block.tree.TreeMoss.MOSSY, tree.mossy);
            level.setBlock(pos, state, flags);
            placed.add(pos);
        }
        registry.register(root, target.id(), targetVariant, placed);
        var changed = registry.getByRoot(root);
        if (tree.felled()) {
            registry.markFelled(changed, placed);
        } else {
            WildTreeSeedManager.get(level).trackTree(level, root, target);
            WildTrees.markGeneratedModernTree(level, root, target);
        }
        changed.mossy = tree.mossy;
        changed.growthStage = tree.growthStage;
        changed.setBombDamage(tree.bombDamage());
        if (today) registry.trackConversion(changed, rainDay, tree.variant(), false);
    }

    static boolean leaflessSeason(ServerLevel level, BlockPos root, int season) {
        return level.dimension() != com.stardew.craft.core.ModMiningDimensions.STARDEW_MINING
                && !com.stardew.craft.desert.DesertConstants.isInDesertRegion(level.dimension(), root)
                && com.stardew.craft.gingerisland.IslandClimate.seasonAt(level, root, season) >= 2
                && !com.stardew.craft.greenhouse.GreenhouseManager.isInGreenhouseInterior(level, root);
    }

    static void changeOakSeason(ServerLevel level, PrefabTreeRegistry registry, PrefabTreeInstance tree, boolean bare) {
        var root = tree.root();
        var def = WildTrees.GREEN_10;
        if (!loaded(level, tree.members()) || !level.getBlockState(root).is(def.modernRoot().get())) return;
        var rootSkin = com.stardew.craft.weather.ecology.GreenRainTreeBlocks.DeciduousRoot.BARE;
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        if (tree.felled()) {
            level.setBlock(root, level.getBlockState(root).setValue(rootSkin, bare), flags);
            tree.leafless = bare;
            registry.setDirty();
            return;
        }
        var summer = PrefabTreeManager.layout(root, def, tree.variant());
        var winter = PrefabTreeManager.layout(root, def, PrefabTreeManager.LEAFLESS_OAK);
        var before = bare ? summer : winter;
        var after = bare ? winter : summer;
        if (before.isEmpty() || after.isEmpty() || !loaded(level, after.keySet())) return;

        var owned = new HashSet<BlockPos>();
        var moss = com.stardew.craft.block.tree.TreeMoss.MOSSY;
        for (var pos : tree.members()) {
            var expected = before.get(pos);
            var actual = level.getBlockState(pos);
            if (expected == null || !actual.is(expected.getBlock())) continue;
            if (expected.hasProperty(moss)) expected = expected.setValue(moss, actual.getValue(moss));
            if (expected.hasProperty(BlockStateProperties.DISTANCE))
                expected = expected.setValue(BlockStateProperties.DISTANCE, actual.getValue(BlockStateProperties.DISTANCE));
            if (expected == actual) owned.add(pos);
        }
        if (!owned.contains(root)) return;
        for (var pos : owned) if (!after.containsKey(pos))
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), flags);
        var members = new HashSet<BlockPos>();
        for (var entry : after.entrySet()) {
            var pos = entry.getKey();
            if (!owned.contains(pos) && (!level.isEmptyBlock(pos) || registry.isMember(pos))) continue;
            var state = entry.getValue();
            if (state.hasProperty(moss)) state = state.setValue(moss, tree.mossy);
            level.setBlock(pos, state, flags);
            members.add(pos);
        }
        registry.replaceSeasonalMembers(tree, members, bare);
    }

    static void changeFernSeason(ServerLevel level, PrefabTreeRegistry registry, PrefabTreeInstance tree, boolean winter) {
        var root = tree.root();
        var def = WildTrees.GREEN_12;
        var adult = PrefabTreeManager.layout(root, def, tree.variant());
        if (adult.isEmpty() || !loaded(level, adult.keySet()) || !loaded(level, tree.members())
                || !level.getBlockState(root).is(def.modernRoot().get())) return;
        if (winter) {
            for (var pos : tree.members()) {
                var expected = adult.get(pos);
                if (!pos.equals(root) && expected != null && level.getBlockState(pos).equals(expected))
                    level.removeBlock(pos, false);
            }
            registry.markFelled(tree, PrefabTreeManager.placeFernStump(level, root));
            tree.winterDormant = true;
            WildTreeSeedManager.get(level).untrackTree(level, root);
        } else {
            for (var pos : tree.members())
                if (!pos.equals(root) && level.getBlockState(pos).is(ModBlocks.GREEN_RAIN_TREE_12_STUMP_CROWN.get()))
                    level.removeBlock(pos, false);
            var restored = new HashSet<BlockPos>();
            for (var part : adult.entrySet()) {
                if (!part.getKey().equals(root) && !level.isEmptyBlock(part.getKey())) continue;
                level.setBlock(part.getKey(), part.getValue(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                restored.add(part.getKey());
            }
            registry.register(root, def.id(), tree.variant(), restored);
            WildTreeSeedManager.get(level).trackTree(level, root, def);
            WildTrees.markGeneratedModernTree(level, root, def);
        }
        registry.setDirty();
    }

    private static boolean loaded(ServerLevel level, Iterable<BlockPos> cells) {
        for (var pos : cells)
            if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null) return false;
        return true;
    }
}
