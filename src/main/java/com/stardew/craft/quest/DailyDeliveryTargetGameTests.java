package com.stardew.craft.quest;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farm_debris")
@PrefixGameTestTemplate(false)
public final class DailyDeliveryTargetGameTests {
    private DailyDeliveryTargetGameTests() {}

    /** ItemDeliveryQuest.GetValidTargetList: met villagers only, Sandy after the bus (event 67), Kent from year 2. */
    @GameTest(templateNamespace = "stardewcraft_farm_debris", template = "ring_utilities")
    public static void deliveryRequestsComeFromMetVillagersWhoAreAround(GameTestHelper h) {
        var level = h.getLevel();
        var farmer = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "DeliveryBoard"));
        var friends = NpcFriendshipDataManager.get(level);
        var seen = EventSeenData.get(farmer.serverLevel());
        boolean busOpen = seen.hasAnyPlayerSeen("67");
        var pool = List.of("linus", "sandy", "kent");
        try {
            friends.getOrCreate(farmer.getUUID(), "linus").setLastTalkDayKey(1);
            friends.getOrCreate(farmer.getUUID(), "sandy").setLastTalkDayKey(1);
            var targets = DailyQuestGenerator.deliveryTargets(pool, farmer);
            h.assertTrue(targets.contains("linus"), "A met villager cannot ask for a delivery: " + targets);
            h.assertTrue(targets.contains("sandy") == busOpen, "Sandy asks before the bus reopens the desert: " + targets);
            h.assertTrue(com.stardew.craft.time.StardewTimeManager.get().getCurrentYear() >= 2 || !targets.contains("kent"),
                    "Kent asks before he returns: " + targets);
            seen.markSeen(farmer.getUUID(), "67");
            h.assertTrue(DailyQuestGenerator.deliveryTargets(pool, farmer).contains("sandy"),
                    "Sandy never asks once the desert bus runs");
        } finally {
            seen.clearSeen(farmer.getUUID());
        }
        h.succeed();
    }
}
