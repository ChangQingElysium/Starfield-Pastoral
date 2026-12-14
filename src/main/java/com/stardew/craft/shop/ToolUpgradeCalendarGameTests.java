package com.stardew.craft.shop;

import com.stardew.craft.player.PlayerStardewData;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_tool_upgrade_calendar")
@PrefixGameTestTemplate(false)
public final class ToolUpgradeCalendarGameTests {
    /** Clint counts calendar days, so nights a farmer spends offline still bring the tool closer. */
    @GameTest(templateNamespace = "stardewcraft_grandpa_shrine", template = "empty")
    public static void offlineNightsCount(GameTestHelper h) {
        var data = new PlayerStardewData(UUID.randomUUID());
        data.setToolBeingUpgraded("stardewcraft:copper_axe");
        data.setDaysLeftForToolUpgrade(2, 10);
        BlacksmithService.catchUpOfflineDays(data, 11);
        h.assertTrue(data.getDaysLeftForToolUpgrade() == 1 && data.getToolUpgradeCountedDay() == 11, "One offline night was not counted");
        BlacksmithService.catchUpOfflineDays(data, 11);
        h.assertTrue(data.getDaysLeftForToolUpgrade() == 1, "The same day was counted twice");
        BlacksmithService.catchUpOfflineDays(data, 20);
        h.assertTrue(data.getDaysLeftForToolUpgrade() == 0, "A long absence did not finish the upgrade");

        var legacy = PlayerStardewData.fromNBT(new net.minecraft.nbt.CompoundTag(), UUID.randomUUID());
        legacy.setToolBeingUpgraded("stardewcraft:copper_axe");
        legacy.setDaysLeftForToolUpgrade(2, 0);
        BlacksmithService.catchUpOfflineDays(legacy, 30);
        h.assertTrue(legacy.getDaysLeftForToolUpgrade() == 2, "An old save without a counted day was guessed at");
        h.succeed();
    }
}
