package com.stardew.craft.event;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.cutscene.server.SamConcert;
import com.stardew.craft.gingerisland.IslandInstanceSlots;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_world_scope")
@PrefixGameTestTemplate(false)
public final class StardewWorldScopeGameTests {
    /** The island and caldera got their own dimensions; Stardew HUD, clock, sleep and combat must follow them there. */
    @GameTest(templateNamespace = "stardewcraft_grandpa_shrine", template = "empty")
    public static void islandIsStardewWorld(GameTestHelper h) {
        h.assertTrue(ModDimensions.GINGER_ISLAND.equals(IslandInstanceSlots.DIMENSION), "Island key drifted from the instance slots");
        for (var dim : java.util.List.of(ModDimensions.STARDEW_VALLEY, ModMiningDimensions.STARDEW_MINING,
                ModDimensions.GINGER_ISLAND, ModDimensions.GINGER_CALDERA, ModDimensions.LEGACY_CALDERA,
                ModDimensions.LEGACY_WILLY_DOCKS)) {
            h.assertTrue(ModDimensions.isStardewWorld(dim), dim.location() + " fell back to vanilla rules");
        }
        for (var dim : java.util.List.of(Level.OVERWORLD, Level.NETHER, Level.END, SamConcert.VENUE)) {
            h.assertFalse(ModDimensions.isStardewWorld(dim), dim.location() + " was treated as a Stardew world");
        }
        h.assertTrue(StardewMobSpawnEvents.blocksSpawn(ModDimensions.GINGER_ISLAND, MobSpawnType.NATURAL),
                "Vanilla mobs can still spawn naturally on the island");
        h.assertFalse(StardewMobSpawnEvents.blocksSpawn(ModDimensions.GINGER_ISLAND, MobSpawnType.MOB_SUMMONED),
                "Summoned island monsters were blocked");
        h.assertTrue(WeatherSyncEvents.syncsWeather(ModDimensions.GINGER_ISLAND), "Island forecast is not synced in the instance");
        h.assertFalse(WeatherSyncEvents.syncsWeather(ModMiningDimensions.STARDEW_MINING), "The mines received surface weather");
        h.succeed();
    }
}
