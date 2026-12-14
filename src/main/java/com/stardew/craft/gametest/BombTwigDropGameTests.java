package com.stardew.craft.gametest;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.bomb.StardewBombEntity;
import com.stardew.craft.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A blasted twig leaves its loot, wood, and never the placeable twig block. */
@GameTestHolder("stardewcraft_bombs")
@PrefixGameTestTemplate(false)
public final class BombTwigDropGameTests {
    @GameTest(templateNamespace = "stardewcraft_bombs", template = "ring_utilities", timeoutTicks = 100)
    public static void blastedTwigDropsWood(GameTestHelper helper) throws Exception {
        var level = helper.getLevel();
        BlockPos twig = helper.absolutePos(new BlockPos(8, 4, 8));
        level.setBlockAndUpdate(twig.below(), Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(twig, ModBlocks.FARM_TWIG.get().defaultBlockState());
        var explode = StardewBombEntity.class.getDeclaredMethod("explode");
        explode.setAccessible(true);
        var bomb = new StardewBombEntity(ModEntities.STARDEW_BOMB.get(), level);
        bomb.setPos(twig.getX() + 1.5D, twig.getY(), twig.getZ() + 0.5D);
        explode.invoke(bomb);
        helper.assertTrue(level.isEmptyBlock(twig), "The bomb left the twig");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(twig).inflate(3));
        helper.assertTrue(drops.stream().anyMatch(e -> e.getItem().is(ModItems.WOOD_NORMAL.get()))
                        && drops.stream().noneMatch(e -> e.getItem().is(ModItems.FARM_TWIG.get())),
                "Blasted twig should drop wood, got " + drops.stream().map(e -> e.getItem().toString()).toList());
        drops.forEach(ItemEntity::discard);
        helper.succeed();
    }
}
