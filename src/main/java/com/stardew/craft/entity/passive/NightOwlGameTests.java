package com.stardew.craft.entity.passive;

import com.stardew.craft.api.v1.world.StardewRegion;
import com.stardew.craft.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_wildlife")
@PrefixGameTestTemplate(false)
public final class NightOwlGameTests {
    @GameTest(template = "empty")
    public static void crossesNorthEdgeAfterDark(GameTestHelper test) {
        int[] sunset = {1200, 1200, 1140, 1020};
        for (int season = 0; season < sunset.length; season++) {
            int start = sunset[season];
            test.assertTrue(!NightOwlFlights.dark(season, start - 1) && NightOwlFlights.dark(season, start),
                    "Wrong full-night threshold in season " + season);
        }
        var world = test.getLevel();
        var anchor = test.absolutePos(new BlockPos(4, 1, 4));
        var map = new StardewRegion.Box(anchor.offset(-2, 0, -2), anchor.offset(2, 8, 2));
        var bird = ModEntities.NIGHT_OWL.get().create(world);
        var valley = world.getServer().getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
        var forest = OutdoorHabitat.at(valley, new BlockPos(-98,64,56));
        test.assertTrue(forest != null, "Forest habitat unavailable");
        bird.enter(forest, map, anchor, anchor.getX());
        var start = bird.position();
        test.assertTrue(start.z == map.min().getZ() - 1.5 && !bird.save(new CompoundTag()), "Entry or persistence changed");
        for (int i = 0; i < 8; i++) {
            bird.tickCount++;
            bird.tick();
        }
        test.assertTrue(Math.abs(bird.getX() - start.x - .3125) < 1e-5
                && Math.abs(bird.getZ() - start.z - 1.25) < 1e-5, "Changed diagonal ground speed");
        bird.setPos(bird.getX(), bird.getY(), map.max().getZ() + .99);
        bird.tickCount++;
        bird.tick();
        test.assertTrue(bird.isRemoved(), "Owl remained beyond the edge");
        test.succeed();
    }
}
