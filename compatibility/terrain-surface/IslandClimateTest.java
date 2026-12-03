package com.stardew.craft.client.model.terrain;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.gingerisland.IslandClimate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IslandClimateTest {
    @Test void coastalSandStaysSummerAcrossCalendarChanges() {
        BlockPos westPath = new BlockPos(162, 59, 1881);
        BlockPos town = new BlockPos(57, 69, -3);
        for (int season = 0; season < 4; season++) {
            assertEquals(IslandClimate.SUMMER, TerrainSeasonTextures.sandTextureSet(season, ModDimensions.STARDEW_VALLEY, westPath));
            assertEquals(season, TerrainSeasonTextures.sandTextureSet(season, ModDimensions.STARDEW_VALLEY, town));
            assertEquals(season, TerrainSeasonTextures.sandTextureSet(season, Level.OVERWORLD, westPath));
        }
    }

    @Test void undergroundRoomsDoNotChangeSurfaceClimateBeyondTheCoast() {
        assertTrue(IslandClimate.contains(ModDimensions.STARDEW_VALLEY, new BlockPos(112, -11, 1712)));
        assertFalse(IslandClimate.contains(ModDimensions.STARDEW_VALLEY, new BlockPos(112, 60, 1712)));
        assertFalse(IslandClimate.contains(ModDimensions.STARDEW_VALLEY, new BlockPos(63, 60, 1880)));
    }
}
