package com.stardew.craft.block.decor;

import com.stardew.craft.StardewCraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Decor rotation used to union its boxes with Shapes.or (simplifying after every box) and now
 * accumulates them and simplifies once. For every decor model and facing, the rotated shape must
 * be box-for-box identical to the old construction, not just the same geometry.
 */
@GameTestHolder("stardewcraft_perf_bench")
@PrefixGameTestTemplate(false)
public final class DecorShapeUnionEquivalenceGameTests {
    private DecorShapeUnionEquivalenceGameTests() {}

    @GameTest(templateNamespace = "stardewcraft_login", template = "ring_utilities", timeoutTicks = 2400)
    public static void decorRotationMatchesShapesOrForEveryModel(GameTestHelper helper) {
        List<VoxelShape> sources = new ArrayList<>();
        for (var block : BuiltInRegistries.BLOCK) {
            if (!(block instanceof MapDecorStaticBlock)) continue;
            var state = block.defaultBlockState();
            if (state.hasProperty(MapDecorStaticBlock.PART)) state = state.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.MAIN);
            if (state.hasProperty(MapDecorStaticBlock.FACING)) state = state.setValue(MapDecorStaticBlock.FACING, Direction.NORTH);
            try {
                var shape = state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
                if (!shape.isEmpty()) sources.add(shape);
            } catch (RuntimeException ignored) {
                // Blocks whose shape needs a world are covered by the in-world tests.
            }
        }
        helper.assertTrue(sources.size() > 100, "Too few decor shapes to compare: " + sources.size());

        long oldNanos = 0, newNanos = 0;
        int compared = 0, differing = 0;
        for (VoxelShape source : sources) {
            for (Direction facing : new Direction[]{Direction.EAST, Direction.SOUTH, Direction.WEST}) {
                long t0 = System.nanoTime();
                VoxelShape expected = oldRotate(source, facing);
                long t1 = System.nanoTime();
                VoxelShape actual = MapDecorStaticBlock.rotateUncached(source, facing);
                long t2 = System.nanoTime();
                oldNanos += t1 - t0;
                newNanos += t2 - t1;
                compared++;
                if (!expected.toAabbs().equals(actual.toAabbs())) {
                    differing++;
                    if (differing <= 3) StardewCraft.LOGGER.info("[SHAPE_UNION] {} differs:\n  old: {}\n  new: {}",
                            facing, expected.toAabbs(), actual.toAabbs());
                }
            }
        }
        StardewCraft.LOGGER.info("[SHAPE_UNION] {} decor rotations over {} models, {} differ; old {} ms, new {} ms",
                compared, sources.size(), differing, oldNanos / 1_000_000L, newNanos / 1_000_000L);
        helper.assertTrue(differing == 0, differing + " decor rotations differ from the old construction");
        helper.succeed();
    }

    /** The previous MapDecorStaticBlock.rotateUncached, verbatim apart from the AABB type. */
    private static VoxelShape oldRotate(VoxelShape shape, Direction facing) {
        final VoxelShape[] out = new VoxelShape[] { Shapes.empty() };
        shape.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) -> {
            AABB r = rotateY(new AABB(minX, minY, minZ, maxX, maxY, maxZ), facing);
            out[0] = Shapes.or(out[0], Shapes.box(r.minX, r.minY, r.minZ, r.maxX, r.maxY, r.maxZ));
        });
        return out[0].optimize();
    }

    /** Same mapping as MapDecorStaticBlock.rotateAabbY. */
    private static AABB rotateY(AABB b, Direction facing) {
        return switch (facing) {
            case EAST -> new AABB(1.0 - b.maxZ, b.minY, b.minX, 1.0 - b.minZ, b.maxY, b.maxX);
            case SOUTH -> new AABB(1.0 - b.maxX, b.minY, 1.0 - b.maxZ, 1.0 - b.minX, b.maxY, 1.0 - b.minZ);
            case WEST -> new AABB(b.minZ, b.minY, 1.0 - b.maxX, b.maxZ, b.maxY, 1.0 - b.minX);
            default -> b;
        };
    }
}
