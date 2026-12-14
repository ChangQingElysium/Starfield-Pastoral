package com.stardew.craft.gingerisland;

import com.stardew.craft.core.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** SeasonOverride=Summer in Data/LocationContexts. Includes the authored island and its coastal chunks. */
public final class IslandClimate {
    public static final int SUMMER = 1;

    public static boolean contains(ResourceKey<Level> dimension, BlockPos pos) {
        if (dimension == IslandInstanceSlots.DIMENSION || ModDimensions.isCaldera(dimension)) return true;
        if (!ModDimensions.STARDEW_VALLEY.equals(dimension) || pos == null) return false;
        // The complete above-water survey of r.0.3 spans x 64..308 and z 1769..1938.
        // Include the shore around the outermost islands, and the volcano rooms stacked below.
        boolean coast = pos.getX() >= 64 && pos.getX() < 320 && pos.getZ() >= 1760 && pos.getZ() < 1952;
        return coast || pos.getY() < 0 && (VolcanoPassages.inside(pos, VolcanoPassages.ZERO) || VolcanoFloorRooms.at(pos) != null);
    }

    public static boolean indoorRoom(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        if (level.dimension() != ModDimensions.STARDEW_VALLEY && level.dimension() != IslandInstanceSlots.DIMENSION
                || !contains(level.dimension(),pos)) return false;
        // Farm instances are offset copies of the authored island; the room table is authored.
        var at = pos.subtract(IslandInstanceSlots.translation(level, pos));
        return HutFirstParrot.ROOM.contains(at.getCenter()) || VolcanoPassages.inside(at, VolcanoPassages.ZERO) || VolcanoFloorRooms.at(at) != null
                || IslandFarmhouse.indoors(at) || GourmandIslandRoom.indoors(at) || FieldOffice.indoors(at)
                || CaptainRoom.indoors(at) || ProfessorCave.indoors(at) || WestCrystalCave.inside(level,pos)
                || SoutheastBeachPassage.insideCove(at);
    }

    /** Outdoor location of the built island, where saves may have generic overworld biomes. */
    public static String authoredCoast(Level level, BlockPos pos) {
        if (pos == null) return "";
        if (level.dimension() == IslandInstanceSlots.DIMENSION) pos = IslandInstanceSlots.local(pos);
        else if (level.dimension() != ModDimensions.STARDEW_VALLEY) return "";
        return authoredCoast(pos);
    }

    static String authoredCoast(BlockPos pos) {
        if (!contains(ModDimensions.STARDEW_VALLEY,pos) || pos.getY()<56 || pos.getY()>80) return "";
        if (SoutheastBeachPassage.onSoutheastShore(pos)) return "IslandSouthEast";
        if (IslandMusicScene.inEastJungle(pos)) return "IslandEast";
        if (NorthExcavation.panWater(pos) || NorthExcavation.onPanBank(pos) || NorthDigSiteBridge.locked(pos.getCenter())
                || NorthTurtlePassage.obstructed(pos.getCenter())) return "IslandNorth";
        if (WestTurtlePassage.lockedFootprint(pos.getCenter())) return "IslandWest";
        if (pos.getX()>=158 && pos.getX()<=206 && pos.getZ()>=1875 && pos.getZ()<=1933) return "IslandSouth";
        return "";
    }

    public static int seasonAt(Level level, BlockPos pos, int calendarSeason) {
        return contains(level.dimension(), pos) ? SUMMER : calendarSeason;
    }

    private IslandClimate() {}
}
