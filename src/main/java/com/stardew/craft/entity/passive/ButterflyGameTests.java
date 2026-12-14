package com.stardew.craft.entity.passive;

import com.stardew.craft.entity.ModEntities;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_wildlife")
@PrefixGameTestTemplate(false)
public final class ButterflyGameTests {
    @GameTest(template = "empty")
    public static void seasonalFlightWindows(GameTestHelper test) {
        test.assertTrue(ButterflyHabitat.seasonAllows(0, 1, 899), "Spring flight ended early");
        test.assertTrue(!ButterflyHabitat.seasonAllows(1, 1, 900), "Summer flight after 15:00");
        test.assertTrue(!ButterflyHabitat.seasonAllows(2, 7, 700), "Ordinary autumn flight");
        test.assertTrue(!ButterflyHabitat.seasonAllows(3, 7, 1019), "Winter flight before dusk");
        test.assertTrue(ButterflyHabitat.seasonAllows(3, 28, 1020), "Missing fourth winter evening");
        test.assertTrue(!ButterflyHabitat.seasonAllows(3, 27, 1020), "Winter flight on wrong date");
        test.assertTrue(!ButterflyHabitat.fireflyTime(1, 1199) && ButterflyHabitat.fireflyTime(1, 1200), "Summer dusk boundary");
        test.assertTrue(!ButterflyHabitat.fireflyTime(0, 1250) && !ButterflyHabitat.fireflyTime(3, 1250), "Fireflies outside summer");
        test.assertTrue(!ModEntities.AMBIENT_FIREFLY.get().create(test.getLevel()).save(new CompoundTag()), "Firefly persisted across unload");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void variantsAndLateObservers(GameTestHelper test) {
        test.assertTrue(variants(0, false).equals(Set.of(160, 163, 166, 180, 183, 186)), "Spring colours");
        test.assertTrue(variants(1, false).equals(Set.of(128, 132, 136, 148, 152, 156, 169, 173, 480, 484)), "Summer colours");
        test.assertTrue(variants(3, false).equals(Set.of(397)), "Winter colour");
        test.assertTrue(variants(3, true).equals(Set.of(364, 368, 372, 376)), "Island colours");

        var field = ModEntities.FIELD_BUTTERFLY.get();
        var butterfly = field.create(test.getLevel());
        butterfly.arrive(null, Vec3.ZERO, 484);
        var late = field.create(test.getLevel());
        late.getEntityData().assignValues(butterfly.getEntityData().getNonDefaultValues());
        test.assertTrue(late.colour() == 484, "Rare colour changed for a late observer");
        test.assertTrue(!butterfly.save(new CompoundTag()), "Ambient butterfly entered save data");
        test.succeed();
    }

    private static Set<Integer> variants(int season, boolean island) {
        var observed = new HashSet<Integer>();
        var random = RandomSource.create(412776L);
        for (int i = 0; i < 4096; i++) observed.add(ButterflyHabitat.colour(season, island, random));
        return observed;
    }
}
