package com.stardew.craft.network.payload;

import com.stardew.craft.port.PortGameTests;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.quest.QuestManager;
import com.stardew.craft.quest.ResourceCollectionQuest;
import com.stardew.craft.specialorder.SpecialOrderDefinitions;
import com.stardew.craft.specialorder.SpecialOrderInstance;
import com.stardew.craft.specialorder.SpecialOrderManager;
import com.stardew.craft.specialorder.SpecialOrderWorldData;
import com.stardew.craft.time.StardewTimeManager;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Wood made from logs on the crafting screen counts toward Robin's collection requests. */
@GameTestHolder("stardewcraft_resource_conversion")
@PrefixGameTestTemplate(false)
public final class ResourceConversionQuestGameTests {
    @GameTest(templateNamespace = "stardewcraft_grandpa_shrine", template = "empty")
    public static void convertedWoodCountsTowardCollectionRequests(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "WoodCrafter"));
        var quests = QuestManager.of(player);
        helper.assertTrue(quests != null, "Quest log unavailable");

        var request = new ResourceCollectionQuest();
        request.setId("resource_conversion_test");
        request.setItemId("stardewcraft:wood_normal");
        request.setNumber(50);
        request.setTargetNpc("robin");
        quests.acceptQuest(request, player);

        int today = StardewTimeManager.get().getAbsoluteDay();
        var world = SpecialOrderWorldData.get(level);
        var order = SpecialOrderInstance.create(SpecialOrderDefinitions.get("Robin"), today, today + 6);
        order.setAccepted(true);
        world.active().add(order);
        try {
            var wood = ModItems.WOOD_NORMAL.toStack(4);
            var hardwood = ModItems.WOOD_HARD.toStack(2);
            CraftingMenuCraftSubmitPayload.recordResourceConversion(player, "wood_from_any_log", wood, 48);
            CraftingMenuCraftSubmitPayload.recordResourceConversion(player, "wood_path", wood, 40);
            PortGameTests.assertValueEqual(helper, request.getNumberCollected(), 48, "logs turned into wood");
            CraftingMenuCraftSubmitPayload.recordResourceConversion(player, "wood_from_any_planks", wood, 4);
            helper.assertTrue(request.getNumberCollected() == 50 && !request.isCompleted(),
                    "planks fill the request, which still waits for the report to Robin");

            CraftingMenuCraftSubmitPayload.recordResourceConversion(player, "hardwood_from_any_hardwood_log", hardwood, 6);
            CraftingMenuCraftSubmitPayload.recordResourceConversion(player, "hardwood_from_any_hardwood_planks", hardwood, 1);
            PortGameTests.assertValueEqual(helper, order.objectives().get(0).progress(), 7, "converted hardwood for Robin's order");
            PortGameTests.assertValueEqual(helper, order.objectives().get(1).progress(), 0, "conversion is not a donation");
        } finally {
            world.active().remove(order);
            quests.removeQuest("resource_conversion_test", player);
        }
        helper.succeed();
    }
}
