package com.stardew.craft.farm;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.utility.FarmhouseGridballWall;
import com.stardew.craft.block.utility.WallpaperBlock;
import com.stardew.craft.building.runtime.BuildingProtection;
import com.stardew.craft.core.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Level-one WallIDs, projected onto the four high walls of the authored interior. */
public final class FarmhouseWalls {
    private FarmhouseWalls() {}

    private enum Area { LIVING_ROOM, HALLWAY_BEDROOM, BEDROOM, UPPER_ROOM, NURSERY, NURSERY_HALL, DINING, CORNER, EXTENDED, ATTIC, CUBBY, SOUTHERN, CELLAR }

    private static Area area(BlockPos pos) {
        int x = pos.getX(), z = pos.getZ();
        if (pos.getY() < 1 || pos.getY() > 4 || x < 0 || x > 28 || z < 0 || z > 8) return null;
        if (z == 8 && x >= 8 && x <= 10) return null;
        if (x == 17 || x == 18) {
            if (z == 7) return Area.HALLWAY_BEDROOM;
            if (z == 5 || z == 6) return null;
        } else if (z != 0 && z != 8 && x != 0 && x != 28) return null;
        return x < 18 ? Area.LIVING_ROOM : Area.BEDROOM;
    }

    private static Area area(BlockPos local, int tier) {
        if (tier < 0) return null;
        if (tier == 0) return local.getX() >= 6 && local.getX() <= 17 && local.getZ() >= 0 && local.getZ() <= 8
                && local.getY() >= 1 && local.getY() <= 4 ? Area.BEDROOM : null;
        if (tier >= 2 && local.getZ() < 0 && local.getZ() >= -10 && local.getX() >= 16 && local.getX() < 39) {
            if (local.getZ() > -4) return Area.NURSERY_HALL;
            return local.getX() <= 26 ? Area.UPPER_ROOM : Area.NURSERY;
        }
        return area(local);
    }

    // Called only after the template confirms that this cell belongs to an installed room.
    private static Area surfaceArea(BlockPos pos, int tier, boolean floor) {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        if (x < 0) return Area.DINING;
        if (x >= 49 && z < 0) return Area.EXTENDED;
        if (x >= 39 && z < 0) return Area.CORNER;
        if (z < -10 || z == -10 && y >= 6) return Area.ATTIC;
        if (z > 8 && x >= 18 && y >= -3) return Area.SOUTHERN;
        if (z > 8 && x >= 11 && y >= 0) return Area.CUBBY;
        if (y < 0) return Area.CELLAR;
        if (z < 0) return z > -4 ? Area.NURSERY_HALL : x <= 26 ? Area.UPPER_ROOM : Area.NURSERY;
        if (!floor) {
            var wall = area(pos, tier);
            if (wall != null) return wall;
        }
        return tier == 0 || x >= 18 ? Area.BEDROOM : Area.LIVING_ROOM;
    }

    private static int segment(int y) {
        return y == 1 ? 0 : y == 4 ? 2 : 1;
    }

    static String starter(FarmType type) {
        return switch (type) {
            case STANDARD -> "0";
            case RIVERLAND -> "11";
            case FOREST -> "92";
            case HILLTOP -> "12";
            case WILDERNESS -> "95";
            case FOUR_CORNERS -> "65";
            case BEACH -> "106";
            case MEADOWLANDS -> "41";
        };
    }

    static void finish(ServerLevel level, FarmInstance farm, boolean hasRoom) {
        var data = FarmhouseUpgrades.get(level.getServer());
        int before = data.finishedWalls(farm.getInstanceId());
        int after = hasRoom ? 3 : 1;
        if (before >= after) return;
        var stock = ModBlocks.getWallpaperStyleBlock("0").get();
        BuildingProtection.internal(() -> {
            if (before == 0) {
                var style = ModBlocks.getWallpaperStyleBlock(starter(farm.getFarmType())).get();
                for (var pos : BlockPos.betweenClosed(BlockPos.ZERO.above(), new BlockPos(28,4,8))) {
                    var target = FarmhouseInterior.position(farm,pos);
                    if (area(pos) == null || !level.getBlockState(target).is(stock)) continue;
                    level.setBlock(target, style.defaultBlockState().setValue(WallpaperBlock.SEGMENT, segment(pos.getY())), Block.UPDATE_CLIENTS);
                }
            }
            if (!hasRoom) return;
            for (var local : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(6,0,8))) {
                var floor = FarmhouseInterior.position(farm,local.east(29));
                if (level.getBlockState(floor).is(Blocks.GREEN_WOOL))
                    level.setBlock(floor, ModBlocks.FARMHOUSE_TRAINING_TURF.get().defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            // Only the original prototype perimeter is eligible. Furniture and custom wall blocks survive.
            for (var pos : BlockPos.betweenClosed(new BlockPos(0,1,0), new BlockPos(6,4,8))) {
                int x = pos.getX(), y = pos.getY(), z = pos.getZ();
                if (z != 0 && z != 8 && x != 6) continue;
                var target = FarmhouseInterior.position(farm,pos.east(29));
                var old = level.getBlockState(target);
                boolean prototype = y == 1 ? old.is(Blocks.STRIPPED_OAK_WOOD)
                        : old.is(stock) && old.getValue(WallpaperBlock.SEGMENT) == (y - 1) % 3;
                if (!prototype && !old.is(ModBlocks.FARMHOUSE_GRIDBALL_WALL.get())) continue;
                int col = Math.floorMod(z == 0 ? x : x == 6 ? 5 + z : 19 - x, 6);
                int motif = (y % 2 == 0 ? 0b010100 : 0b101001) >> col & 1;
                int finish = y == 1 ? 4 : y == 2 ? 2 + motif : motif;
                if (z == 0 && (x == 0 || x == 5)) {
                    int border = x == 0 ? 5 : 8;
                    finish = border + (y == 1 ? 2 : y == 2 ? 1 : 0);
                }
                level.setBlock(target, ModBlocks.FARMHOUSE_GRIDBALL_WALL.get().defaultBlockState()
                        .setValue(FarmhouseGridballWall.FINISH, finish), Block.UPDATE_CLIENTS);
            }
        });
        data.setFinishedWalls(farm.getInstanceId(), after);
    }

    public static boolean atInteriorHeight(net.minecraft.world.level.Level level, BlockPos pos) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY
                && pos.getY() >= FarmhouseInterior.FLOOR - 9 && pos.getY() < -12
                && FarmInstanceAllocator.getSlotIndexAt(pos) >= 0;
    }

    public static boolean isAuthoredWall(ServerLevel level, BlockPos pos) {
        if (!atInteriorHeight(level, pos) || !(level.getBlockState(pos).getBlock() instanceof WallpaperBlock)) return false;
        var farm = FarmhouseInterior.farmAt(level,pos);
        if (farm == null) return false;
        var homes = FarmhouseUpgrades.get(level.getServer());
        var room = com.stardew.craft.building.runtime.BuildingWorldData.get(level.getServer()).cabinRoomAt(pos);
        if (room != null) return FarmhouseFloorPlan.authoredSurface(level,pos.subtract(room.origin()),room.tier(),room.flags(),false);
        return FarmhouseFloorPlan.authoredSurface(level, FarmhouseInterior.local(farm,pos), homes.layout(farm.getInstanceId()),
                homes.renovations(farm.getInstanceId()), false);
    }

    /** Null leaves the normal decoration tool in charge outside authored wall areas. */
    public static Integer redecorate(ServerPlayer player, BlockPos pos, String styleId) {
        return redecorate(player, pos, styleId, false);
    }

    public static Integer redecorate(ServerPlayer player, BlockPos pos, String styleId, boolean floor) {
        var level = player.serverLevel();
        if (!atInteriorHeight(level, pos)) return null;
        var farm = FarmhouseInterior.farmAt(level, pos);
        if (farm == null) return null;
        var buildings = com.stardew.craft.building.runtime.BuildingWorldData.get(player.server);
        var hutch = buildings.hutchAt(pos);
        if (hutch != null && floor) return hutch.refinish(player, pos, styleId);
        var cabin = buildings.cabinRoomAt(pos);
        if (cabin == null && !FarmhouseInterior.contains(farm,pos)) return null;
        var homes = FarmhouseUpgrades.get(player.server);
        int tier = cabin == null ? homes.layout(farm.getInstanceId()) : cabin.tier();
        int flags = cabin == null ? homes.renovations(farm.getInstanceId()) : cabin.flags();
        var local = cabin == null ? FarmhouseInterior.local(farm,pos) : pos.subtract(cabin.origin());
        if (!FarmhouseFloorPlan.authoredSurface(level, local, tier, flags, floor)) return null;
        if (cabin != null) {
            var own = buildings.cabinFor(farm.getInstanceId(),player.getUUID());
            if (own == null || !cabin.equals(buildings.cabinRoom(own.id()))) return 0;
        } else if (!FarmPermissionManager.get().canModify(FarmInstanceRegistry.get(player.server).getOwnerAt(pos),player.getUUID())) return 0;
        var area = surfaceArea(local, tier, floor);
        return finishArea(level,farm,cabin,tier,flags,area,floor,styleId,false);
    }

    /** FarmHouse.decoratePennyRoom changes the owner's Bedroom WallID and FloorID together. */
    public static boolean finishPennyBedroom(ServerLevel level, SpouseResidence home, String wallpaper, String flooring) {
        var homes = FarmhouseUpgrades.get(level.getServer());
        var cabin = home.cabin();
        int tier = cabin == null ? homes.layout(home.id()) : cabin.tier();
        int flags = cabin == null ? homes.renovations(home.id()) : cabin.flags();
        if (tier < 1 || FarmhouseFloorPlan.surfaces(level,tier,flags).isEmpty()) return false;
        finishArea(level,home.farm(),cabin,tier,flags,Area.BEDROOM,false,wallpaper,true);
        finishArea(level,home.farm(),cabin,tier,flags,Area.BEDROOM,true,flooring,true);
        return true;
    }

    static boolean finishFloorAt(ServerLevel level, SpouseResidence home, BlockPos localFeet, String style) {
        var homes = FarmhouseUpgrades.get(level.getServer());
        var cabin = home.cabin();
        int tier = cabin == null ? homes.layout(home.id()) : cabin.tier();
        int flags = cabin == null ? homes.renovations(home.id()) : cabin.flags();
        var floor = localFeet.below();
        if (!FarmhouseFloorPlan.authoredSurface(level, floor, tier, flags, true)) return false;
        finishArea(level, home.farm(), cabin, tier, flags, surfaceArea(floor, tier, true), true, style, true);
        return true;
    }

    private static int finishArea(ServerLevel level, FarmInstance farm, CabinRoom cabin, int tier, int flags,
                                  Area area, boolean floor, String styleId, boolean rememberEvenIfUnchanged) {
        int count = 0;
        for (var cell : FarmhouseFloorPlan.surfaces(level, tier, flags)) {
            if (!FarmhouseFloorPlan.authoredSurface(level, cell, tier, flags, floor) || surfaceArea(cell,tier,floor) != area) continue;
            var world = cabin == null ? FarmhouseInterior.position(farm,cell) : cabin.origin().offset(cell);
            if (applyStyle(level,world,floor,styleId)) count++;
        }
        if (count > 0 || rememberEvenIfUnchanged) {
            if (cabin == null) FarmhouseUpgrades.get(level.getServer()).rememberFinish(farm.getInstanceId(),key(area,floor),styleId);
            else com.stardew.craft.building.runtime.BuildingWorldData.get(level.getServer()).rememberCabinDecoration(cabin,key(area,floor),styleId);
        }
        return count;
    }

    private static String key(Area area, boolean floor) {
        return (floor ? "Floor_" : "Wall_") + area.name();
    }

    static void restore(ServerLevel level, FarmInstance farm, CabinRoom cabin, BlockPos pos, int tier, int flags) {
        var local = cabin == null ? FarmhouseInterior.local(farm,pos) : pos.subtract(cabin.origin());
        boolean floor = FarmhouseFloorPlan.authoredSurface(level,local,tier,flags,true);
        if (!floor && !FarmhouseFloorPlan.authoredSurface(level,local,tier,flags,false)) return;
        var homes = FarmhouseUpgrades.get(level.getServer());
        String key = key(surfaceArea(local,tier,floor),floor);
        String style = cabin == null ? homes.finish(farm.getInstanceId(),key)
                : com.stardew.craft.building.runtime.BuildingWorldData.get(level.getServer()).cabinDecoration(cabin,key);
        if (!style.isEmpty()) applyStyle(level,pos,floor,style);
    }

    private static boolean applyStyle(ServerLevel level, BlockPos pos, boolean floor, String style) {
        if (floor) {
            if (level.getBlockEntity(pos) instanceof com.stardew.craft.blockentity.DecorBlockEntity decor
                    && style.equals(decor.getStyleId())) return false;
            return com.stardew.craft.deco.DecorationService.applyFlooring(level,pos,style);
        }
        var current = level.getBlockState(pos);
        if (!(current.getBlock() instanceof WallpaperBlock)) return false;
        var target = ModBlocks.getWallpaperStyleBlock(style).get().defaultBlockState()
                .setValue(WallpaperBlock.SEGMENT, current.getValue(WallpaperBlock.SEGMENT));
        if (current == target) return false;
        BuildingProtection.internal(() -> level.setBlock(pos, target, Block.UPDATE_CLIENTS));
        return level.getBlockState(pos) == target;
    }
}
