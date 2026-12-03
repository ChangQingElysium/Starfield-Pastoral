package com.stardew.craft.client;

import com.stardew.craft.client.hud.StardewTimeHud;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.gingerisland.IslandClimate;
import com.stardew.craft.interior.InteriorRegionRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Shared seasonal condition for NPC geometry and dialogue portraits. */
public final class NpcSeasonalAppearance {
    private NpcSeasonalAppearance() {}

    public static boolean wearsClinicUniform(String npcId, Level level, BlockPos position) {
        return "maru".equals(npcId) && ModDimensions.STARDEW_VALLEY.equals(level.dimension())
                && "clinic".equals(InteriorRegionRegistry.fixedInteriorIdAt(position));
    }

    public static boolean isWinter(Level level, BlockPos position) {
        return ModDimensions.STARDEW_VALLEY.equals(level.dimension())
                && StardewTimeHud.isTimeSynced()
                && IslandClimate.seasonAt(level, position,
                        StardewTimeHud.getClientTimeCache().getCurrentSeason()) == 3;
    }
}
