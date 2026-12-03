package com.stardew.craft.farm;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class FarmChoreTilesGameTests {
    private static final UUID OWNER = UUID.fromString("9c90e8f4-7f2e-4851-bd90-b4aedfa2edfc");

    private static void put(ServerLevel level, BlockPos pos, Block block) {
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private static BlockPos patch(FarmInstance farm) {
        var max = farm.getFarmBoundsMax();
        return max.offset(-3, -3, -16);
    }

    private static List<BlockPos> sample(ServerLevel level, FarmInstance farm, FarmChoreTiles.Kind kind, BlockPos patch) {
        var result = new ArrayList<BlockPos>();
        FarmChoreTiles.visit(level, farm, kind, pos -> {
            if (pos.getY() == patch.getY() && pos.getZ() == patch.getZ() && Math.abs(pos.getX() - patch.getX()) <= 4)
                result.add(pos);
        });
        return result;
    }

    private static void check(GameTestHelper h, ServerLevel level, FarmInstance farm, BlockPos p) {
        var objects = sample(level, farm, FarmChoreTiles.Kind.OBJECT, p);
        var terrain = sample(level, farm, FarmChoreTiles.Kind.TERRAIN, p);
        h.assertTrue(objects.equals(List.of(p, p.east())), "Covered twig and chest, excluding foreign chest: " + objects);
        h.assertTrue(terrain.equals(List.of(p.east(2), p.east(3))), "Bare soil and pasture: " + terrain);
    }

    private static void plant(ServerLevel level, BlockPos p) {
        for (int i = 0; i <= 4; i++) put(level, p.east(i).below(), Blocks.DIRT);
        put(level, p, ModBlocks.FARM_TWIG.get());
        put(level, p.above(2), Blocks.OAK_LOG);
        put(level, p.east(), Blocks.CHEST);
        put(level, p.east(2), Blocks.FARMLAND);
        put(level, p.east(3), ModBlocks.PASTURE_GRASS.get());
        put(level, p.east(4), Blocks.CHEST);
    }

    @GameTest(templateNamespace="stardewcraft_farmhouse_exterior", template="empty")
    public static void loadedAndStoredFarmChoreTiles(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var registry = FarmInstanceRegistry.get(level.getServer());
        var farm = registry.getFarm(OWNER);
        if (farm == null) {
            farm = registry.createFarm(OWNER, "ChoreTest", "Remote field", FarmType.STANDARD);
            var p = patch(farm);
            plant(level, p);
            check(h, level, farm, p);
            StardewCraft.LOGGER.info("[CHORE-TILES] Saved live field at {}", p);
        } else {
            var p = patch(farm);
            h.assertFalse(level.hasChunkAt(p), "Field must start unloaded after restart");
            check(h, level, farm, p);
            h.assertFalse(level.hasChunkAt(p) || level.hasChunkAt(p.east(4)), "Counting old chunks must leave them unloaded");
            put(level, p.east(), Blocks.AIR);
            put(level, p.east(3), Blocks.AIR);
            h.assertTrue(sample(level, farm, FarmChoreTiles.Kind.OBJECT, p).equals(List.of(p)), "Live chest removal overrides stored result");
            h.assertTrue(sample(level, farm, FarmChoreTiles.Kind.TERRAIN, p).equals(List.of(p.east(2))), "Live grass removal overrides stored result");
            plant(level, p);
            StardewCraft.LOGGER.info("[CHORE-TILES] Reloaded field passed unloaded, farm boundary, canopy and live edits at {}", p);
        }
        h.succeed();
    }
}
