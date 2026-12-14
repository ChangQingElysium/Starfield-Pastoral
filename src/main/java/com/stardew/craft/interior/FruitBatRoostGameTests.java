package com.stardew.craft.interior;

import com.stardew.craft.entity.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_wildlife")
@PrefixGameTestTemplate(false)
public final class FruitBatRoostGameTests {
    @GameTest(template = "empty")
    public static void flightStopsAtFirstExit(GameTestHelper test) {
        int straight = 0, edge = 0;
        for (int tick = 0; tick < 4096; tick++) {
            var f = FruitBatRoost.roll(2027, tick);
            if (f == null) continue;
            if (f.straight()) straight++;
            else edge++;
            for (int age = 0; age < f.duration(); age++)
                test.assertTrue(f.visible(f.at(age)), "A cave flight reappeared after an exit");
            test.assertTrue(f.duration() > 0 && !f.visible(f.at(f.duration())), "Flight ended inside the cave");
        }
        test.assertTrue(straight > 0 && edge > 0, "Missing flight path");
        test.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 230)
    public static void lateViewerReconstructsExistingFlight(GameTestHelper test) {
        var world = test.getLevel();
        var scene = ModEntities.FRUIT_BAT_ROOST.get().create(world);
        var pos = test.absolutePos(new BlockPos(2, 2, 2));
        // Select a room with a flight on the entrance tick so the replay check is deterministic.
        long start = world.getGameTime();
        var candidate = pos;
        for (int i = 0; i < 4096 && FruitBatRoost.roll(Mth.getSeed(candidate) ^ start, start) == null; i++)
            candidate = candidate.east();
        scene.arrive(candidate);
        scene.tick();
        test.assertTrue(!scene.flights().isEmpty(), "No flight in the selected room");
        test.assertTrue(!scene.save(new CompoundTag()), "Fruit cave effect should not persist across unload");
        test.runAfterDelay(3, () -> {
            scene.tick();
            var observer = ModEntities.FRUIT_BAT_ROOST.get().create(world);
            observer.setPos(scene.position());
            observer.getEntityData().assignValues(scene.getEntityData().getNonDefaultValues());
            observer.tick();
            test.assertTrue(scene.flights().equals(observer.flights()), "Late viewer has a different flight");
            test.succeed();
        });
    }
}
