package com.stardew.craft.gingerisland;

import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.passive.ShoreCrab;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_wildlife")
@PrefixGameTestTemplate(false)
public final class ShoreCrabGameTests {
    @GameTest(template = "empty")
    public static void independentDockAndRevisitRolls(GameTestHelper test) {
        var random = RandomSource.create(123239);
        var dock = new int[4];
        int south = 0;
        for (int i = 0; i < 20000; i++) {
            dock[ShoreCrabVisits.roll(false, random)]++;
            south += ShoreCrabVisits.roll(true,random);
        }
        test.assertTrue(dock[1] > 1600 && dock[1] < 2000 && dock[2] > 1600 && dock[2] < 2000
                && dock[3] > 130 && dock[3] < 270, "The two dock sites should roll independently");
        test.assertTrue(south > 4700 && south < 5300, "Wrong island revisit chance");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void hopIntoWater(GameTestHelper test) {
        var world = test.getLevel();
        var start = test.absolutePos(new BlockPos(1, 3, 2));
        for (int i = 0; i < 9; i++) {
            var tile = start.east(i);
            world.setBlock(tile.below(), i < 2 ? Blocks.SAND.defaultBlockState() : Blocks.WATER.defaultBlockState(), 2);
            world.setBlock(tile, Blocks.AIR.defaultBlockState(), 2);
        }
        ShoreCrab crab = ModEntities.SHORE_CRAB.get().create(world);
        crab.arrive(start);
        crab.startle(start.getX() - 1);
        boolean airborne = false;
        for (int i = 0; i < 45 && !crab.isRemoved(); i++) {
            crab.tick();
            if (crab.modelAnimation(false, 0).clip().equals("dive") && crab.getY() > start.getY() + .4) airborne = true;
        }
        test.assertTrue(airborne && crab.isRemoved() && crab.getX() >= start.getX() + 2, "Missing hop or early splash");
        test.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void lateVisitorSeesEscapeAndFade(GameTestHelper test) {
        var world = test.getLevel();
        var pos = test.absolutePos(new BlockPos(2,4,2));
        var crab = ModEntities.SHORE_CRAB.get().create(world);
        crab.arrive(pos);
        crab.startle(pos.getX()+2);
        var observer = ModEntities.SHORE_CRAB.get().create(world);
        observer.getEntityData().assignValues(crab.getEntityData().getNonDefaultValues());
        test.assertTrue(!crab.save(new CompoundTag()), "Wildlife persisted across unload");
        test.runAfterDelay(90, () -> test.assertTrue(crab.modelAnimation(false,.25f).equals(observer.modelAnimation(false,.25f))
                && crab.opacity(0) == observer.opacity(0) && Math.abs(crab.opacity(0)-.5f)<.07, "Observer missed the fading crab"));
        test.runAfterDelay(101, () -> {crab.tick();test.assertTrue(crab.isRemoved(), "Escape outlived five seconds");test.succeed();});
    }
}
