package com.stardew.craft.farm;

import com.stardew.craft.api.v1.internal.farm.StardewFarmLayoutRegistry;
import com.stardew.craft.entity.decor.CarpetEntity;
import com.stardew.craft.entity.decor.CarpetPlacementService;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.decor.BedDecorBlock;
import com.stardew.craft.block.utility.WallpaperBlock;
import com.stardew.craft.building.runtime.BuildingProtection;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.npc.runtime.NpcSupportTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Farm-local level-one interior below the valley's bedrock. The bedroom opens independently of its contents. */
public final class FarmhouseInterior {
    static final int FLOOR = -48;
    static final int OPEN = 2;
    private static final int BASE = 1, LEGACY_CLOSED = 3, CLOSED_WITH_ROOM = 4;
    public static final String KITCHEN = "farmhouse_alex_kitchen";
    public static final String ROOM = "farmhouse_alex_room";
    public static final String FROG_SPOT = "farmhouse_spouse_frog_spot";
    public static final String BEDSIDE = "farmhouse_bedside";
    public static final String BED = "farmhouse_alex_double_bed";

    static final java.util.List<String> FURNISHED_SPOUSES = java.util.List.of("alex", "elliott", "abigail", "penny", "leah", "haley", "maru", "sebastian", "harvey", "sam", "emily", "shane", "krobus");

    private static String resident(ServerLevel level, FarmInstance farm, java.util.UUID player) {
        if (player == null) return null;
        var friendships = NpcFriendshipDataManager.get(level);
        var npc = friendships.committedPartner(player);
        if (npc == null || !FURNISHED_SPOUSES.contains(npc) || !friendships.get(player,npc).isMarried()
                || !farm.equals(friendships.marriageFarm(level,player,npc))) return null;
        if ("sebastian".equals(npc) && com.stardew.craft.cutscene.server.EventSeenData.get(level).hasWorldState("sebastianFrog"))
            return "sebastian_frog";
        return npc;
    }

    private FarmhouseInterior() {}

    public static BlockPos origin(FarmInstance farm) {
        if (farm.mainHouse() != null) return farm.mainHouse().interiorOrigin();
        var door = FarmhousePlans.frontDoor(farm);
        return new BlockPos(door.getX() - 9, FLOOR, door.getZ() - 9);
    }

    static net.minecraft.world.level.block.Rotation rotation(FarmInstance farm) {
        return farm.westFacingHouse() ? net.minecraft.world.level.block.Rotation.CLOCKWISE_90 : net.minecraft.world.level.block.Rotation.NONE;
    }

    public static BlockPos position(FarmInstance farm, int x, int y, int z) {
        return position(farm,new BlockPos(x,y,z));
    }

    static BlockPos position(FarmInstance farm, BlockPos local) {
        return origin(farm).offset(local.rotate(rotation(farm)));
    }

    static BlockPos local(FarmInstance farm, BlockPos world) {
        var relative=world.subtract(origin(farm));
        return farm.westFacingHouse() ? relative.rotate(net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90) : relative;
    }

    public static FarmInstance alexHome(ServerLevel level) {
        var home = SpouseResidence.of(level,"alex");
        return home == null ? null : home.farm();
    }

    public static FarmInstance farmAt(ServerLevel level, BlockPos p) {
        var registry = FarmInstanceRegistry.get(level.getServer());
        var owner = registry.getOwnerAt(p);
        return owner == null ? null : registry.getFarm(owner);
    }

    public static boolean contains(FarmInstance farm, BlockPos p) {
        var local = local(farm,p);
        return local.getX() >= -15 && local.getX() < 62 && local.getZ() >= -20 && local.getZ() < 30
                && local.getY() >= -9 && local.getY() < 12;
    }

    public static boolean protects(ServerLevel level, BlockPos pos) {
        var buildings = com.stardew.craft.building.runtime.BuildingWorldData.peek(level.getServer());
        var cabin = buildings == null ? null : buildings.cabinRoomAt(pos);
        if (cabin != null) {
            var local = pos.subtract(cabin.origin());
            return FarmhouseFloorPlan.protects(level,null,local,cabin.tier(),cabin.flags(),level.getBlockState(pos))
                    || !cabin.spouseRoom().isEmpty() && FarmhouseFloorPlan.protectsWing(level,pos,local,cabin.spouseRoom());
        }
        if (pos.getY() < FLOOR-9 || pos.getY() > FLOOR+11) return false;
        var farm = farmAt(level,pos);
        if (farm == null || !contains(farm,pos)) return false;
        var data = FarmhouseUpgrades.get(level.getServer());
        var local = local(farm,pos);
        if (FarmhouseFloorPlan.protects(level,farm,local,data.layout(farm.getInstanceId()),data.renovations(farm.getInstanceId()),level.getBlockState(pos))) return true;
        return data.interior(farm.getInstanceId()) >= OPEN && FarmhouseFloorPlan.protectsWing(level,pos,local,data.installedRoom(farm.getInstanceId()));
    }

    public static boolean prepare(ServerLevel level, FarmInstance farm) {
        var data = FarmhouseUpgrades.get(level.getServer());
        var id = farm.getInstanceId();
        if (!prepareLayout(level,farm,data.tier(id))) return false;
        int tier = data.layout(id);
        if (data.finishedWindows(id) < tier && FarmhouseFloorPlan.finishStockWindows(level, farm, tier, data.renovations(id)))
            data.setFinishedWindows(id, tier);
        if (tier == 0) return true;
        int current = data.interior(id);
        
        var installed = data.installedRoom(id);
        var resident = resident(level,farm,farm.getOwnerUUID());
        var home = SpouseResidence.main(farm);
        boolean married = resident != null;
        if (married && current >= OPEN && !resident.equals(installed)) {
            if (!FarmhouseFloorPlan.changeSpouseRoom(level,farm,resident)) {
                // Keep a former resident's belongings accessible until their owner clears them.
                if (current != OPEN && thresholdClear(level,home,true)) {
                    setOpening(level,home,true);
                    data.setInterior(id,OPEN);
                }
                return true;
            }
        }
        if (married && current != OPEN) {
            if (!thresholdClear(level,home,true)) return false;
            if (current == BASE) {
                if (!FarmhouseFloorPlan.installSpouseRoom(level,farm,resident)) return false;
                data.setInstalledRoom(id,resident);
            }
            setOpening(level, home, true);
            data.setInterior(id, OPEN);
        } else if (!married && current == OPEN && FarmhouseFloorPlan.spouseRoomLoaded(level,farm)) {
            if (thresholdClear(level,home,false) && FarmhouseFloorPlan.spouseRoomClear(level,farm)) {
                setOpening(level, home, false);
                data.setInterior(id, CLOSED_WITH_ROOM);
            }
        } else if (!married && current == LEGACY_CLOSED && FarmhouseFloorPlan.spouseRoomLoaded(level,farm)) {
            if (FarmhouseFloorPlan.spouseRoomClear(level,farm)) data.setInterior(id,CLOSED_WITH_ROOM);
            else if (thresholdClear(level,home,true)) {
                setOpening(level,home,true);
                data.setInterior(id,OPEN);
            }
        }
        FarmhouseWalls.finish(level, farm, data.interior(id) >= OPEN && data.installedRoom(id).equals("alex"));
        return true;
    }

    static boolean prepareCabin(ServerLevel level, SpouseResidence address) {
        var buildings = com.stardew.craft.building.runtime.BuildingWorldData.get(level.getServer());
        var room = buildings.cabinRoom(address.id());
        if (room == null || room.tier() < 1) return false;
        var home = new SpouseResidence(address.farm(),address.building(),room);
        var next = resident(level,home.farm(),buildings.cabinResident(home.id()));
        if (next == null && !room.open() || room.open() && room.spouseRoom().equals(next)) return true;
        if (!FarmhouseFloorPlan.spouseRoomLoaded(level,home)) {
            var start = new net.minecraft.world.level.ChunkPos(home.position(28,1,0));
            var end = new net.minecraft.world.level.ChunkPos(home.position(35,4,8));
            FarmhouseRenovation.prepareSite(level,net.minecraft.world.level.ChunkPos.rangeClosed(start,end)
                    .collect(java.util.stream.Collectors.toSet()));
            return false;
        }
        if (next == null) {
            if (thresholdClear(level,home,false) && FarmhouseFloorPlan.spouseRoomClear(level,home)) {
                setOpening(level,home,false);
                buildings.setCabinSpouseRoom(home.id(),room.spouseRoom(),false);
            }
            return true;
        }
        if (!thresholdClear(level,home,true)) return false;
        if (room.spouseRoom().isEmpty()) {
            if (!FarmhouseFloorPlan.installSpouseRoom(level,home,next)) return false;
        } else if (!room.spouseRoom().equals(next) && !FarmhouseFloorPlan.changeSpouseRoom(level,home,next)) {
            if (!room.open()) {
                setOpening(level,home,true);
                buildings.setCabinSpouseRoom(home.id(),room.spouseRoom(),true);
            }
            return true;
        }
        setOpening(level,home,true);
        buildings.setCabinSpouseRoom(home.id(),next,true);
        return true;
    }

    static boolean prepareLayout(ServerLevel level, FarmInstance farm, int tier) {
        var data=FarmhouseUpgrades.get(level.getServer());
        var id=farm.getInstanceId();
        int before=data.layout(id);
        if (before >= 2) FarmhouseFloorPlan.updateLegacyCrib(level,farm,before);
        if (before >= 2) data.repairOldFixtures(level, farm, before);
        if (before>=tier) return true;
        if (!FarmhouseFloorPlan.apply(level,farm,before,tier,true)) return false;
        if (before < 0 && tier == 0) {
            var layout = farm.getFarmLayoutId();
            if (layout.equals(StardewFarmLayoutRegistry.builtinId(FarmType.WILDERNESS))) {
                // Source (1,5), just south of the two-cell dresser.
                placeStarterRug(level, position(farm, 8, 1, 3), ModBlocks.CARPET_5.get());
            } else if (layout.equals(StardewFarmLayoutRegistry.builtinId(FarmType.RIVERLAND))) {
                // Source (6,8), centered just inside the front door.
                placeStarterRug(level, position(farm, 9, 1, 6), ModBlocks.CARPET_7.get());
            } else if (layout.equals(StardewFarmLayoutRegistry.builtinId(FarmType.FOREST))) {
                // Source (6,5), aligned with the string lights on the north wall.
                placeStarterRug(level, position(farm, 12, 1, 5), ModBlocks.WOODCUT_RUG.get());
            }
        }
        data.setLayout(id,tier);
        return true;
    }

    private static void placeStarterRug(ServerLevel level, BlockPos anchor, net.minecraft.world.level.block.Block block) {
        var state = block.defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.NORTH);
        var rug = CarpetPlacementService.create(level, anchor, state);
        if (rug == null || !level.getEntitiesOfClass(CarpetEntity.class, rug.getBoundingBox()).isEmpty()) return;
        for (BlockPos cell : BlockPos.betweenClosed(anchor.west(), anchor.east().south())) {
            if (!level.isEmptyBlock(cell) || !level.getBlockState(cell.below()).isFaceSturdy(level, cell.below(), Direction.UP)) return;
        }
        level.addFreshEntity(rug);
    }

    private static boolean thresholdClear(ServerLevel level, SpouseResidence home, boolean opening) {
        for (var local : BlockPos.betweenClosed(new BlockPos(28,1,2),new BlockPos(28,3,6))) {
            var state = level.getBlockState(home.position(local));
            if (!state.isAir() && !(opening && state.getBlock() instanceof WallpaperBlock)) return false;
        }
        return true;
    }

    private static void setOpening(ServerLevel level, SpouseResidence home, boolean open) {
        BuildingProtection.internal(() -> {
            for (int y = 1; y <= 3; y++) {
                var jamb = level.getBlockState(home.position(28,y,1));
                for (int z = 2; z <= 6; z++)
                    level.setBlock(home.position(28,y,z),open ? Blocks.AIR.defaultBlockState() : jamb, Block.UPDATE_CLIENTS);
            }
        });
    }

    public static Vec3 target(ServerLevel level, FarmInstance farm, String point) {
        return targetAt(level,SpouseResidence.main(farm),point);
    }

    public static Vec3 targetAt(ServerLevel level, SpouseResidence home, String point) {

        if (KITCHEN.equals(point)) return Vec3.atBottomCenterOf(home.position(4,1,3));
        if (FROG_SPOT.equals(point)) {
            if (home.hasRescuedFrogHabitat(level)) return net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(31,1,5));
            return targetAt(level,home,ROOM);
        }
        if (ROOM.equals(point)) {
            boolean ready = !home.installed(level).isBlank() && (home.cabin() != null ? home.cabin().open()
                    : FarmhouseUpgrades.get(level.getServer()).interior(home.id()) == OPEN);
            return Vec3.atBottomCenterOf(ready ? home.position(32,1,2) : home.position(4,1,3));
        }
        // The commuter reserves the next doorway's chunk. Looking up an unloaded bed here
        // would synchronously generate its chunk from across the valley.
        if (home.cabin() == null && FarmhouseUpgrades.get(level.getServer()).interior(home.id()) == 0)
            return Vec3.atBottomCenterOf(home.position(9,1,8));
        var bed = bedAt(level,home);
        if (bed == null && (BEDSIDE.equals(point) || BED.equals(point))) {
            if (!level.hasChunkAt(home.position(32,1,2))) return net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(9,1,8));
            var room = targetAt(level,home,ROOM);
            return BlockPos.containing(room).equals(home.position(4,1,3))
                    ? Vec3.atBottomCenterOf(home.position(9,1,8)) : room;
        }
        return bed == null ? null : bed.approach();
    }

    public static NpcSupportTarget bed(ServerLevel level, FarmInstance farm) {
        return farm == null ? null : bedAt(level,SpouseResidence.main(farm));
    }

    public static NpcSupportTarget bedAt(ServerLevel level, SpouseResidence home) {
        if (home == null) return null;
        var ordered = FarmhouseBedLocations.forDoubleBeds(level).doubleBedOrder(level,home,false).iterator();
        while (ordered.hasNext()) {
            var root=ordered.next();
            if (!level.hasChunkAt(root)) return null;
            if (!FarmhouseBedLocations.isDoubleBedRoot(level,root)) continue;
            var state=level.getBlockState(root);
            var bed=(BedDecorBlock)state.getBlock();
            var facing=state.getValue(MapDecorStaticBlock.FACING);
            var first=bed.pillowCell(root,facing,false);
            var second=bed.pillowCell(root,facing,true);
            var body=second.relative(facing);
            if (!level.hasChunkAt(first) || !level.hasChunkAt(second) || !level.hasChunkAt(body)) return null;
            if (!ownsBedCell(level,root,first,bed,facing) || !ownsBedCell(level,root,second,bed,facing)
                    || !ownsBedCell(level,root,body,bed,facing)) continue;
            var side=Direction.getNearest(second.getX()-first.getX(),0,second.getZ()-first.getZ());
            var origin=bed.sleepPosition(level, second, level.getBlockState(second))
                    .relative(facing, 1).add(0, -BedDecorBlock.SLEEP_Y_OFFSET, 0);
            return new NpcSupportTarget(root,origin,net.minecraft.world.phys.Vec3.atBottomCenterOf(body.relative(side)),facing.toYRot(),facing.toYRot()+(side==facing.getClockWise() ? 90 : -90));
        }
        return null;
    }

    private static boolean ownsBedCell(ServerLevel level,BlockPos root,BlockPos pos,BedDecorBlock bed,Direction facing) {
        var part=level.getBlockState(pos);
        return part.is(bed) && part.getValue(MapDecorStaticBlock.FACING)==facing && root.equals(bed.findMainPos(level,pos,part));
    }

    /** An offline resident's saved bed also counts at overnight settlement. */
    public static boolean hasResidentSpouseBed(ServerLevel level, SpouseResidence home, boolean acceptsSingle) {
        if (FarmhouseBedLocations.forDoubleBeds(level).doubleBedOrder(level,home,true)
                .anyMatch(pos -> FarmhouseBedLocations.isDoubleBedRoot(level,pos))) return true;
        return acceptsSingle && floorLocations(level,home).anyMatch(pos -> {
            var state=level.getBlockState(pos);
            return state.getBlock() instanceof BedDecorBlock bed && !bed.isDoubleBed()
                    && !(bed instanceof com.stardew.craft.block.decor.ChildBedBlock)
                    && state.getValue(MapDecorStaticBlock.PART)==MapDecorStaticBlock.Part.MAIN;
        });
    }

    public static com.stardew.craft.interior.door.TownDoorDefinitions.Definition doorway(ServerPlayer player) {
        var level = player.serverLevel();
        var farm = farmAt(level, player.blockPosition());
        if (farm == null) return null;
        var outside = farm.farmhouseFrontDoor();
        if (outside == null) return null;
        var inside = position(farm,9,1,9);
        boolean nearInside = inside.closerToCenterThan(player.position(), 32);
        if (!nearInside && !outside.closerToCenterThan(player.position(), 32)) return null;
        var data = FarmhouseUpgrades.get(level.getServer());
        if (data.layout(farm.getInstanceId()) < 0 && !outside.closerToCenterThan(player.position(), 8)) return null;
        // An occupied construction site keeps the installed home and exit usable.
        if (!prepare(level, farm) && data.layout(farm.getInstanceId()) < 0) return null;
        return com.stardew.craft.interior.door.TownDoorDefinitions.farmhouse(farm.getSlotIndex(), outside, inside, farm.westFacingHouse());
    }

    public static boolean isCellar(ServerLevel level, BlockPos pos) {
        if (level.dimension() != com.stardew.craft.core.ModDimensions.STARDEW_VALLEY) return false;
        var farm = farmAt(level,pos);
        if (farm == null || !farm.isInitialized()) return false;
        var buildings = com.stardew.craft.building.runtime.BuildingWorldData.get(level.getServer());
        var cabin = buildings.cabinRoomAt(pos);
        if (cabin != null) {
            var local = pos.subtract(cabin.origin());
            return cabin.tier() == 3 && cellarFloor(level,local,3,cabin.flags());
        }
        var homes = FarmhouseUpgrades.get(level.getServer());
        if (homes.tier(farm.getInstanceId()) < 3) return false;
        var cell = local(farm,pos);
        if (cellarFloor(level,cell,homes.layout(farm.getInstanceId()),homes.renovations(farm.getInstanceId()))) return true;
        // Existing surface houses have a separate stone cellar under the original door.
        var door = FarmhousePlans.frontDoor(farm);
        var old = pos.subtract(door);
        return old.getY() == -13 && old.getX() > 4 && old.getX() < 20 && old.getZ() > -16 && old.getZ() < -1
                && level.getBlockState(pos.below()).is(Blocks.STONE_BRICKS)
                && level.getBlockState(door.offset(7,-13,-16)).is(Blocks.STRIPPED_SPRUCE_LOG)
                && level.getBlockState(door.offset(18,-13,-16)).is(Blocks.STRIPPED_SPRUCE_LOG);
    }

    private static boolean cellarFloor(ServerLevel level, BlockPos cell, int tier, int flags) {
        return cell.getY() == -8 && cell.getX() > 0 && cell.getX() < 20 && cell.getZ() > 18 && cell.getZ() < 29
                && FarmhouseFloorPlan.authoredSurface(level,cell.below(),tier,flags,true);
    }

    public static boolean inhabited(ServerLevel level, BlockPos pos) {
        if (level.dimension() != com.stardew.craft.core.ModDimensions.STARDEW_VALLEY) return false;
        var buildings = com.stardew.craft.building.runtime.BuildingWorldData.peek(level.getServer());
        var room = buildings == null ? null : buildings.cabinRoomAt(pos);
        if (room != null) {
            var at = pos.subtract(room.origin());
            return room.open() && inWing(at) || FarmhouseFloorPlan.overFloor(level,at,room.tier(),room.flags());
        }
        if (pos.getY()<FLOOR-9 || pos.getY()>FLOOR+11) return false;
        var farm=farmAt(level,pos);
        if (farm==null || !contains(farm,pos)) return false;
        var local=local(farm,pos);
        var data=FarmhouseUpgrades.get(level.getServer());
        if (inWing(local) && data.interior(farm.getInstanceId())==OPEN) return true;
        return FarmhouseFloorPlan.overFloor(level,local,data.layout(farm.getInstanceId()),data.renovations(farm.getInstanceId()));
    }

    private static boolean inWing(BlockPos local) {
        return local.getX()>=29 && local.getX()<35 && local.getZ()>0 && local.getZ()<8 && local.getY()>=1 && local.getY()<=4;
    }

    public static java.util.Optional<Vec3> wakeBesideBed(ServerPlayer player, ServerLevel level, BlockPos bed) {
        if (!inhabited(level,bed) || !isBed(level,bed)) return java.util.Optional.empty();
        return standingNear(player,level,bed);
    }

    private static java.util.Optional<Vec3> standingNear(ServerPlayer player, ServerLevel level, BlockPos anchor) {
        for (var p:BlockPos.withinManhattan(anchor,4,0,4)) {
            if (!level.getBlockState(p.below()).isFaceSturdy(level,p.below(),net.minecraft.core.Direction.UP)
                    || !level.getBlockState(p).isAir() || !inhabited(level,p)) continue;
            var feet=Vec3.atBottomCenterOf(p);
            var bounds=player.getDimensions(net.minecraft.world.entity.Pose.STANDING).makeBoundingBox(feet);
            if (level.noCollision(player,bounds)) return java.util.Optional.of(feet);
        }
        return java.util.Optional.empty();
    }

    public static java.util.stream.Stream<BlockPos> furnishedFloorLocations(ServerLevel level, SpouseResidence home) {
        return floorLocations(level,home).filter(level::hasChunkAt);
    }

    /** The installed main house, including its underground floors, occupies the farm's own room address. */
    public static boolean isFurnishedRoomFloor(ServerLevel level, FarmInstance farm, BlockPos feet) {
        if (!contains(farm, feet)) return false;
        var homes = FarmhouseUpgrades.get(level.getServer());
        int tier = homes.layout(farm.getInstanceId());
        if (tier < 0) return false;
        var local = local(farm, feet);
        if (local.getY() < 1) return false;
        if (local.getX() >= 29 && local.getX() <= 34 && local.getZ() >= 1 && local.getZ() <= 7 && local.getY() == 1
                && homes.interior(farm.getInstanceId()) == OPEN) return true;
        return FarmhouseFloorPlan.authoredSurface(level, local.below(), tier, homes.renovations(farm.getInstanceId()), true);
    }

    static java.util.stream.Stream<BlockPos> floorLocations(ServerLevel level, SpouseResidence home) {
        var homes = FarmhouseUpgrades.get(level.getServer());
        int tier = home.cabin() == null ? homes.layout(home.id()) : home.cabin().tier();
        int flags = home.cabin() == null ? homes.renovations(home.id()) : home.cabin().flags();
        var main = FarmhouseFloorPlan.surfaces(level,tier,flags).stream()
                .filter(cell -> FarmhouseFloorPlan.authoredSurface(level,cell,tier,flags,true))
                .map(cell -> home.position(cell.above()));
        if (home.cabin() == null ? homes.interior(home.id()) == OPEN : home.cabin().open()) {
            var spouseRoom = BlockPos.betweenClosedStream(new BlockPos(29,1,1),new BlockPos(34,1,7))
                    .map(cell -> home.position(cell));
            main = java.util.stream.Stream.concat(main,spouseRoom);
        }
        return main;
    }

    /** BirthingEvent returns to the adult double bed in this upgraded home, or its indoor entry. */
    public static java.util.Optional<Vec3> afterBirth(ServerPlayer player, ServerLevel level, SpouseResidence home) {
        // A reconnect can finish naming from another dimension. Include saved, unloaded rooms.
        return FarmhouseBedLocations.forDoubleBeds(level).doubleBedOrder(level,home,true).flatMap(pos -> {
            var state = level.getBlockState(pos);
            if (state.getBlock() instanceof com.stardew.craft.block.decor.BedDecorBlock bed && bed.isDoubleBed()
                    && state.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN) {
                var pillow = bed.sleepAnchor(level,pos,state);
                if (!pillow.equals(pos)) return wakeBesideBed(player,level,pillow).stream();
            }
            return java.util.stream.Stream.<Vec3>empty();
        }).findFirst().or(() -> standingNear(player,level,home.position(9,1,8)));
    }

    private static boolean isBed(ServerLevel level, BlockPos pos) {
        return com.stardew.craft.block.decor.BedDecorBlock.isPlayerBed(level.getBlockState(pos));
    }

    public static java.util.Optional<Vec3> homeWake(ServerPlayer player, ServerLevel level, FarmInstance farm,
                                                    java.util.Optional<BlockPos> lastBed) {
        if (farm == null) return java.util.Optional.empty();
        if (!farm.getOwnerUUID().equals(player.getUUID())) {
            var buildings = com.stardew.craft.building.runtime.BuildingWorldData.get(level.getServer());
            var cabin = buildings.cabinFor(farm.getInstanceId(),player.getUUID());
            if (cabin != null) {
                var room = CabinRoom.prepare(level,buildings,cabin,farm);
                if (room == null) return java.util.Optional.empty();
                var previous = lastBed.filter(room.bounds()::contains).flatMap(p -> wakeBesideBed(player,level,p));
                if (previous.isPresent()) return previous;
                // Honour a bed rearranged by the resident. Skip blocked sides just as in the main farmhouse.
                var standard = room.tier() == 0 ? room.origin().offset(15,1,6) : room.origin().offset(20,1,2);
                var usual = wakeBesideBed(player,level,standard);
                if (usual.isPresent()) return usual;
                for (var pos : BlockPos.betweenClosed(room.bounds().min(), room.bounds().maxInclusive())) {
                    if (!isBed(level,pos)) continue;
                    var wake = wakeBesideBed(player,level,pos);
                    if (wake.isPresent()) return wake;
                }
                return java.util.Optional.of(Vec3.atBottomCenterOf(farm.festivalReturnPoint(level,player.getUUID())));
            }
        }
        if (farm.farmhouseFrontDoor() == null) return java.util.Optional.empty();
        var byLast=lastBed.filter(farm::contains).flatMap(p -> wakeBesideBed(player,level,p));
        if (byLast.isPresent()) return byLast;
        // An explicitly chosen bed elsewhere on this farm (e.g. a farmhand cabin) still wins.
        if (lastBed.filter(farm::contains).filter(p -> isBed(level,p)).isPresent()) return java.util.Optional.empty();
        if (!prepare(level,farm)) return java.util.Optional.empty();
        
        int tier=FarmhouseUpgrades.get(level.getServer()).tier(farm.getInstanceId());
        var usual=tier==0 ? position(farm,15,1,6) : position(farm,20,1,2);
        if (isBed(level,usual)) return wakeBesideBed(player,level,usual);
        return furnishedFloorLocations(level,SpouseResidence.main(farm)).filter(p -> isBed(level,p))
                .flatMap(p -> wakeBesideBed(player,level,p).stream()).findFirst();
    }

    /** A resident can recover furniture from a formerly playable surface house through its physical doorway. */
    public static boolean walkIntoOldShell(ServerPlayer player, BlockPos outside) {
        if (!player.isShiftKeyDown()) return false;
        var farm=farmAt(player.serverLevel(),outside);
        return farm!=null && farm.isFarmer(player.getUUID()) && outside.equals(farm.farmhouseFrontDoor());
    }

    public static boolean canEnter(ServerPlayer player, BlockPos outside) {
        var farm = farmAt(player.serverLevel(), outside);
        return farm != null && outside.equals(farm.farmhouseFrontDoor())
                && FarmPermissionManager.get().canVisit(FarmInstanceRegistry.get(player.server).getOwnerAt(outside), player.getUUID());
    }
}
