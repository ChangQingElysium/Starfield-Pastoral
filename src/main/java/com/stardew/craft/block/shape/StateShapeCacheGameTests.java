package com.stardew.craft.block.shape;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.concurrent.atomic.AtomicInteger;

/** Refactor guard (docs/refactor-roadmap-2026-12.md, step 1d): shared block shape caches follow model-cache clears. */
@GameTestHolder("stardewcraft_npc_runtime")
@PrefixGameTestTemplate(false)
public final class StateShapeCacheGameTests {
    private StateShapeCacheGameTests() {
    }

    @GameTest(templateNamespace = "stardewcraft_npc_runtime", template = "ring_utilities")
    public static void sharedShapeCacheKeepsInstancesUntilModelCacheClears(GameTestHelper helper) {
        var cache = new StateShapeCache<String, VoxelShape>();
        var computed = new AtomicInteger();
        java.util.function.Function<String, VoxelShape> build = key -> {
            computed.incrementAndGet();
            return Shapes.box(0, 0, 0, 1, key.length() / 16.0, 1);
        };
        VoxelShape first = cache.get("abcd", build);
        helper.assertTrue(first == cache.get("abcd", build) && computed.get() == 1, "Same key rebuilt within one generation");
        helper.assertTrue(cache.getIfPresent("other") == null && cache.size() == 1, "Lookup without compute added an entry");

        ModelVoxelShapeCache.clearAll();
        helper.assertTrue(cache.getIfPresent("abcd") == null, "Model-cache clear kept the old entry");
        VoxelShape rebuilt = cache.get("abcd", build);
        helper.assertTrue(rebuilt != first && computed.get() == 2, "Model-cache clear did not rebuild the shape");
        helper.assertTrue(!Shapes.joinIsNotEmpty(first, rebuilt, BooleanOp.NOT_SAME), "Rebuild changed geometry");
        helper.assertTrue(rebuilt == cache.get("abcd", build) && computed.get() == 2, "Rebuilt shape was not cached");
        helper.succeed();
    }
}
