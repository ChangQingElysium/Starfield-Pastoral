package com.stardew.craft.combat.equipment;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_slime_corner")
@PrefixGameTestTemplate(false)
public final class HutchRingGameTests {
    @GameTest(template = "flight_room")
    public static void ringBlastOnlyHitsMonsters(GameTestHelper h) {
        var level = h.getLevel();
        var cow = h.spawn(EntityType.COW, 2, 1, 2);
        var enemy = h.spawn(EntityType.ZOMBIE, 3, 1, 2);
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        var blast = RingEffectHandler.RING_BLAST;
        h.assertTrue(!blast.shouldDamageEntity(null, player) && blast.getKnockbackMultiplier(player) == 0,
                "Ring blast affects farmers");
        float before = cow.getHealth(), enemyBefore = enemy.getHealth();
        level.explode(null, null, blast, cow.position().add(.5, .8, 0), 2, false, Level.ExplosionInteraction.NONE);
        h.assertTrue(cow.getHealth() == before && enemy.getHealth() < enemyBefore, "Wrong ring blast targets");
        h.succeed();
    }
}
