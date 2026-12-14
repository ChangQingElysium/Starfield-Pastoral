package com.stardew.craft.gingerisland;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.npc.runtime.IslandStandIns;
import com.stardew.craft.npc.runtime.NpcSpawnManager;
import com.stardew.craft.player.PlayerDataManager;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;

/** Villager stand-ins on the island copies of farms that do not own the valley's island. */
@GameTestHolder("stardewcraft_island_instances")
@net.neoforged.neoforge.gametest.PrefixGameTestTemplate(false)
public final class IslandStandInGameTests {
    private IslandStandInGameTests() {}

    @GameTest(templateNamespace = "stardewcraft_island_instances", template = "empty", timeoutTicks = 600)
    public static void leoStandInLivesOnlyOnItsOwnIslandCopyWhileVisited(GameTestHelper test) {
        var server = test.getLevel().getServer();
        var island = Objects.requireNonNull(server.getLevel(IslandInstanceSlots.DIMENSION));
        var valley = Objects.requireNonNull(server.getLevel(ModDimensions.STARDEW_VALLEY));
        var farms = FarmInstanceRegistry.get(server);
        UUID owner = UUID.randomUUID();
        var farm = farms.createFarm(owner, "StandInHost", "Stand-in island", FarmType.STANDARD);
        var origin = IslandInstanceSlots.get(server).reserve(farm.getInstanceId());
        PlayerDataManager.getPlayerData(owner).addMailFlag("addedParrotBoy");
        var dock = origin.offset(WillyDockLanding.FEET);
        island.getChunkAt(dock);
        var guest = new FakePlayer(island, new GameProfile(UUID.randomUUID(), "IslandGuest"));
        guest.setPos(Vec3.atBottomCenterOf(dock));
        island.players().add(guest);
        int minutes = com.stardew.craft.time.StardewTimeManager.get().getCurrentTime();
        var stop = com.stardew.craft.npc.runtime.NpcScheduleRuntimeService.islandStandInState(
                valley, "leo", minutes / 60 * 100 + minutes % 60, null, farm, false, false);
        test.assertTrue(stop != null, "Leo has no stop on a recruited farm's island copy");
        var home = com.stardew.craft.npc.runtime.NpcScheduleRuntimeService.resolveWorldTarget(valley, stop, null)
                .position().add(Vec3.atLowerCornerOf(origin));
        // A watching player keeps the stop's chunk loaded; a fake player does not.
        var chunk = new net.minecraft.world.level.ChunkPos(net.minecraft.core.BlockPos.containing(home));
        island.setChunkForced(chunk.x, chunk.z, true);
        long[] seen = {-1};
        test.onEachTick(() -> {
            if (seen[0] < 0) {
                var leo = IslandStandIns.at(island, dock, "leo");
                if (leo == null) return;
                test.assertTrue(leo.isIslandStandIn() && leo.getNpcId().equals("leo"), "The copy is not a tagged Leo stand-in");
                test.assertTrue(IslandInstanceSlots.translation(island, leo.blockPosition()).equals(origin),
                        "The stand-in was placed outside its farm's island copy at " + leo.blockPosition());
                test.assertTrue(leo != NpcSpawnManager.getTrackedNpc(valley, "leo"), "The stand-in replaced Leo's own actor");
                test.assertTrue(IslandStandIns.state(leo) != null && IslandStandIns.target(leo) != null,
                        "The stand-in has no stop of its own");
                island.players().remove(guest);
                seen[0] = test.getTick();
            } else if (test.getTick() - seen[0] > 45) {
                test.assertTrue(IslandStandIns.at(island, dock, "leo") == null, "The stand-in outlived the visit");
                island.setChunkForced(chunk.x, chunk.z, false);
                farms.deleteFarm(owner);
                test.succeed();
            }
        });
    }
}
