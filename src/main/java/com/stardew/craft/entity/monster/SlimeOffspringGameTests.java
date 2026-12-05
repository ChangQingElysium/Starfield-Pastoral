package com.stardew.craft.entity.monster;

import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.monster.MonsterSpawnContext;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_slime_corner")
@PrefixGameTestTemplate(false)
public final class SlimeOffspringGameTests {
    @GameTest(template = "flight_room")
    public static void rareBirthDropsSurviveReload(GameTestHelper test) {
        var level = test.getLevel();
        var slime = ModEntities.GREEN_SLIME.get().create(level);
        slime.initialize(1);
        var oracle = net.minecraft.util.RandomSource.create(0);
        long seed = 0;
        do {
            oracle.setSeed(++seed);
        } while (oracle.nextDouble() >= .001);
        int coins = 1;
        while (oracle.nextDouble() < .65) coins++;
        slime.monsterState().replaceBornDrops(java.util.List.of());
        slime.getRandom().setSeed(seed);
        slime.rollGolden(280);
        var copy = ModEntities.GREEN_SLIME.get().create(level);
        copy.load(slime.saveWithoutId(new CompoundTag()));
        var drops = copy.monsterState().bornDrops();
        test.assertTrue(copy.color() == 0xffff32 && drops.equals(java.util.Collections.nCopies(coins, "stardewcraft:gold_coin")),
                "Golden birth lost tint or coin count");
        for (String id : java.util.List.of("stardewcraft:gold_coin", "394", "60", "62", "797", "766"))
            test.assertTrue(!com.stardew.craft.monster.MonsterSourceLoot.item(id, 1).isEmpty(), "Unresolved drop " + id);
        var aqua = ModEntities.SLUDGE.get().create(level);
        aqua.initialize(9999899);
        test.assertTrue(aqua.color() == 0x00ffc8 && java.util.Set.of("394", "60", "62", "797", "766")
                .containsAll(aqua.monsterState().bornDrops()), "Aqua retained ordinary birth drops");
        test.succeed();
    }

    @GameTest(template = "flight_room")
    public static void recoloredOffspringRetainsBirthTable(GameTestHelper test) {
        var level = test.getLevel();
        var child = ModEntities.GREEN_SLIME.get().create(level);
        var context = new MonsterSpawnContext(MonsterSpawnContext.Source.OFFSPRING, 1, false, null);
        child.initializeOffspring(context, 0x2400ff);
        child.setSourceStats(27, 13, 4, .07f);
        child.startChild();
        child.applyWitchColor(0x292b30);

        var copy = ModEntities.GREEN_SLIME.get().create(level);
        copy.load(child.saveWithoutId(new CompoundTag()));
        test.assertTrue(copy.variant() == SlimeVariant.GREEN && !copy.firstGeneration()
                && copy.color() == 0x292b30, "Lost the parent's species, generation or witch tint");
        test.assertTrue(copy.monsterState().identity().getPath().equals("frost_jelly")
                && copy.monsterState().stats().getDamage() == 13 && copy.getHealth() == 27,
                "Reload lost the blue birth table or inherited combat values");
        test.succeed();
    }
}
