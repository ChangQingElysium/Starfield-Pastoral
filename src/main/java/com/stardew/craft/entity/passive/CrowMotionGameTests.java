package com.stardew.craft.entity.passive;

import com.stardew.craft.entity.ModEntities;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_livestock")
@PrefixGameTestTemplate(false)
public final class CrowMotionGameTests {
    @GameTest(template = "empty", batch = "crow_field")
    public static void peckContactAndLateTracking(GameTestHelper h) {
        for (int count = 1; count <= 4; count++) {
            int sounds = 0;
            for (int ms = 0; ms < CrowMotion.endPeck(count); ms += 50) {
                if (CrowMotion.contact(ms, count)) {
                    sounds++;
                    h.assertTrue(CrowMotion.sample(CrowEntity.STATE_PECKING, count, ms).clip().equals("peck"),
                            "Sound outside contact");
                }
            }
            h.assertTrue(sounds == count, "Wrong peck count");
        }
        var bird = ModEntities.CROW.get().create(h.getLevel());
        var saved = new CompoundTag();
        bird.addAdditionalSaveData(saved);
        saved.putInt("CrowState", CrowEntity.STATE_PECKING);
        saved.putInt("CrowDetail", 4);
        saved.putInt("StateTimer", 20);
        bird.readAdditionalSaveData(saved);
        var pose = bird.modelAnimation(false, 0);
        h.assertTrue(pose.clip().equals("peck") && Math.abs(pose.time() - 0.18) < 0.001, "Reload restarted peck");
        h.assertTrue(CrowMotion.sample(CrowEntity.STATE_HOPPING, 0, 200).clip().equals("hop"), "Hop became flight");
        int flags = CrowMotion.LOW | CrowMotion.SLOW;
        h.assertTrue(CrowMotion.sample(CrowEntity.STATE_FLYING_AWAY, flags, 50).clip().equals("flush_low")
                && CrowMotion.sample(CrowEntity.STATE_FLYING_AWAY, flags, 200).clip().equals("fly_slow"),
                "Lost low departure or slow cycle");
        h.succeed();
    }
}
