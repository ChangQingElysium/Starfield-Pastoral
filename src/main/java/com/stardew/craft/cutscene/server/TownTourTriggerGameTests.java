package com.stardew.craft.cutscene.server;

import com.stardew.craft.port.PortGameTests;
import com.mojang.authlib.GameProfile;
import com.stardew.craft.api.v1.cutscene.StardewCutsceneTriggers;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.data.EventRegistry;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Town arrivals fire wherever the farmer walks in: over the hill from the bus stop, or anywhere across the forest gap. */
@GameTestHolder("stardewcraft_town_tour_trigger")
@PrefixGameTestTemplate(false)
public final class TownTourTriggerGameTests {
    @GameTest(templateNamespace = "stardewcraft_grandpa_shrine", template = "empty")
    public static void tourStartsOnAnyWayIntoTown(GameTestHelper helper) {
        var valley = helper.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        helper.assertTrue(valley != null, "Valley dimension missing");
        var tour = EventRegistry.getById(HouseholdFarmVisit.COMMUNITY_TOUR);
        helper.assertTrue(tour != null, "Tour event missing");
        var type = ResourceLocation.tryParse(tour.trigger().type());
        PortGameTests.assertValueEqual(helper, String.valueOf(type), "stardewcraft:in_town", "tour trigger");
        var player = FakePlayerFactory.get(valley, new GameProfile(UUID.randomUUID(), "TourWalker"));
        // Bus stop, the town road, the hillside north of the road, and the square by the community center.
        double[][] spots = {{-62.5, 64, -42.5}, {-25.5, 64, -9.5}, {-25.5, 66, -30.5}, {50.5, 66, -40.5}};
        boolean[] expected = {false, true, true, true};
        for (int i = 0; i < spots.length; i++) {
            player.setPos(spots[i][0], spots[i][1], spots[i][2]);
            boolean fired = StardewCutsceneTriggers.test(type, tour.trigger().raw(), player).result().orElse(false);
            helper.assertTrue(fired == expected[i], "Tour trigger at " + java.util.Arrays.toString(spots[i]) + " was " + fired);
        }
        // Clint's forest arrival: the river edge of the gap (z 46) used to fall outside the paved lane.
        var forest = new ResourceLocation("stardewcraft", "forest_to_town");
        for (double z : new double[]{42.5, 46.5, 30.5}) {
            ForestTownArrival.reset(player);
            player.setPos(-45.5, 64, z);
            ForestTownArrival.sample(player);
            player.setPos(-38.5, 64, z);
            ForestTownArrival.sample(player);
            helper.assertTrue(StardewCutsceneTriggers.test(forest, new com.google.gson.JsonObject(), player)
                    .result().orElse(false), "Forest arrival missed at z " + z);
        }
        helper.succeed();
    }
}
