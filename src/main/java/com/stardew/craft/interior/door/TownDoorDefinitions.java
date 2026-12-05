package com.stardew.craft.interior.door;

import com.stardew.craft.gingerisland.QiWalnutRoom;
import com.stardew.craft.interior.PamHouse;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Authored town doorway pairs read from pregen map version 19. */
public final class TownDoorDefinitions {
    private static final int ENTER_NORTH = -1;
    private static final int EXIT_SOUTH = 1;

    public record LegacyArea(BlockPos base, int height, int xSize, int zSize, String targetId) {
        public LegacyArea {
            base = base.immutable();
        }
    }

    public record Definition(int id, String name, List<BlockPos> outsideDoors, List<BlockPos> insideDoors,
                             LegacyArea outsideLegacy, LegacyArea insideLegacy) {
        public Definition {
            outsideDoors = outsideDoors.stream().map(BlockPos::immutable).toList();
            insideDoors = insideDoors.stream().map(BlockPos::immutable).toList();
        }

        public Definition translated(BlockPos by) {
            return new Definition(id, name, outsideDoors.stream().map(p -> p.offset(by)).toList(),
                    insideDoors.stream().map(p -> p.offset(by)).toList(),
                    translate(outsideLegacy, by), translate(insideLegacy, by));
        }

        private static LegacyArea translate(LegacyArea area, BlockPos by) {
            return new LegacyArea(area.base.offset(by), area.height, area.xSize, area.zSize, area.targetId);
        }

        public Direction buildingFacing() { return Direction.byName(name.substring(name.lastIndexOf('_') + 1)); }

        public String enterTarget() { return outsideLegacy.targetId(); }
        public String exitTarget() { return insideLegacy.targetId(); }

        public boolean containsDoor(BlockPos pos) {
            BlockPos lower = pos.below();
            return outsideDoors.contains(pos) || outsideDoors.contains(lower)
                    || insideDoors.contains(pos) || insideDoors.contains(lower);
        }

        public boolean isOutsideDoor(BlockPos pos) {
            return outsideDoors.contains(pos) || outsideDoors.contains(pos.below());
        }

        /** Approximation used before chunks load; runtime replaces it with the actual open aperture. */
        public DoorConnection authoredConnection() {
            if (id == NIGHT_MARKET_SUBMARINE) return new DoorConnection(center(outsideDoors), center(insideDoors), 1, ENTER_NORTH, EXIT_SOUTH);
            if (isGreenhouse(id)) {
                Direction facing = Direction.byName(name.substring("greenhouse_".length()));
                return new DoorConnection(center(outsideDoors), center(insideDoors), width(1),
                        -facing.getAxisDirection().getStep(), -1, 2, facing.getAxis() == Direction.Axis.X,
                        Math.floorMod(1 - facing.get2DDataValue(), 4));
            }
            if (isCabin(id) || isHutch(id)) {
                var facing = buildingFacing();
                return new DoorConnection(center(outsideDoors), center(insideDoors), width(1),
                        -facing.getAxisDirection().getStep(), 1, 2, facing.getAxis() == Direction.Axis.X,
                        Math.floorMod(-facing.get2DDataValue(), 4));
            }
            if (name.equals("main_farmhouse_west"))
                return new DoorConnection(center(outsideDoors),center(insideDoors),width(1),1,-1,2,true);
            int leaves = Math.min(outsideDoors.size(), insideDoors.size());
            return new DoorConnection(center(outsideDoors), center(insideDoors), width(leaves),
                    ENTER_NORTH, EXIT_SOUTH);
        }
    }

    public static final int MERMAID_BOAT = 25;
    public static final int NIGHT_MARKET_SUBMARINE = 26;

    public static final List<Definition> ALL = List.of(
            pair(1, "pierre_house", row(27, 65, -8, 2), row(20, 36, -10, 2),
                    area(27, 65, -8, 2, 1, "pierre_house_enter"), area(20, 36, -11, 3, 3, "pierre_house_exit")),
            pair(2, "museum", row(124, 64, 41, 1), row(112, 38, 48, 1),
                    area(124, 64, 42, 2, 1, "museum_enter"), area(111, 38, 47, 3, 3, "museum_exit")),
            pair(3, "blacksmith", row(108, 64, 28, 1), row(107, 46, 32, 1),
                    area(108, 64, 29, 2, 1, "blacksmith_enter"), area(106, 46, 31, 3, 3, "blacksmith_exit")),
            pair(4, "saloon", row(29, 66, 13, 2), row(26, 36, 20, 2),
                    area(29, 66, 14, 2, 2, "saloon_enter"), area(25, 36, 19, 3, 3, "saloon_exit")),
            pair(5, "mayor_house", row(50, 66, 33, 2), row(54, 50, 31, 2),
                    area(50, 66, 34, 2, 2, "mayor_house_enter"), area(53, 50, 30, 3, 3, "mayor_house_exit")),
            pair(6, "clinic", row(13, 65, -9, 1), row(9, 43, -9, 1),
                    area(13, 65, -8, 2, 1, "clinic_enter"), area(8, 43, -10, 3, 3, "clinic_exit")),
            pair(7, "1_river_road", row(48, 64, 0, 1), row(48, 22, 6, 1),
                    area(48, 64, 1, 2, 1, "1_river_road_enter"), area(47, 22, 5, 3, 3, "1_river_road_exit")),
            pair(8, "carpenter_shop", row(28, 81, -115, 2), row(29, 51, -115, 2),
                    area(28, 81, -114, 2, 2, "carpenter_shop_enter"), area(29, 51, -116, 3, 3, "carpenter_shop_exit")),
            pair(9, "1_willow_lane", row(-29, 65, 39, 2), row(-29, 38, 45, 2),
                    area(-29, 65, 39, 2, 2, "1_willow_lane_enter"), area(-29, 38, 44, 3, 3, "1_willow_lane_exit")),
            pair(10, "2_willow_lane", row(-11, 64, 38, 2), row(-10, 24, 42, 2),
                    area(-11, 64, 39, 2, 2, "2_willow_lane_enter"), area(-11, 24, 41, 3, 3, "2_willow_lane_exit")),
            pair(11, "marnie_ranch", row(-92, 64, 20, 2), row(-87, 34, 27, 2),
                    area(-92, 64, 21, 2, 2, "marnie_ranch_enter"), area(-87, 34, 26, 3, 3, "marnie_ranch_exit")),
            pair(12, "leah_cottage", row(-83, 64, 51, 2), row(-83, 38, 53, 2),
                    area(-83, 64, 52, 2, 2, "leah_cottage_enter"), area(-84, 38, 52, 3, 3, "leah_cottage_exit")),
            pair(13, "fish_shop", row(64, 60, 149, 2), row(65, 31, 149, 2),
                    area(64, 60, 150, 2, 2, "fish_shop_enter"), area(64, 31, 148, 3, 3, "fish_shop_exit")),
            pair(14, "elliott_cabin", row(80, 60, 100, 2), row(75, 45, 104, 2),
                    area(80, 60, 101, 2, 2, "elliott_cabin_enter"), area(74, 45, 103, 3, 3, "elliott_cabin_exit")),
            pair(15, "wizard_tower", row(-179, 69, 49, 1), row(-178, 34, 65, 1),
                    area(-179, 69, 50, 2, 1, "wizard_tower_enter"), area(-179, 34, 64, 3, 3, "wizard_tower_exit")),
            pair(16, "oasis", row(-251, 64, -143, 1), row(-252, 30, -145, 1),
                    area(-251, 64, -142, 2, 1, "oasis_enter"), area(-253, 30, -146, 3, 3, "oasis_exit")),
            pair(17, "joja_mart", row(108, 65, -17, 2), row(108, 45, -16, 2),
                    area(108, 65, -17, 2, 2, "joja_mart_enter"), area(108, 45, -17, 3, 2, "joja_mart_exit")),
            pair(18, "trailer", row(72, 65, 8, 2), row(71, 35, 6, 2),
                    area(72, 64, 9, 2, 2, "trailer_enter"), area(71, 35, 5, 3, 3, "trailer_exit")),
            pair(19, "adventurer_guild", row(106, 81, -143, 1), row(106, 60, -141, 1),
                    area(106, 81, -142, 2, 1, "adventurer_guild_enter"),
                    area(105, 60, -142, 3, 3, "adventurer_guild_exit")),
            pair(20, "island_farmhouse", row(133,61,1879,1), row(133,36,1877,1),
                    area(133,61,1879,0,0,"island_farmhouse_enter"), area(133,36,1877,0,0,"island_farmhouse_exit")),
            pair(21, "leo_treehouse", row(226,75,1825,1), row(229,48,1828,1),
                    area(226,75,1825,0,0,"leo_treehouse_enter"), area(229,48,1828,0,0,"leo_treehouse_exit")),
            pair(22, "leo_mountain_home", row(35,85,-156,1), row(35,71,-158,1),
                    area(35,85,-156,0,0,"leo_mountain_enter"), area(35,71,-158,0,0,"leo_mountain_exit")),
            pair(23, "qi_walnut_room", List.of(QiWalnutRoom.OUTSIDE_DOOR), List.of(QiWalnutRoom.INSIDE_DOOR),
                    area(83,60,1872,0,0,QiWalnutRoom.ENTER), area(83,53,1872,0,0,"qi_walnut_room_exit")),
            pair(24, "witch_hut", row(51, 48, -244, 1), row(51, 40, -242, 1),
                    area(51, 48, -243, 2, 1, "witch_hut_enter"), area(51, 40, -242, 2, 1, "witch_hut_exit")),
            pair(MERMAID_BOAT, "night_market_mermaid_boat", row(105,60,147,1), row(105,50,148,1),
                    area(105,60,148,2,1,"night_market_mermaid_show"), area(105,50,148,0,0,"night_market_mermaid_exit")),
            pair(NIGHT_MARKET_SUBMARINE, "night_market_submarine", row(26,60,157,1), row(28,44,163,1),
                    area(26,60,158,2,1,"night_market_submarine_enter"), area(28,44,162,2,1,"night_market_submarine_exit"))
    );

    static final Definition PAM_HOUSE = pair(18, "trailer", row(72, 64, 8, 2),
            List.of(PamHouse.INSIDE_DOOR, PamHouse.INSIDE_DOOR.east()),
            area(72, 64, 9, 2, 2, "trailer_enter"), area(77, 23, 4, 0, 0, "trailer_exit"));

    private static final int FARMHOUSE_FIRST = 1_000_000;

    private static final int GREENHOUSE_FIRST = 1 << 29;

    private static final int HUTCH_FIRST = 1 << 30;

    public static boolean isGreenhouse(int id) { return id >= GREENHOUSE_FIRST && id < HUTCH_FIRST; }

    public static boolean isHutch(int id) { return id >= HUTCH_FIRST; }

    public static boolean isFarmDoor(int id) { return isFarmhouse(id) || isGreenhouse(id) || isHutch(id); }

    public static Definition hutch(int slot, BlockPos outside, BlockPos inside, Direction facing) {
        return pair(HUTCH_FIRST + slot, "hutch_" + facing.getName(), List.of(outside), List.of(inside),
                new LegacyArea(outside, 0, 0, 0, "hutch_enter"), new LegacyArea(inside, 0, 0, 0, "hutch_exit"));
    }

    public static boolean usesRemoteView(int id) { return isCabin(id) || isGreenhouse(id) || isHutch(id); }

    public static Definition greenhouse(int slot, BlockPos outside, BlockPos inside, Direction facing) {
        return pair(GREENHOUSE_FIRST + slot, "greenhouse_" + facing.getName(), List.of(outside), List.of(inside),
                new LegacyArea(outside, 0, 0, 0, "greenhouse_enter"), new LegacyArea(inside, 0, 0, 0, "greenhouse_exit"));
    }

    public static boolean isFarmhouse(int id) {
        return id >= FARMHOUSE_FIRST && id < GREENHOUSE_FIRST || isCabin(id);
    }

    public static Definition farmhouse(int slot, BlockPos outside, BlockPos inside) {
        return farmhouse(slot,outside,inside,false);
    }

    public static Definition farmhouse(int slot, BlockPos outside, BlockPos inside, boolean westFacing) {
        return pair(FARMHOUSE_FIRST + slot, westFacing ? "main_farmhouse_west" : "main_farmhouse", List.of(outside), List.of(inside),
                new LegacyArea(outside, 0, 0, 0, "farmhouse_enter"),
                new LegacyArea(inside, 0, 0, 0, "farmhouse_exit"));
    }

    public static boolean isCabin(int id) { return id < 0; }

    public static Definition cabin(int slot, BlockPos outside, BlockPos inside, Direction facing) {
        return pair(-1-slot, "cabin_" + facing.getName(), List.of(outside), List.of(inside),
                new LegacyArea(outside, 0, 0, 0, "cabin_enter"), new LegacyArea(inside, 0, 0, 0, "cabin_exit"));
    }

    public static Definition forConnection(int id, DoorConnection connection) {
        if (isGreenhouse(id)) return greenhouse(id - GREENHOUSE_FIRST, BlockPos.containing(connection.outside()).below(),
                BlockPos.containing(connection.inside()).below(), Direction.from2DDataValue(Math.floorMod(1 - connection.turns(), 4)));
        if (isHutch(id)) return hutch(id - HUTCH_FIRST, BlockPos.containing(connection.outside()).below(),
                BlockPos.containing(connection.inside()).below(), Direction.from2DDataValue((4-connection.turns()) % 4));
        if (isCabin(id)) return cabin(-1-id, BlockPos.containing(connection.outside()).below(),
                BlockPos.containing(connection.inside()).below(), Direction.from2DDataValue((4-connection.turns()) % 4));
        if (isFarmhouse(id)) return farmhouse(id - FARMHOUSE_FIRST,
                BlockPos.containing(connection.outside()).below(), BlockPos.containing(connection.inside()).below(), connection.eastWest());
        if (isPamHouseConnection(id, connection)) {
            return PAM_HOUSE;
        }
        return ALL.stream().filter(candidate -> candidate.id() == id).findFirst().orElse(null);
    }

    public static boolean isPamHouseConnection(int id, DoorConnection connection) {
        return id == PAM_HOUSE.id() && connection.inside().equals(PAM_HOUSE.authoredConnection().inside());
    }

    // Mine, sewer, instanced farm/CC interiors, and non-door travel remain legacy too.

    private TownDoorDefinitions() {}

    public static boolean replacesLegacy(ResourceKey<Level> dimension, String targetId) {
        if (!"stardewcraft:stardew_valley".equals(dimension.location().toString())) return false;
        String normalized = targetId.startsWith("sdv_portal_target:")
                ? targetId.substring("sdv_portal_target:".length()) : targetId;
        return ALL.stream().anyMatch(pair -> pair.enterTarget().equals(normalized) || pair.exitTarget().equals(normalized));
    }

    private static Definition pair(int id, String name, List<BlockPos> outside, List<BlockPos> inside,
                                   LegacyArea outsideLegacy, LegacyArea insideLegacy) {
        return new Definition(id, name, outside, inside, outsideLegacy, insideLegacy);
    }

    private static LegacyArea area(int x, int y, int z, int height, int xSize, String target) {
        return new LegacyArea(new BlockPos(x, y, z), height, xSize, 1, target);
    }

    private static List<BlockPos> row(int x, int y, int z, int count) {
        return java.util.stream.IntStream.range(0, count).mapToObj(dx -> new BlockPos(x + dx, y, z)).toList();
    }

    private static Vec3 center(List<BlockPos> doors) {
        BlockPos first = com.stardew.craft.port.PortJava.getFirst(doors);
        BlockPos last = com.stardew.craft.port.PortJava.getLast(doors);
        return new Vec3((first.getX() + last.getX() + 1) * .5, first.getY() + 1, first.getZ() + .5);
    }

    private static double width(int leaves) {
        return leaves == 1 ? 13.0 / 16.0 : leaves - 6.0 / 16.0;
    }
}
