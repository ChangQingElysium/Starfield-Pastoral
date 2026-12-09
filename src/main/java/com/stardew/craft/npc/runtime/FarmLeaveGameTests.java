package com.stardew.craft.npc.runtime;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farm_leave")
@PrefixGameTestTemplate(false)
public final class FarmLeaveGameTests {
    @GameTest(templateNamespace = "stardewcraft_grandpa_shrine", template = "empty")
    public static void farmersLeaveWithoutEndingTheFarm(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var level = Objects.requireNonNull(server.getLevel(ModDimensions.STARDEW_VALLEY));
        var registry = FarmInstanceRegistry.get(server);
        UUID owner = UUID.randomUUID(), first = UUID.randomUUID(), second = UUID.randomUUID();
        UUID lone = UUID.randomUUID();
        try {
            registry.createFarm(owner, "LeaveOwner", "Leave test", FarmType.STANDARD);
            helper.assertTrue(registry.addMember(owner, first) && registry.addMember(owner, second), "Members could not join");
            registry.createFarm(lone, "LoneOwner", "Lone test", FarmType.STANDARD);

            helper.assertTrue(!FarmLeaveService.canLeave(FakePlayerFactory.get(level, new GameProfile(lone, "LoneOwner"))),
                    "A lone farmer was offered leaving");
            helper.assertTrue(!FarmLeaveService.leave(server, lone, lone, null), "A lone farmer left their own farm");
            helper.assertTrue(FarmLeaveService.canLeave(FakePlayerFactory.get(level, new GameProfile(second, "LeaveSecond"))),
                    "A farmhand was not offered leaving");

            helper.assertTrue(FarmLeaveService.leave(server, second, owner, null), "Farmhand could not leave");
            helper.assertTrue(!registry.hasFarm(second) && registry.getFarm(owner).getFarmerCount() == 2,
                    "Farmhand leaving changed the wrong farm");

            helper.assertTrue(FarmLeaveService.leave(server, owner, owner, first), "Owner could not leave");
            var farm = registry.getFarm(first);
            helper.assertTrue(farm != null && registry.getFarm(owner) == null && !registry.hasFarm(owner)
                    && farm.getFarmerCount() == 1 && "Leave test".equals(farm.getFarmName()),
                    "Owner leaving did not hand the farm on");
            helper.assertTrue(!FarmLeaveService.leave(server, first, first, null), "The last farmer left");
        } finally {
            for (UUID id : new UUID[]{owner, first, lone}) {
                if (registry.getFarm(id) != null) registry.deleteFarm(id);
            }
        }
        helper.succeed();
    }
}
