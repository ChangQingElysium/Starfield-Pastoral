package com.stardew.craft.farm;

import com.stardew.craft.building.runtime.BuildingBounds;
import com.stardew.craft.building.runtime.BuildingRecord;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.building.runtime.UtilityBuildings;
import com.stardew.craft.forest.RaccoonStump;
import com.stardew.craft.npc.runtime.NpcDialogueEventData;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import java.util.List;
import java.util.UUID;

@GameTestHolder("stardewcraft_slime_corner")
@PrefixGameTestTemplate(false)
public final class HutchNightGameTests {
    @GameTest(template = "flight_room")
    public static void deathLocationControlsProgress(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var valley = server.getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
        var data = BuildingWorldData.get(server);
        var id = UUID.randomUUID();
        var pos = new net.minecraft.core.BlockPos(17000, -48, 17000);
        var farms = FarmInstanceRegistry.get(server);
        var owner = UUID.randomUUID();
        var farm = farms.createFarm(owner, "Owner", "KillTest", FarmType.STANDARD);
        var home = new BuildingRecord(id, farm.getInstanceId(), farm.getSlotIndex(), UtilityBuildings.SLIME_HUTCH,
                BuildingRecord.Mode.PREFAB, valley.dimension().location(), pos, pos, net.minecraft.core.Direction.SOUTH,
                new BuildingBounds(pos, pos.offset(1, 1, 1)), BuildingRecord.Phase.READY, 1,
                BuildingRecord.Residence.VALID, 1, "");
        try {
            h.assertTrue(data.importCompletedPrefab(id.toString(), home) == BuildingWorldData.Result.SUCCESS,
                    "Could not register test building");
            data.reserveHutch(id, pos);
            data.finishHutch(id);
            var slime = com.stardew.craft.entity.ModEntities.GREEN_SLIME.get().create(valley);
            slime.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos.offset(3, 1, 3)));
            h.assertTrue(SlimeHutchRoom.isHutchSlime(slime), "First generation counted inside");
            var other = net.minecraft.world.entity.EntityType.ZOMBIE.create(valley);
            other.setPos(slime.position());
            h.assertTrue(!SlimeHutchRoom.isHutchSlime(other), "Non-slime lost progress");
            slime.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos.west()));
            h.assertTrue(!SlimeHutchRoom.isHutchSlime(slime), "Outdoor slime lost progress");
        } finally {
            data.demolish(id);
            farms.deleteFarm(owner);
        }
        h.succeed();
    }

    @GameTest(template = "flight_room")
    public static void sharedTopicAndPlanePriority(GameTestHelper h) {
        var level = h.getLevel();
        var farms = FarmInstanceRegistry.get(level.getServer());
        UUID owner = UUID.randomUUID(), member = UUID.randomUUID(), other = UUID.randomUUID();
        var farm = farms.createFarm(owner, "Owner", "Hutch", FarmType.STANDARD);
        try {
            farms.addMember(owner, member);
            SlimeHutchRoom.announceCompletion(level, farm);
            var topics = NpcDialogueEventData.get(level.getServer());
            String key = "structureBuilt_Slime Hutch";
            h.assertTrue(topics.activeKeys(owner, "Robin").contains(key)
                    && topics.activeKeys(member, "Robin").contains(key)
                    && !topics.isActive(other, key), "Robin topic crossed farm boundaries");
            var nights = WitchNight.get(level);
            PlayerDataManager.getPlayerData(member).addMailFlag("gotFirstBillboardPrizeTicket");
            nights.schedule(level, farm, 30, List.of(owner));
            nights.schedule(level, farm, 31, List.of(member));
            h.assertTrue(farm.qiPlaneDay() == 0, "Offline ticket or earthquake incorrectly triggered plane");
            for (int i = 0; i < 2; i++)
                h.assertTrue(nights.schedule(level, farm, 32, List.of(member)) == WitchNight.Night.RESERVED,
                        "Plane lost its night on retry");
            h.assertTrue(farm.qiPlaneDay() == 32 && PlayerDataManager.getPlayerData(owner).hasMailFlag("sawQiPlane")
                    && PlayerDataManager.getPlayerData(member).hasMailFlag("sawQiPlane")
                    && !PlayerDataManager.getPlayerData(other).hasMailFlag("sawQiPlane"), "Wrong plane recipients");
        } finally {
            farms.deleteFarm(owner);
        }
        h.succeed();
    }

    @GameTest(template = "flight_room")
    public static void fallenTreeOnlyReservesOneNight(GameTestHelper h) {
        var level = h.getLevel();
        var farms = FarmInstanceRegistry.get(level.getServer());
        UUID owner = UUID.randomUUID();
        var farm = farms.createFarm(owner, "Owner", "Tree", FarmType.STANDARD);
        try {
            var nights = WitchNight.get(level);
            nights.schedule(level, farm, 50, List.of(owner));
            h.assertTrue(farm.qiPlaneDay() == 0, "Plane one day early");
            nights.schedule(level, farm, 51, List.of(owner));
            h.assertTrue(farm.qiPlaneDay() == 51, "Missing day 51 plane");
            com.stardew.craft.communitycenter.state.FarmTownHistory.record(
                    com.stardew.craft.communitycenter.state.CommunityCenterSavedData.get(level), owner, "ccPantry", 51);
            int hits = 0;
            for (int day = 52; day < 2052 && hits < 2; day++) {
                var r = StardewDeterministicRandom.create(day, level.getServer().overworld().getSeed() / 2, 0);
                for (int i = 0; i < 10; i++) r.nextDouble();
                if (r.nextDouble() >= .1 || r.nextDouble() < .017) continue;
                boolean first = hits++ == 0;
                var choice = nights.schedule(level, farm, day, List.of(owner));
                h.assertTrue((choice == WitchNight.Night.RESERVED) == first
                        && RaccoonStump.settleNight(level, farm, day) == first, "Stale tree priority");
            }
            h.assertTrue(hits == 2, "Missing tree rolls");
        } finally {
            farms.deleteFarm(owner);
        }
        h.succeed();
    }
}
