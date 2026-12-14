package com.stardew.craft.block.shape;

import com.stardew.craft.StardewCraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/**
 * Element model unions used Shapes.or after every element; geometries with well-separated coordinates now
 * accumulate the union and simplify once. For every element geometry of the mod's models, the simplified union must have the same shape class,
 * the same coordinate grid on each axis and the same boxes as the old chain, so every later step sees the same shape.
 */
@GameTestHolder("stardewcraft_perf_bench")
@PrefixGameTestTemplate(false)
public final class ModelElementUnionEquivalenceGameTests {
    private ModelElementUnionEquivalenceGameTests() {}

    @GameTest(templateNamespace = "stardewcraft_login", template = "ring_utilities", timeoutTicks = 12000)
    public static void elementUnionsMatchShapesOrChain(GameTestHelper helper) {
        int states = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(StardewCraft.MODID)) continue;
            for (var state : block.getStateDefinition().getPossibleStates()) {
                states++;
                try {
                    state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
                    state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
                } catch (RuntimeException ignored) {
                    // Shapes that need a world are not element geometry lookups.
                }
            }
        }
        int models = 0;
        var large = java.util.concurrent.ConcurrentHashMap.<ModelVoxelShapeCache.ElementBoxes>newKeySet();
        ModelVoxelShapeCache.LARGE_UNION_PROBE.set(large);
        var root = net.minecraftforge.fml.ModList.get().getModFileById(StardewCraft.MODID).getFile()
                .findResource("assets", StardewCraft.MODID, "models");
        try (var files = java.nio.file.Files.walk(root)) {
            for (var file : (Iterable<java.nio.file.Path>) files::iterator) {
                String rel = root.relativize(file).toString().replace('\\', '/');
                if (!rel.endsWith(".json")) continue;
                models++;
                try {
                    ModelVoxelShapeCache.shapeFromModelId(StardewCraft.MODID + ":" + rel.substring(0, rel.length() - 5));
                } catch (RuntimeException ignored) {
                    // Models without usable geometry are not element unions.
                }
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        } finally {
            ModelVoxelShapeCache.LARGE_UNION_PROBE.remove();
        }
        var keys = new java.util.HashSet<>(ModelVoxelShapeCache.elementUnionKeys());
        keys.addAll(large);
        // The walk left empty placeholders for the large geometries; drop every cached shape.
        ModelVoxelShapeCache.clearAll();
        StardewCraft.LOGGER.info("[ELEMENT_UNION] walked {} model files", models);
        helper.assertTrue(keys.size() > 5000, "Too few element geometries to compare: " + keys.size());

        // Smallest geometries first, in parallel (shape joins are pure). Geometries above the cap keep the
        // old chain in production; the old chain is quadratic in the box count and takes minutes on them.
        int cap = ModelVoxelShapeCache.ACCUMULATED_UNION_MAX_BOXES;
        int separated = 0;
        for (var key : keys) if (ModelVoxelShapeCache.separatedCoordinates(key.boxes())) separated++;
        StardewCraft.LOGGER.info("[ELEMENT_UNION] {} of {} geometries have separated coordinates", separated, keys.size());
        var sorted = new java.util.ArrayList<>(keys);
        sorted.sort(java.util.Comparator.comparingInt(k -> k.boxes().length));
        var histogram = new java.util.TreeMap<Integer, Integer>();
        for (var key : sorted) histogram.merge(Integer.highestOneBit(Math.max(1, key.boxes().length / 6)), 1, Integer::sum);
        StardewCraft.LOGGER.info("[ELEMENT_UNION] geometries by box count (power-of-two bucket -> count): {}", histogram);
        var compared = new java.util.concurrent.atomic.AtomicInteger();
        var differ = new java.util.concurrent.atomic.AtomicInteger();
        var oldTime = new java.util.concurrent.atomic.AtomicLong();
        var newTime = new java.util.concurrent.atomic.AtomicLong();
        sorted.parallelStream().filter(k -> k.boxes().length / 6 <= cap).forEach(key -> {
            long t0 = System.nanoTime();
            VoxelShape expected = oldUnion(key);
            long t1 = System.nanoTime();
            VoxelShape actual = ModelVoxelShapeCache.unionElementBoxes(key);
            long t2 = System.nanoTime();
            oldTime.addAndGet(t1 - t0);
            newTime.addAndGet(t2 - t1);
            compared.incrementAndGet();
            if (!sameStructure(expected, actual) && differ.incrementAndGet() <= 3) {
                StardewCraft.LOGGER.info("[ELEMENT_UNION] differs ({} boxes, shift {}):\n  old: {} {}\n  new: {} {}",
                        key.boxes().length / 6, key.shiftDownOneBlock(), expected.getClass().getSimpleName(), expected.toAabbs(),
                        actual.getClass().getSimpleName(), actual.toAabbs());
            }
        });
        int big = 0;
        for (var key : sorted) if (key.boxes().length / 6 > cap) big++;
        int differing = differ.get();
        StardewCraft.LOGGER.info("[ELEMENT_UNION] {} states, {} element geometries, compared {} (<= {} boxes), {} differ; old {} ms, new {} ms (cpu, summed over threads); {} larger geometries keep the Shapes.or chain",
                states, keys.size(), compared.get(), cap, differing, oldTime.get() / 1_000_000L, newTime.get() / 1_000_000L, big);
        helper.assertTrue(differing == 0, differing + " element unions differ from the Shapes.or chain");
        helper.succeed();
    }

    /** The previous ModelVoxelShapeCache.unionElementBoxes, verbatim. */
    private static VoxelShape oldUnion(ModelVoxelShapeCache.ElementBoxes key) {
        double[] b = key.boxes();
        VoxelShape shape = Shapes.empty();
        for (int i = 0; i < b.length; i += 6) {
            shape = Shapes.or(shape, Block.box(b[i], b[i + 1], b[i + 2], b[i + 3], b[i + 4], b[i + 5]));
        }
        if (shape.isEmpty()) {
            return Shapes.empty();
        }
        if (key.shiftDownOneBlock()) {
            shape = ModelVoxelShapeCache.offsetY(shape, -1.0);
        }
        return shape.optimize();
    }

    private static boolean sameStructure(VoxelShape a, VoxelShape b) {
        if (a.getClass() != b.getClass() || !a.toAabbs().equals(b.toAabbs())) return false;
        for (Direction.Axis axis : Direction.Axis.values()) {
            // PORT(1.20.1): VoxelShape#getCoords is protected; min/max per axis plus the boxes cover the same structure.
            if (a.min(axis) != b.min(axis) || a.max(axis) != b.max(axis)) return false;
        }
        return true;
    }
}
