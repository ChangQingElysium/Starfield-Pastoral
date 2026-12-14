package com.stardew.craft.npc.runtime;

import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.farm.SpouseResidence;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/**
 * A spouse commute toward a farm whose front door cannot be resolved used to throw inside the server tick
 * ({@code SpouseResidence.porch} on a null door) and crash the whole server. It must wait for coordinates instead.
 */
@GameTestHolder("stardewcraft_npc_runtime")
@PrefixGameTestTemplate(false)
public final class FarmhouseCommuteDoorGameTests {
    private FarmhouseCommuteDoorGameTests() {
    }

    @GameTest(templateNamespace = "stardewcraft_npc_runtime", template = "ring_utilities")
    public static void commuteWaitsInsteadOfCrashingWithoutFarmhouseDoor(GameTestHelper h) {
        var level = h.getLevel();
        var farms = FarmInstanceRegistry.get(level.getServer());
        var owner = UUID.randomUUID();
        var farm = farms.createFarm(owner, "Owner", "NoDoor", FarmType.STANDARD);
        try {
            h.assertTrue(farm.farmhouseFrontDoor() == null, "Fixture farm unexpectedly resolved a front door");
            var home = SpouseResidence.main(farm);
            h.assertTrue(home.porchOrNull() == null, "Porch resolved without a front door");
            var state = new NpcRuntimeState("commute_door_probe");
            state.setActiveScheduleKey(FarmhouseCommute.HOME);
            var route = FarmhouseCommute.route(level, state, h.absolutePos(new BlockPos(1, 2, 1)), null, home);
            h.assertTrue(route != null && route.status == NpcRoutePlanner.RouteStatus.WAITING_FOR_COORDINATES
                    && "missing_farmhouse_door".equals(route.diagnosticReason),
                    "Commute without a front door did not wait for coordinates: "
                            + (route == null ? "null" : route.status + "/" + route.diagnosticReason));
        } finally {
            farms.deleteFarm(owner);
        }
        h.succeed();
    }
}
