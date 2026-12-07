package com.stardew.craft.building.runtime;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.interior.door.DoorConnection;
import com.stardew.craft.interior.door.TownDoorNetwork;
import com.stardew.craft.interior.door.TownDoorRuntime;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundForgetLevelChunkPacket;
import com.stardew.craft.farm.FarmhouseInterior;
import com.stardew.craft.interior.door.TownDoorDefinitions;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import com.stardew.craft.api.v1.building.StardewBuildingBuilders;
import com.stardew.craft.core.ModGameRules;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.building.BuildingBlueprintRegistry;
import com.stardew.craft.building.BuildingCatalogService;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;
import com.stardew.craft.farm.CabinRoom;
import com.stardew.craft.farm.FarmhouseUpgrades;
import com.stardew.craft.farm.FarmhouseRenovation;
import com.stardew.craft.farm.FarmhouseWalls;

@GameTestHolder("stardewcraft_buildings")
@PrefixGameTestTemplate(false)
public final class BuildingBlueprintItemGameTests {
    private BuildingBlueprintItemGameTests() {}

    @GameTest(timeoutTicks = 2400, templateNamespace = "stardewcraft_buildings", template = "empty")
    public static void distantCabinsStreamBothWaysPerPlayer(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var a = distantCabinViewer(h,level,"CabinViewOne",Direction.SOUTH,false);
        var b = distantCabinViewer(h,level,"CabinViewTwo",Direction.EAST,true);
        var far = java.util.List.of(a,b);
        h.startSequence().thenWaitUntil(() -> {
            for (var viewer : far)
                h.assertTrue(viewer.door()!=null && viewer.received(viewer.remoteChunk()),"Receive the actual remote chunk before walking through: "
                        + viewer.player().position()+" tracked="+com.stardew.craft.interior.door.CabinDoorViews.contains(viewer.player(), viewer.remoteChunk())+" centers="
                        +com.stardew.craft.interior.door.CabinDoorViews.centers(viewer.player())+" door="+viewer.door()
                        +" packets="+viewer.packets().size()+" room="+viewer.remoteChunk()+" available="+
                        (level.getChunkSource().getChunkNow(viewer.remoteChunk().x, viewer.remoteChunk().z)!=null));
        }).thenExecute(() -> {
            for (var viewer : far) viewer.click(viewer.startingInside());
        }).thenWaitUntil(() -> {
            for (var viewer : far)
                h.assertTrue(viewer.door().open() && viewer.door().enter() && viewer.door().exit() && viewer.received(viewer.localChunk()),"Open both doors with both views loaded");
        }).thenExecute(() -> {
            h.assertTrue(!a.received(b.outerChunk()) && !a.received(b.innerChunk())
                    && !b.received(a.innerChunk()) && !b.received(a.outerChunk()),"Two concurrent doorway views never send the other farm's chunks");
            h.assertTrue(a.receivedBlock(a.inside().above(4), Blocks.BLUE_WOOL),
                    "Outside receives the actual cabin interior at " + a.inside() + "; current block " + level.getBlockState(a.inside().above(4)));
            h.assertTrue(b.receivedBlock(b.exteriorMarker(), Blocks.GOLD_BLOCK),
                    "Inside receives the actual farm exterior at " + b.exteriorMarker() + "; current block " + level.getBlockState(b.exteriorMarker()));
            for (var viewer : far) {
                boolean entering = !viewer.startingInside();
                var target = viewer.door().connection().destination(entering);
                viewer.cross(entering,1);
                h.assertTrue(viewer.player().position().distanceToSqr(target)<9,"Cross in the direction used on this connection");
            }
        }).thenWaitUntil(() -> {
            for (var viewer : far)
                h.assertTrue(com.stardew.craft.interior.door.CabinDoorViews.contains(viewer.player(), viewer.localChunk()) && !viewer.forgot(viewer.localChunk()),
                        "The reverse view stays present without forgetting the old side during crossing");
        }).thenExecute(() -> {
            for (var viewer : far) {
                // Close and reopen from the opposite side to exercise both directions on both clients.
                boolean entering = viewer.startingInside();
                viewer.stepBack(entering);
                viewer.click(!entering);
                h.assertTrue(!viewer.door().open(),"Closing either side closes the linked doorway");
                viewer.click(!entering);
                h.assertTrue(viewer.door().open(),"Open again from the opposite side");
                var target = viewer.door().connection().destination(entering);
                viewer.cross(entering,2);
                h.assertTrue(viewer.player().position().distanceToSqr(target)<9,"Return through the rotated portal");
                viewer.stepBack(!entering);
                viewer.click(entering);
                viewer.player().setPos(target.add(0,0,27));
                level.getChunkSource().move(viewer.player());
            }
        }).thenWaitUntil(() -> {
            for (var viewer : far)
                h.assertTrue(viewer.forgot(viewer.remoteChunk()),"Discard remote data after leaving the closed door");
        }).thenExecute(() -> {
            for (var viewer : far) level.removePlayerImmediately(viewer.player(),net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            com.stardew.craft.StardewCraft.LOGGER.info("[CABIN-DISTANT-VIEW] Passed concurrent far chunk streams, both crossings and closing cleanup");
        }).thenSucceed();
    }

    @GameTest(timeoutTicks = 2400, templateNamespace = "stardewcraft_buildings", template = "empty")
    public static void housingDoorsKeepTwoFarmersOnSafeFloor(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var cabin = distantCabinViewer(h, level, "CabinDoorSafety", Direction.EAST, false);
        var registry = FarmInstanceRegistry.get(level.getServer());
        var farm = registry.getFarm(cabin.player().getUUID());
        var farmer = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "MainDoorSafety"));
        h.assertTrue(registry.addMember(farm.getOwnerUUID(), farmer.getUUID()), "Both connections belong to the same farm");
        var outer = farm.getOrigin().offset(199, 26, 88);
        farm.bindMainHouse(new MainFarmhouse(farm.getInstanceId(), outer, outer.offset(-9, 0, -9).atY(-48)));
        BuildingProtection.internal(() -> {
            for (var pos : BlockPos.betweenClosed(outer.offset(-1, -1, -1), outer.offset(1, -1, 3)))
                level.setBlock(pos, Blocks.OAK_PLANKS.defaultBlockState(), 2);
            var leaf = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
            int doorFlags = net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE;
            level.setBlock(outer, leaf.setValue(DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER), doorFlags);
            level.setBlock(outer.above(), leaf.setValue(DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), doorFlags);
        });
        h.assertTrue(level.getBlockState(outer).is(Blocks.OAK_DOOR) && level.getBlockState(outer.above()).is(Blocks.OAK_DOOR),
                "Main fixture has a two-part physical door");
        h.assertTrue(FarmhouseInterior.prepare(level, farm), "Install the main house's starter room");
        var inner = FarmhouseInterior.position(farm, 9, 1, 9);
        var definition = TownDoorDefinitions.farmhouse(farm.getSlotIndex(), outer, inner);
        var main = new DistantCabinViewer(farmer, outer, outer, inner, definition.id(), false, captureDoorPackets(farmer));
        farmer.setPos(Vec3.atBottomCenterOf(outer.south()));
        level.addNewPlayer(farmer);
        var homes = java.util.List.of(main, cabin);

        h.startSequence().thenWaitUntil(() -> {
            for (var home : homes)
                h.assertTrue(home.door() != null && home.received(home.innerChunk()), "Expected the indoor chunk and door state for "
                        + home.player().getGameProfile().getName() + " at " + home.player().position() + ", room " + home.innerChunk()
                        + ", door " + home.door() + ", outer block " + level.getBlockState(home.outside()));
        }).thenExecute(() -> {
            for (var home : homes) home.click(false);
        }).thenWaitUntil(() -> {
            for (var home : homes) h.assertTrue(home.door().open(), "Both house doors are open");
        }).thenExecute(() -> {
            for (var home : homes) {
                var link = home.door().connection();
                home.rejectMissingLanding(h, true, 1);
                home.cross(true, 2, home.door().revision(), .26, home == cabin);
                home.assertAck(h, 2, true);
                if (home == cabin) home.confirmCorrection();
                h.assertTrue(home.player().position().distanceToSqr(link.inside()) < 4, "Both farmers can enter after the floor is restored");
            }
        }).thenExecute(() -> {
            for (var home : homes) {
                var link = home.door().connection();
                home.rejectMissingLanding(h, false, 3);
                home.cross(false, 4, home.door().revision() - 1, .26, false);
                home.assertAck(h, 4, false);
                home.assertCorrection(h, false);
                // A vanilla walk can arrive without a corresponding crossing payload.
                Vec3 moved = home.threshold(false).add(link.direction(false).scale(1.12));
                home.player().connection.resetPosition();
                home.player().connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(moved.x, moved.y, moved.z, false));
                h.assertTrue(link.distance(home.player().position(), false) < -.5, "A vanilla packet walked past the indoor threshold");
            }
        }).thenWaitUntil(() -> {
            for (var home : homes)
                h.assertTrue(home.door().connection().distance(home.player().position(), false) >= .7, "Server catches a missed crossing on both connections");
        }).thenExecute(() -> {
            for (var home : homes) {
                home.assertCorrection(h, false);
                home.cross(false, 5, home.door().revision(), .26, false);
                home.assertAck(h, 5, true);
                h.assertTrue(home.player().position().distanceToSqr(home.door().connection().outside()) < 4, "Both farmers can exit after recovery");
                level.removePlayerImmediately(home.player(), net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            }
            com.stardew.craft.StardewCraft.LOGGER.info("[HOUSING-DOORS] Two farmers passed ingress, egress, missing floor, rejected crossing, and missed packet");
        }).thenSucceed();
    }

    private static DistantCabinViewer distantCabinViewer(GameTestHelper h, ServerLevel level, String name, Direction facing, boolean startingInside) {
        var server = level.getServer();
        var registry = FarmInstanceRegistry.get(server);
        var player = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),name));
        var farm = registry.createFarm(player.getUUID(),name,name,FarmType.STANDARD);
        farm.markInitialized();
        var data = BuildingWorldData.get(server);
        var ground = farm.getFarmBoundsMin().offset(32,0,32).atY(farm.getOrigin().getY());
        prepareCabinGround(level,ground,facing);
        var permit = UUID.randomUUID();
        data.recordPurchase(permit,farm.getInstanceId(),true,UtilityBuildings.CABIN);
        finishExistingCabin(h,level,farm,ground,facing,player,permit);
        var house = com.stardew.craft.port.PortJava.getFirst(data.cabins(farm.getInstanceId()));
        var room = new CabinRoom(data.nextCabinSlot(),ground.offset(144,0,115).atY(-48));
        data.registerCabinRoom(house.id(),room);
        h.assertTrue(CabinRoom.prepare(level,data,house,farm)!=null,"Prepare a distant furnished room");
        var outer = CabinRoom.outside(house);
        var exteriorMarker = outer.atY(house.claim().maxExclusive().getY());
        BuildingProtection.internal(() -> {
            level.setBlockAndUpdate(room.door().above(4),Blocks.BLUE_WOOL.defaultBlockState());
            level.setBlockAndUpdate(exteriorMarker,Blocks.GOLD_BLOCK.defaultBlockState());
        });
        // The normal projection repair can run before the remote chunk is sent.
        BuildingPlacementService.reconcileCompleted(level, house);
        h.assertTrue(level.getBlockState(exteriorMarker).is(Blocks.GOLD_BLOCK),"The exterior marker survives cabin projection repair");
        var packets = captureDoorPackets(player);
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf((startingInside ? room.door().north().north() : outer.relative(facing))));
        level.addNewPlayer(player);
        h.assertTrue(!com.stardew.craft.interior.door.CabinDoorViews.contains(player, new ChunkPos(startingInside ? outer : room.door())),
                "Test room starts beyond the client's normal chunk watch");
        return new DistantCabinViewer(player,outer,exteriorMarker,room.door(),-1-room.slot(),startingInside,packets);
    }

    private static java.util.List<net.minecraft.network.protocol.Packet<?>> captureDoorPackets(ServerPlayer player) {
        var packets = new java.util.ArrayList<net.minecraft.network.protocol.Packet<?>>();
        player.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(player.server,
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND),player) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) {
                if (packet instanceof net.minecraft.network.protocol.game.ClientboundBundlePacket bundle)
                    bundle.subPackets().forEach(packets::add);
                else packets.add(packet);
            }
        };
        return packets;
    }

    private record DistantCabinViewer(ServerPlayer player, BlockPos outside, BlockPos exteriorMarker, BlockPos inside, int id, boolean startingInside,
                                     java.util.List<net.minecraft.network.protocol.Packet<?>> packets) {
        ChunkPos innerChunk() { return new ChunkPos(inside); }
        ChunkPos outerChunk() { return new ChunkPos(outside); }
        ChunkPos localChunk() { return startingInside ? innerChunk() : outerChunk(); }
        ChunkPos remoteChunk() { return startingInside ? outerChunk() : innerChunk(); }
        boolean received(ChunkPos target) {
            return packets.stream().anyMatch(p -> p instanceof ClientboundLevelChunkWithLightPacket chunk
                    && chunk.getX()==target.x && chunk.getZ()==target.z);
        }
        boolean receivedBlock(BlockPos pos, net.minecraft.world.level.block.Block expected) {
            var target = new ChunkPos(pos);
            for (var packet : com.stardew.craft.port.PortJava.reversed(packets)) {
                if (!(packet instanceof ClientboundLevelChunkWithLightPacket chunk)
                        || chunk.getX()!=target.x || chunk.getZ()!=target.z) continue;
                var copy = new net.minecraft.world.level.chunk.LevelChunk(player.serverLevel(),target);
                var data = chunk.getChunkData();
                copy.replaceWithPacketData(data.getReadBuffer(),data.getHeightmaps(),sink -> {});
                return copy.getBlockState(pos).is(expected);
            }
            return false;
        }
        boolean forgot(ChunkPos target) {
            return packets.stream().anyMatch(p -> p instanceof ClientboundForgetLevelChunkPacket drop && new ChunkPos(drop.getX(), drop.getZ()).equals(target));
        }
        TownDoorNetwork.DoorState door() {
            for (var packet : com.stardew.craft.port.PortJava.reversed(packets)) {
                if (com.stardew.craft.port.net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket.unwrap(packet) instanceof com.stardew.craft.port.net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket msg
                        && msg.payload() instanceof TownDoorNetwork.State state)
                    return state.doors().stream().filter(d -> d.id()==id).findFirst().orElse(null);
            }
            return null;
        }
        void click(boolean fromInside) {
            var pos = fromInside ? inside : outside;
            var hit = new net.minecraft.world.phys.BlockHitResult(pos.getCenter(),Direction.NORTH,pos,false);
            net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
                    new net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock(player,InteractionHand.MAIN_HAND,pos,hit));
        }
        void stepBack(boolean entering) {
            var link = door().connection();
            player.setPos(link.origin(entering).subtract(0,link.halfHeight(),0).subtract(link.direction(entering).scale(1.5)));
        }
        void cross(boolean entering, int seq) {
            cross(entering, seq, door().revision(), .26, false);
        }
        Vec3 threshold(boolean entering) {
            var link = door().connection();
            return link.origin(entering).subtract(0, link.halfHeight(), 0);
        }
        void cross(boolean entering, int seq, int revision, double distance, boolean needsPositionSync) {
            DoorConnection link = door().connection();
            Vec3 at = threshold(entering);
            Vec3 before = at.subtract(link.direction(entering).scale(.26));
            Vec3 after = at.add(link.direction(entering).scale(distance));
            player.setPos(after);
            TownDoorRuntime.cross(player, new TownDoorNetwork.Cross(seq, id, revision, entering, before, after, needsPositionSync));
        }
        void rejectMissingLanding(GameTestHelper h, boolean entering, int sequence) {
            var level = player.serverLevel();
            var link = door().connection();
            var floor = BlockPos.containing(threshold(!entering).subtract(link.direction(!entering))).below();
            var subfloor = floor.below();
            var original = level.getBlockState(floor);
            var originalBelow = level.getBlockState(subfloor);
            h.assertTrue(!original.isAir(), "The unmodified doorway has a landing floor at " + floor);
            BuildingProtection.internal(() -> {
                level.setBlock(floor, Blocks.AIR.defaultBlockState(), 2);
                level.setBlock(subfloor, Blocks.AIR.defaultBlockState(), 2);
            });
            try {
                h.assertTrue(level.isEmptyBlock(floor) && level.isEmptyBlock(subfloor), "The test removed support under the landing");
                cross(entering, sequence, door().revision(), 1, true);
                assertAck(h, sequence, false);
                assertCorrection(h, entering);
            } finally {
                BuildingProtection.internal(() -> {
                    level.setBlock(subfloor, originalBelow, 2);
                    level.setBlock(floor, original, 2);
                });
            }
        }
        void assertCorrection(GameTestHelper h, boolean entering) {
            Vec3 safe = player.position();
            h.assertTrue(door().connection().distance(safe, entering) >= .7 && Math.abs(safe.y - threshold(entering).y) <= 1.01,
                    "Correction stays on the source side");
            var feet = player.getBoundingBox();
            var sole = new net.minecraft.world.phys.AABB(feet.minX, feet.minY - .05, feet.minZ, feet.maxX, feet.minY, feet.maxZ);
            h.assertTrue(player.level().getBlockCollisions(player, sole).iterator().hasNext(),
                    "Corrected player actually stands on a collision surface");
            var packet = confirmCorrection();
            h.assertTrue(safe.distanceToSqr(packet.getX(), packet.getY(), packet.getZ()) < .0001,
                    "The connection receives the safe server position");
        }
        void assertAck(GameTestHelper h, int sequence, boolean accepted) {
            h.assertTrue(packets.stream().anyMatch(packet ->
                            com.stardew.craft.port.net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket.unwrap(packet)
                                    instanceof com.stardew.craft.port.net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket message
                            && message.payload() instanceof TownDoorNetwork.Ack ack
                            && ack.sequence() == sequence && ack.accepted() == accepted),
                    player.getGameProfile().getName() + " receives a crossing result of " + accepted + " for " + sequence
                            + ", now at " + player.position());
        }
        ClientboundPlayerPositionPacket confirmCorrection() {
            var packet = com.stardew.craft.port.PortJava.reversed(packets).stream().filter(ClientboundPlayerPositionPacket.class::isInstance)
                    .map(ClientboundPlayerPositionPacket.class::cast).findFirst().orElseThrow();
            player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(packet.getId()));
            return packet;
        }
    }

    @GameTest(timeoutTicks = 1200, templateNamespace = "stardewcraft_buildings", template = "empty")
    public static void vacantCabinsFollowFarmhandLocation(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var valley = server.getLevel(ModDimensions.STARDEW_VALLEY);
        var owner = FakePlayerFactory.get(valley,new GameProfile(UUID.randomUUID(),"VacantCabinOwner"));
        var farms = FarmInstanceRegistry.get(server);
        var data = BuildingWorldData.get(server);
        var farm = farms.createFarm(owner.getUUID(),"Owner","Cabin assignment",FarmType.STANDARD);
        farm.markInitialized();
        var ground = farm.getFarmBoundsMin().offset(20,0,20).atY(farm.getOrigin().getY());
        for (int i=0;i<3;i++) {
            prepareCabinGround(valley,ground,Direction.SOUTH);
            var permit = UUID.randomUUID();
            data.recordPurchase(permit,farm.getInstanceId(),true,UtilityBuildings.CABIN);
            finishExistingCabin(h,valley,farm,ground,Direction.SOUTH,owner,permit);
            ground = ground.east(16);
        }
        var cabins = data.cabins(farm.getInstanceId());
        var first = CabinRoom.prepare(valley,data,com.stardew.craft.port.PortJava.getFirst(cabins),farm);
        var second = CabinRoom.prepare(valley,data,cabins.get(1),farm);
        var third = CabinRoom.prepare(valley,data,com.stardew.craft.port.PortJava.getLast(cabins),farm);

        var visiting = FakePlayerFactory.get(valley,new GameProfile(UUID.randomUUID(),"InsideVacantCabin"));
        var visitingData = com.stardew.craft.player.PlayerDataManager.getPlayerData(visiting);
        visitingData.setLastSleepPoint(first.origin().offset(10,1,5),ModDimensions.STARDEW_VALLEY);
        visiting.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(third.door().north()));
        valley.addNewPlayer(visiting);
        try {
            h.assertTrue(farms.addMember(owner.getUUID(),visiting.getUUID()),"Join while standing in the third cabin");
            h.assertTrue(data.cabinFor(farm.getInstanceId(),visiting.getUUID()).id().equals(com.stardew.craft.port.PortJava.getLast(cabins).id()),
                    "Current room wins over the first cabin and saved bed");
        } finally {
            valley.removePlayerImmediately(visiting,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
        }

        var sleeper = UUID.randomUUID();
        var players = com.stardew.craft.player.PlayerDataManager.get();
        var legacy = players.getOrCreateData(sleeper).toNBT(valley.registryAccess());
        legacy.putLong("LastSleepPoint",second.origin().offset(10,1,5).asLong());
        players.savePlayerData(sleeper,com.stardew.craft.player.PlayerStardewData.fromNBT(legacy,sleeper,valley.registryAccess()));
        h.assertTrue(farms.addMember(owner.getUUID(),sleeper)
                && data.cabinFor(farm.getInstanceId(),sleeper).id().equals(cabins.get(1).id()),"An offline member claims the cabin containing their legacy sleep point");
        h.assertTrue(farms.removeMember(owner.getUUID(),sleeper),"Vacate the second cabin");

        var miner = UUID.randomUUID();
        var minerData = players.getOrCreateData(miner);
        minerData.setLastSleepPoint(second.origin().offset(10,1,5),com.stardew.craft.core.ModMiningDimensions.STARDEW_MINING);
        players.savePlayerData(miner,com.stardew.craft.player.PlayerStardewData.fromNBT(
                minerData.toNBT(valley.registryAccess()),miner,valley.registryAccess()));
        h.assertTrue(farms.addMember(owner.getUUID(),miner)
                && data.cabinFor(farm.getInstanceId(),miner).id().equals(com.stardew.craft.port.PortJava.getFirst(cabins).id()),
                "Same coordinates in another dimension fall back to the first available house");
        h.assertTrue(farms.removeMember(owner.getUUID(),miner),"Make the first cabin available again");
        var visitorToOccupied = UUID.randomUUID();
        players.getOrCreateData(visitorToOccupied).setLastSleepPoint(third.door().north(),ModDimensions.STARDEW_VALLEY);
        h.assertTrue(farms.addMember(owner.getUUID(),visitorToOccupied)
                && data.cabinFor(farm.getInstanceId(),visitorToOccupied).id().equals(com.stardew.craft.port.PortJava.getFirst(cabins).id()),
                "A returning sleeper cannot claim another resident's home");
        var snapshot = BuildingWorldData.load(data.save(new CompoundTag()),valley.registryAccess());
        snapshot.assignCabins(farm,server);
        h.assertTrue(snapshot.cabinFor(farm.getInstanceId(),visiting.getUUID()).id().equals(com.stardew.craft.port.PortJava.getLast(cabins).id()),
                "Saved residence stays assigned after the resident leaves and the farm reloads");
        com.stardew.craft.StardewCraft.LOGGER.info("[CABIN-ASSIGNMENT] Current room, offline legacy bed, dimension, occupied room and saved resident passed");
        h.succeed();
    }

    @GameTest(timeoutTicks = 1200, templateNamespace = "stardewcraft_buildings", template = "empty")
    public static void sevenCabinStylesShareHouseholdSlots(GameTestHelper h) {
        var facings = java.util.List.of(Direction.SOUTH,Direction.EAST,Direction.NORTH,Direction.WEST);
        for (int i=0;i<UtilityBuildings.CABIN_STYLES.size();i++)
            verifyAuthoredCabin(h,UtilityBuildings.CABIN_STYLES.get(i),facings.get(i%4));
    }

    private static void verifyAuthoredCabin(GameTestHelper h, String style, Direction facing) {
        var server = h.getLevel().getServer();
        var level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        var farms = FarmInstanceRegistry.get(server);
        var owner = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"StylesOwner"));
        var helper = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"StylesResident"));
        var farm = farms.createFarm(owner.getUUID(),"Owner","Cabin exterior test",FarmType.STANDARD);
        farms.addMember(owner.getUUID(),helper.getUUID());
        farm.markInitialized();
        var data = BuildingWorldData.get(server);
        var robin = StardewBuildingBuilders.ROBIN;
        var offers = BuildingBlueprintRegistry.availableFor(owner,robin).stream()
                .filter(b -> UtilityBuildings.authoredCabin(b.id())).toList();
        h.assertTrue(offers.size()==7 && BuildingBlueprintRegistry.availableFor(helper,robin).stream()
                .noneMatch(b -> UtilityBuildings.isCabin(b.id())), "Seven owner-only styles at the counter: "+offers.size());
        var family = offers.stream().filter(bp -> bp.id().getPath().equals("cabin_"+style)).findFirst().orElseThrow().id();
        UUID order = UUID.randomUUID();
        PlayerStardewDataAPI.setMoney(owner,100);
        h.assertTrue(BuildingCatalogService.open(owner,robin),"Open Robin's counter");
        BuildingPurchaseService.openChoices(owner,BuildingBlueprintRegistry.revision(),family,order);
        h.assertTrue(data.permits(order,farm.getInstanceId(),family) && PlayerStardewDataAPI.getMoney(owner)==0,
                "Purchase "+style+" for 100g");
        var ground = farm.getFarmBoundsMin().offset(32,0,32).atY(farm.getOrigin().getY());
        var bounds = PrefabDefinitions.transform(PrefabDefinitions.get(family).reservation(),ground,PrefabDefinitions.rotation(facing));
        for (var pos : BlockPos.betweenClosed(bounds.min().offset(-3,-1,-3),bounds.maxInclusive().offset(3,0,3))) {
            level.getChunkAt(pos);
            level.setBlock(pos,pos.getY()<=ground.getY()?Blocks.DIRT.defaultBlockState():Blocks.AIR.defaultBlockState(),2);
        }
        var held = owner.getMainHandItem();
        h.assertTrue(held.is(PrefabDefinitions.blueprintItem(family)) && order.equals(BuildingBlueprintItem.permit(held)),"Hold the selected paid blueprint");
        held.getItem().inventoryTick(held,level,owner,0,true);
        var local = PrefabDefinitions.get(family).reservation();
        var corner = ground.offset(PrefabDefinitions.rotateCell(new BlockPos(local.min().getX(),0,local.maxInclusive().getZ()),PrefabDefinitions.rotation(facing)));
        h.assertTrue(ground.equals(BuildingBlueprintItem.targetAnchor(held,corner,facing))
                && ground.equals(BuildingBlueprintItem.previewTargetAnchor(held,corner,facing)),"Pin and preview the same rotated front corner");
        h.assertTrue(BuildingPlacementService.placePrefab(owner,ground,facing,order,family),"Place paid "+style);
        var house = data.cabinFor(farm.getInstanceId(),helper.getUUID());
        h.assertTrue(house!=null && house.family().equals(family) && BuildingProtection.protects(level,house.manager()),
                "Assign protected "+style+" to the resident");
        var door = CabinRoom.outside(house);
        var plate = door.relative(facing);
        var room = CabinRoom.prepare(level,data,house,farm);
        var barrel = room.origin().offset(10,1,7);
        level.setBlockAndUpdate(barrel,Blocks.BARREL.defaultBlockState());
        ((net.minecraft.world.Container)level.getBlockEntity(barrel)).setItem(0,new ItemStack(net.minecraft.world.item.Items.DIAMOND,7));
        var homes = FarmhouseUpgrades.get(server);
        PlayerStardewDataAPI.setMoney(helper,175000);
        for (int n=0;n<8;n++) helper.getInventory().setItem(n,new ItemStack(com.stardew.craft.item.ModItems.WOOD_NORMAL.get(),n==7?2:64));
        for (int n=0;n<2;n++) helper.getInventory().setItem(8+n,new ItemStack(com.stardew.craft.item.ModItems.WOOD_HARD.get(),n==0?64:36));
        for (int tier=0;tier<=3;tier++) {
            if (tier>0) {
                var result = homes.purchase(helper,FarmhouseUpgrades.Offer.values()[tier-1]);
                h.assertTrue(result==FarmhouseUpgrades.PurchaseResult.ACCEPTED,"Resident orders tier "+tier+" "+result);
                int day = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
                for (int night=1;night<=3;night++) data.countCabinNight(house.id(),day+night,true);
                FarmhouseUpgrades.finishDueOrders(level);
            }
            var current = data.find(house.id());
            var address = data.cabinRoom(house.id());
            h.assertTrue(current.tier()==Math.min(3,tier+1) && address.tier()==tier,style+" delivers matching facade and rooms at tier "+tier);
            h.assertTrue(CabinRoom.outside(current).equals(door) && level.getBlockState(door).getBlock() instanceof DoorBlock
                    && level.getBlockState(plate).getBlock() instanceof net.minecraft.world.level.block.BasePressurePlateBlock,
                    "Real door and pressure plate follow rotated facade at tier "+tier);
            h.assertTrue(farm.weddingReturnPoint(level,helper.getUUID()).equals(plate),style+" wedding return at tier "+tier);
            h.assertTrue(farm.festivalReturnPoint(level,helper.getUUID()).equals(plate.relative(facing).relative(facing.getClockWise())),
                    style+" festival return at tier "+tier);
            var nativeCells = BuildingTransfer.nativeCells(level,current,current.tier());
            for (var cell : nativeCells.values()) {
                if (cell.pos().getY() <= door.getY()+2) continue;
                h.assertTrue(level.getBlockState(cell.pos()).is(cell.state().getBlock()),style+" roof at tier "+tier+" "+cell.pos());
                if (cell.data()!=null && cell.data().contains("material")) {
                    var applied = level.getBlockEntity(cell.pos()).saveWithoutMetadata();
                    h.assertTrue(applied.getCompound("material").equals(cell.data().getCompound("material")),style+" roof material at "+cell.pos());
                }
            }
            h.assertTrue(room.slot()==address.slot() && helper.getUUID().equals(data.cabinResident(house.id()))
                    && ((net.minecraft.world.Container)level.getBlockEntity(barrel)).getItem(0).getCount()==7,"Keep address, resident and inventory");
        }
        var old = UUID.randomUUID();
        data.recordPurchase(old,farm.getInstanceId(),true,UtilityBuildings.CABIN);
        h.assertTrue(!data.canOrderCabin(farm,owner.getUUID(),3,null),"Styles and prepaid legacy buildings occupy the same two slots");
        var doc = new ItemStack(PrefabDefinitions.blueprintItem(UtilityBuildings.CABIN));
        BuildingBlueprintItem.bind(doc,old);
        owner.getInventory().setItem(2,doc);
        doc.getItem().inventoryTick(doc,level,owner,2,false);
        h.assertTrue(owner.getInventory().getItem(2).is(PrefabDefinitions.blueprintItem(UtilityBuildings.STONE_CABIN))
                && data.permits(old,farm.getInstanceId(),UtilityBuildings.STONE_CABIN),"Redeem a legacy prepaid document on its original farm");

        if (style.equals("stone")) {
            var finishes = CabinAppearance.choices(helper);
            h.assertTrue(finishes.size()==6 && CabinAppearance.choices(owner).isEmpty(),"Only the resident can restyle this occupied home");
            var finish = finishes.stream().filter(offer -> offer.family().getPath().equals("cabin_trailer")).findFirst().orElseThrow();
            h.assertTrue(BuildingCatalogService.open(helper,robin)
                    && BuildingCatalogService.authorizes(helper,robin,finish.id(),BuildingBlueprintRegistry.revision()),"Robin quotes the existing household");
            var obstacle = ground.offset(-6,1,0);
            level.setBlockAndUpdate(obstacle,Blocks.BARREL.defaultBlockState());
            h.assertTrue(!finish.apply(helper) && level.getBlockState(obstacle).is(Blocks.BARREL),"Protect occupied space beyond the old footprint");
            level.removeBlock(obstacle,false);
            int balance = PlayerStardewDataAPI.getMoney(helper);
            h.assertTrue(finish.apply(helper) && !finish.apply(helper),"Resident can restyle once per quoted revision");
            var updated = data.find(house.id());
            h.assertTrue(updated.family().equals(finish.family()) && updated.tier()==3 && data.cabinRoom(house.id()).tier()==3
                    && CabinRoom.outside(updated).equals(door) && !level.getBlockState(house.manager()).is(PrefabDefinitions.managerBlock(family))
                    && PlayerStardewDataAPI.getMoney(helper)==balance && helper.getUUID().equals(data.cabinResident(house.id()))
                    && ((net.minecraft.world.Container)level.getBlockEntity(barrel)).getItem(0).getCount()==7,
                    "Free exterior change retains cellar, resident, property and entrance");
            var saved = BuildingWorldData.load(data.save(new CompoundTag()),level.registryAccess());
            h.assertTrue(saved.find(house.id()).equals(updated) && saved.cabinRoom(house.id()).origin().equals(room.origin()),
                    "Save and reload the chosen style with its original address");

            var priorResident = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"LegacyResident"));
            farms.addMember(owner.getUUID(),priorResident.getUUID());
            var priorGround = ground.east(24);
            for (var pos : BlockPos.betweenClosed(priorGround.offset(-14,-1,-14),priorGround.offset(14,0,14)))
                level.setBlock(pos,Blocks.DIRT.defaultBlockState(),2);
            var paid = UUID.randomUUID();
            data.recordPurchase(paid,farm.getInstanceId(),true,UtilityBuildings.CABIN);
            finishExistingCabin(h,level,farm,priorGround,Direction.WEST,owner,paid);
            var legacy = data.cabinFor(farm.getInstanceId(),priorResident.getUUID());
            var inside = CabinRoom.prepare(level,data,legacy,farm);
            var oldDoor = CabinRoom.outside(legacy);
            var migrate = CabinAppearance.choices(priorResident).stream().filter(c -> c.family().equals(family)).findFirst().orElseThrow();
            h.assertTrue(migrate.apply(priorResident),"Replace a lived-in legacy cabin after the resident chooses a style");
            var replacement = data.find(legacy.id());
            h.assertTrue(CabinRoom.outside(replacement).equals(oldDoor.above()) && inside.equals(data.cabinRoom(legacy.id()))
                    && priorResident.getUUID().equals(data.cabinResident(legacy.id())),"Legacy entry aligns horizontally with the new raised porch and keeps its room");
        }
        if (style.equals("trailer")) {
            var chunk = new net.minecraft.world.level.ChunkPos(plate);
            level.setChunkForced(chunk.x,chunk.z,true);
            helper.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(plate));
            level.addNewPlayer(helper);
            level.getBlockState(plate).entityInside(level,plate,helper);
            h.runAfterDelay(15, () -> {
                var outer = level.getBlockState(door);
                h.assertTrue(outer.getValue(DoorBlock.OPEN) && outer.getValue(DoorBlock.FACING)==facing
                        && level.getBlockState(room.door()).getValue(DoorBlock.OPEN),"Pressure opens both leaves and preserves the built doorway");
                helper.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(plate.relative(facing,5)));
            });
            // Fake players do not supply natural simulation tickets. Deliver the pending plate tick
            // after the resident steps away, then let both door leaves follow the live server signal.
            h.runAfterDelay(40, () -> level.getBlockState(plate).tick(level,plate,level.random));
            h.runAfterDelay(60, () -> {
                boolean closed = !level.getBlockState(door).getValue(DoorBlock.OPEN) && !level.getBlockState(room.door()).getValue(DoorBlock.OPEN);
                var observed = level.getBlockState(plate)+" / "+level.getBlockState(door)+" / "+level.getBlockState(room.door())+" at "+helper.blockPosition()+" on plate "+level.getEntities((net.minecraft.world.entity.Entity)null,new net.minecraft.world.phys.AABB(plate),e -> true)+" scheduled "+level.getBlockTicks().hasScheduledTick(plate,level.getBlockState(plate).getBlock());
                level.setChunkForced(chunk.x,chunk.z,false);
                level.removePlayerImmediately(helper,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                h.assertTrue(closed,"Both doors close after the plate and doorway clear: "+observed);
                com.stardew.craft.StardewCraft.LOGGER.info("[CABIN-STYLES] Seven styles passed counter purchase, all upgrades, wedding return, storage, legacy permit, resident restyling and pressure doors");
                h.succeed();
            });
        }

    }

    @GameTest(timeoutTicks = 1200, templateNamespace = "stardewcraft_buildings", template = "empty")
    public static void robinsCabinIsReadyOnPlacement(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        h.assertTrue(level != null, "Run this scenario on a server with the farm dimension");
        var registry = FarmInstanceRegistry.get(server);
        var owner = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "CabinOwner"));
        var helper = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "FarmHelper"));
        var farm = registry.createFarm(owner.getUUID(), "Owner", "Cabin test", FarmType.STANDARD);
        h.assertTrue(registry.addMember(owner.getUUID(), helper.getUUID()), "Farmhand joins the same farm");
        var family = UtilityBuildings.CABIN;
        var robin = StardewBuildingBuilders.ROBIN;
        var data = BuildingWorldData.get(server);
        var key = farm.getInstanceId();
        var permits = new java.util.ArrayList<UUID>();
        var facing = Direction.EAST;
        var ground = farm.getFarmBoundsMin().offset(16, 0, 16).atY(farm.getOrigin().getY());
        prepareCabinGround(level, ground, facing);
        var limit = ModGameRules.getMaxFarmersPerFarm(server);
        PlayerStardewDataAPI.setMoney(owner, 100 * limit);
        h.assertTrue(BuildingBlueprintRegistry.availableFor(helper, robin).stream()
                .noneMatch(b -> b.id().equals(family)), "Only the farm owner is offered a cabin");
        h.assertTrue(BuildingBlueprintRegistry.availableFor(owner, robin).stream().noneMatch(b -> b.id().equals(family)),
                "Robin hides new cabins from the owner");
        h.assertTrue(BuildingCatalogService.open(owner, robin), "Robin still opens her catalog");
        UUID request = UUID.randomUUID();
        BuildingPurchaseService.openChoices(owner,BuildingBlueprintRegistry.revision(),family,request);
        h.assertTrue(!data.hasPurchase(request) && PlayerStardewDataAPI.getMoney(owner) == 100 * limit,
                "A stale cabin order cannot charge or issue a blueprint");
        // Represent permits and committed orders from a save made before the exterior was withdrawn.
        for (int i = 1; i < limit; i++) {
            UUID permit = UUID.randomUUID();
            data.recordPurchase(permit,key,true,family);
            permits.add(permit);
        }
        UUID first = com.stardew.craft.port.PortJava.getFirst(permits);
        h.assertTrue(!BuildingPlacementService.placePrefab(owner, ground, facing, first, family)
                && data.permits(first,key,family), "Old unused blueprint stays intact");
        h.assertTrue(!data.permitsPlacement(first,key,family,helper.getUUID(),registry), "Old permit belongs to its purchaser");
        finishExistingCabin(h,level,farm,ground,facing,owner,first);
        var house = data.all().stream().filter(b -> b.farmId().equals(key) && b.family().equals(family)).findFirst().orElseThrow();
        h.assertTrue(house.phase() == BuildingRecord.Phase.READY && house.facing() == facing && data.order(house.id()) == null
                && !data.hasActiveConstruction(key) && !data.permits(first, key, family), "Cabin is ready on the purchase day with no worksite");
        h.assertTrue(level.getBlockState(house.manager()).is(PrefabDefinitions.managerBlock(family))
                && BuildingProtection.protects(level, house.manager()), "The finished cabin has a protected manager");
        h.assertTrue(!data.canOrderCabin(farm, owner.getUUID(), limit, null), "The finished cabin occupies one slot in place of its permit");
        h.assertTrue(helper.getUUID().equals(data.cabinResident(house.id()))
                && data.cabinFor(key, owner.getUUID()) == null, "Only the existing helper receives the first cabin on delivery");
        // A lift and turn must retain the household's building ID; the occupied slot follows that ID.
        verifyCabinPorch(h, level, farm, helper.getUUID(), house);
        var room = com.stardew.craft.farm.CabinRoom.prepare(level, data, house, farm);
        h.assertTrue(room != null && level.getBlockState(room.door()).getBlock() instanceof DoorBlock, "Furnished room has an interior door");
        h.assertTrue(BuildingProtection.protects(level, room.door()) && BuildingProtection.protects(level, room.door().below())
                && !BuildingProtection.protects(level, room.origin().offset(15,1,5)), "Protect the shell, leave the starter bed movable");
        var wake = com.stardew.craft.farm.FarmhouseInterior.homeWake(helper, level, farm, java.util.Optional.empty());
        h.assertTrue(wake.isPresent() && room.bounds().contains(BlockPos.containing(wake.get())), "Helper wakes beside their cabin bed");
        var chestPos = room.origin().offset(10,1,7);
        h.assertTrue(level.getBlockState(chestPos).isAir(), "Storage test requires free floor space");
        level.setBlockAndUpdate(chestPos,Blocks.BARREL.defaultBlockState());
        ((net.minecraft.world.Container)level.getBlockEntity(chestPos)).setItem(0,new ItemStack(net.minecraft.world.item.Items.AMETHYST_SHARD,7));
        h.assertTrue(!BuildingDemolition.perform(owner,house) && room.equals(data.cabinRoom(house.id())),
                "A player barrel prevents demolition, including when the resident is offline");
        var moving = new ItemStack(PrefabDefinitions.blueprintItem(family));
        BuildingBlueprintItem.bindMove(moving,house);
        h.assertTrue(BuildingMoveSession.begin(owner,moving,house) && level.getBlockState(com.stardew.craft.farm.CabinRoom.outside(house)).getBlock() instanceof DoorBlock,
                "Moving an installed home leaves the old exit usable while a location is being chosen");
        BuildingMoveSession.restoreHeld(owner,moving);
        var firstManager = house.manager();
        for (var turn : java.util.List.of(Direction.NORTH, Direction.WEST,
                Direction.SOUTH)) {
            ground = ground.east(7);
            prepareCabinGround(level, ground, turn);
            h.assertTrue(BuildingLifecycleService.move(owner, house, ground, turn), "Move cabin to " + turn);
            house = data.find(house.id());
            h.assertTrue(house.facing() == turn && house.anchor().equals(ground) && BuildingProtection.protects(level, house.manager()),
                    "Manager and claim follow each rotation");
            verifyCabinPorch(h, level, farm, helper.getUUID(), house);
            h.assertTrue(room.equals(com.stardew.craft.farm.CabinRoom.prepare(level, data, house, farm))
                    && ((net.minecraft.world.Container)level.getBlockEntity(chestPos)).getItem(0).getCount()==7,
                    "Contents and interior coordinates must survive exterior relocation");
            var direction = house.facing();
            var entrance = com.stardew.craft.farm.CabinRoom.outside(house);
            var link = com.stardew.craft.interior.door.TownDoorDefinitions.cabin(room.slot(),entrance,room.door(),direction).authoredConnection();
            var front = net.minecraft.world.phys.Vec3.atLowerCornerOf(direction.getNormal());
            var inner = link.mapPoint(link.outside().subtract(front.scale(.2)), true);
            h.assertTrue(inner.distanceToSqr(link.inside().add(0,0,-.2)) < 1e-10
                    && link.mapPoint(inner,false).distanceToSqr(link.outside().subtract(front.scale(.2))) < 1e-10,
                    "Walk forward through both thresholds after rotating the house");
            var door = PrefabDefinitions.world(new BlockPos(2, 1, 1), BlockPos.ZERO, ground,
                    PrefabDefinitions.rotation(turn));
            var state = level.getBlockState(door);
            h.assertTrue(state.is(Blocks.SPRUCE_DOOR)
                    && state.getValue(DoorBlock.FACING) == turn.getOpposite(),
                    "Door orientation follows the house");
        }
        h.assertTrue(!BuildingProtection.protects(level, firstManager), "Vacate protection at the original site");
        var saved = BuildingWorldData.load(data.save(new CompoundTag()), level.registryAccess());
        h.assertTrue(saved.find(house.id()).manager().equals(house.manager()) && !saved.canOrderCabin(farm, owner.getUUID(), limit, null),
                "Household slot, unused permits and moved cabin survive save and load");
        h.assertTrue(room.equals(saved.cabinRoom(house.id())), "Room address persists");
        h.assertTrue(saved.cabinFor(key, helper.getUUID()).id().equals(house.id()), "Resident follows the moved cabin through save/load");
        var otherFarm = registry.createFarm(UUID.randomUUID(), "Neighbor", "Neighbor cabin test", FarmType.STANDARD);
        h.assertTrue(saved.cabinFor(otherFarm.getInstanceId(), helper.getUUID()) == null, "Residence is local to the farm");
        var legacy = data.save(new CompoundTag());
        for (var row : legacy.getList("Buildings", 10)) ((CompoundTag)row).remove("CabinResident");
        var migrated = BuildingWorldData.load(legacy, level.registryAccess());
        migrated.assignCabins(farm,server);
        h.assertTrue(helper.getUUID().equals(migrated.cabinResident(house.id())), "Pre-resident save binds its existing helper");
        ground = ground.east(8);
        prepareCabinGround(level, ground, Direction.SOUTH);
        finishExistingCabin(h,level,farm,ground,Direction.SOUTH,owner,permits.get(1));
        var secondId = data.occupying(level.dimension().location(), ground);
        h.assertTrue(secondId != null && data.cabinResident(secondId) == null, "Vacant cabin stays vacant");
        var otherRoom = com.stardew.craft.farm.CabinRoom.prepare(level,data,data.find(secondId),farm);
        h.assertTrue(otherRoom != null && otherRoom.slot()!=room.slot() && !otherRoom.bounds().intersects(room.bounds()), "Two cabins have separate rooms");
        h.assertTrue(otherRoom.demolitionCells(level) != null, "An untouched vacant cabin can be removed");
        var second = UUID.randomUUID();
        h.assertTrue(registry.addMember(owner.getUUID(), second) && second.equals(data.cabinResident(secondId))
                && helper.getUUID().equals(data.cabinResident(house.id())), "Joining claims only the vacant home");
        verifyCabinUpgrades(h, owner, helper, farm, house.id(), secondId, chestPos);
        var primary = house;
        var bounds = room.reservation();
        var chunks = net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(bounds.min()),
                new net.minecraft.world.level.ChunkPos(bounds.maxInclusive())).collect(java.util.stream.Collectors.toSet());
        h.startSequence().thenWaitUntil(() -> h.assertTrue(FarmhouseRenovation.prepareSite(level,chunks),"Load the cabin and its occupants"))
                .thenExecute(() -> {
                    checkCabinRenovations(h,owner,helper,farm,primary.id(),secondId);
                    checkMarriedCabin(h,helper,farm,primary,secondId);
                    finishCabinHouseholdTest(h,owner,helper,farm,primary,secondId,second);
                }).thenSucceed();
    }

    private static void finishCabinHouseholdTest(GameTestHelper h,net.minecraft.server.level.ServerPlayer owner,
            net.minecraft.server.level.ServerPlayer helper, com.stardew.craft.farm.FarmInstance farm,
            BuildingRecord house, UUID secondId, UUID second) {
        var level = helper.serverLevel();
        var data = BuildingWorldData.get(helper.server);
        var registry = FarmInstanceRegistry.get(helper.server);
        var key = farm.getInstanceId();
        h.assertTrue(!BuildingDemolition.cabinAllowsDemolition(helper, house), "Only the farm owner can demolish a cabin");
        h.assertTrue(registry.removeMember(owner.getUUID(), helper.getUUID()) && data.cabinResident(house.id()) == null
                && second.equals(data.cabinResident(secondId)), "A departure releases only its own cabin");
        int startDay = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
        data.startCabinUpgrade(secondId,second,startDay);
        h.assertTrue(registry.transferFarm(owner.getUUID(), second, "NewOwner") && data.cabinFor(key, second) == null
                && data.cabinFor(key, owner.getUUID()) != null, "Owner swap frees the new owner's cabin and houses the former owner");
        for (int night=1;night<=3;night++) data.countCabinNight(secondId,startDay+night,false);
        com.stardew.craft.farm.FarmhouseUpgrades.finishDueOrders(level);
        h.assertTrue(!data.upgradingCabin(secondId) && data.cabinRoom(secondId).tier()==1,
                "A paid cabin finishes even after its resident becomes the farm owner and stays offline");
        com.stardew.craft.StardewCraft.LOGGER.info("[CABIN-UPGRADE-QA] Three personal upgrades, materials, preserved inventory, cellar aging and household isolation passed");
        com.stardew.craft.StardewCraft.LOGGER.info("[CABIN-ROOM-QA] shell, furniture, filled storage, moved doorway orientation, two rooms and saved address passed");
        com.stardew.craft.StardewCraft.LOGGER.info("[CABIN-HOME-QA] resident assignment, two cabins, foreign farm, legacy, moved save, departure and transfer passed");
        com.stardew.craft.StardewCraft.LOGGER.info("[CABIN-QA] paused sale, retained permit, existing delivery, four orientations, protected move and saved building ID passed");

    }

    private static void finishExistingCabin(GameTestHelper h, net.minecraft.server.level.ServerLevel level,
            com.stardew.craft.farm.FarmInstance farm, net.minecraft.core.BlockPos ground, Direction facing,
            net.minecraft.server.level.ServerPlayer owner, UUID permit) {
        var family = UtilityBuildings.CABIN;
        var template = PrefabDefinitions.get(family);
        var tier = template.tier(1);
        var rotation = PrefabDefinitions.rotation(facing);
        var waiting = BuildingRecord.waiting(farm.getInstanceId(),farm.getSlotIndex(),family,BuildingRecord.Mode.PREFAB,
                level.dimension().location(),ground,PrefabDefinitions.world(tier.manager(),tier.anchor(),ground,rotation),
                facing,PrefabDefinitions.transform(template.reservation(),ground,rotation));
        var data = BuildingWorldData.get(level.getServer());
        h.assertTrue(data.beginPrefab(waiting,permit,1,owner.getUUID(),FarmInstanceRegistry.get(level.getServer())) == BuildingWorldData.Result.SUCCESS,
                "Restore an order committed before new sales were paused");
        BuildingPlacementService.finish(level,data.find(waiting.id()));
    }

    private static void verifyCabinUpgrades(GameTestHelper h, net.minecraft.server.level.ServerPlayer owner,
            net.minecraft.server.level.ServerPlayer helper, com.stardew.craft.farm.FarmInstance farm,
            UUID cabin, UUID neighbor, BlockPos barrel) {
        farm.markInitialized();
        var level = helper.serverLevel();
        var server = helper.server;
        var buildings = BuildingWorldData.get(server);
        var homes = com.stardew.craft.farm.FarmhouseUpgrades.get(server);
        var accepted = com.stardew.craft.farm.FarmhouseUpgrades.PurchaseResult.ACCEPTED;
        int ownerMoney = PlayerStardewDataAPI.getMoney(owner);
        PlayerStardewDataAPI.setMoney(helper,175000);
        var wood = com.stardew.craft.item.ModItems.WOOD_NORMAL.get();
        var hardwood = com.stardew.craft.item.ModItems.WOOD_HARD.get();
        var kitchenOffer = com.stardew.craft.farm.FarmhouseUpgrades.Offer.KITCHEN;
        h.assertTrue(homes.purchase(helper,kitchenOffer) == com.stardew.craft.farm.FarmhouseUpgrades.PurchaseResult.NOT_ENOUGH_MATERIAL
                && PlayerStardewDataAPI.getMoney(helper)==175000 && !buildings.upgradingCabin(cabin),
                "Reject missing wood without debiting the resident");
        for (int n=0; n<8; n++) helper.getInventory().setItem(n,new ItemStack(wood,n==7 ? 2 : 64));
        helper.getInventory().setItem(8,new ItemStack(hardwood,64));
        helper.getInventory().setItem(9,new ItemStack(hardwood,36));
        var obstacle = buildings.cabinRoom(cabin).origin();
        h.assertTrue(level.isEmptyBlock(obstacle),"Future kitchen corner starts clear");
        level.setBlockAndUpdate(obstacle,Blocks.BARREL.defaultBlockState());
        h.assertTrue(homes.purchase(helper,kitchenOffer) == com.stardew.craft.farm.FarmhouseUpgrades.PurchaseResult.SITE_CHANGED
                && PlayerStardewDataAPI.getMoney(helper)==175000 && helper.getInventory().countItem(wood)==450
                && !buildings.upgradingCabin(cabin),"A foreign container blocks the order before payment");
        level.removeBlock(obstacle,false);
        for (int tier=1; tier<=3; tier++) {
            var offer = com.stardew.craft.farm.FarmhouseUpgrades.Offer.values()[tier-1];
            h.assertTrue(homes.offer(helper) == offer, "Assistant must be offered own next tier " + tier);
            var result = homes.purchase(helper,offer);
            h.assertTrue(result == accepted,"Accept helper order " + tier + ": " + result);
            h.assertTrue(!BuildingDemolition.cabinAllowsDemolition(owner,buildings.find(cabin))
                    && homes.offer(helper) == null && homes.purchase(helper,offer) != accepted, "Prevent double charge or demolition during work");
            var saved = BuildingWorldData.load(buildings.save(new CompoundTag()),level.registryAccess());
            h.assertTrue(saved.cabinNightsLeft(cabin) == 3 && saved.cabinRoom(cabin).tier()==tier-1, "Paid work survives reload");
            int day = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
            buildings.countCabinNight(cabin,++day,false);
            h.assertTrue(buildings.cabinNightsLeft(cabin) == 3,"Absent farmhand's night is skipped");
            for (int n=0;n<3;n++) {buildings.countCabinNight(cabin,++day,true);buildings.countCabinNight(cabin,day,true);}
            com.stardew.craft.farm.FarmhouseUpgrades.finishDueOrders(level);
            h.assertTrue(buildings.cabinRoom(cabin).tier()==tier && !buildings.upgradingCabin(cabin),"Deliver helper tier " + tier);
            h.assertTrue(com.stardew.craft.npc.runtime.NpcMarriage.hasUpgradedHome(helper)
                    && !com.stardew.craft.npc.runtime.NpcMarriage.hasUpgradedHome(owner),"Only upgraded resident qualifies for proposal");
            h.assertTrue(buildings.cabinRoom(neighbor).tier()==0 && homes.tier(farm.getInstanceId())==0,"Other homes retain original levels");
            h.assertTrue(((net.minecraft.world.Container) level.getBlockEntity(barrel)).getItem(0).getCount()==7,"Keep barrel and contents");
        }
        var cellar = buildings.cabinRoom(cabin).origin().offset(7,-8,21);
        var kitchen = buildings.cabinRoom(cabin).origin().offset(11,1,4);
        var cheese = new ItemStack(com.stardew.craft.item.ModItems.CHEESE.get(),2);
        for (var spot : java.util.List.of(kitchen,cellar)) {
            level.setBlockAndUpdate(spot,com.stardew.craft.block.ModBlocks.CASK.get().defaultBlockState());
            var cask = (com.stardew.craft.blockentity.CaskBlockEntity)level.getBlockEntity(spot);
            boolean allowed = spot.equals(cellar);
            h.assertTrue(cask.insertAutomation(cheese,true).getCount() == (allowed ? 1 : 2)
                    && cask.tryInsert(cheese,helper) == allowed,"Only a cellar cask can start aging cheese");
        }
        h.assertTrue(PlayerStardewDataAPI.getMoney(helper)==0 && PlayerStardewDataAPI.getMoney(owner)==ownerMoney
                && helper.getInventory().countItem(wood)==0 && helper.getInventory().countItem(hardwood)==0, "Only buyer pays 175000, 450 wood and 100 hardwood");
        h.assertTrue(com.stardew.craft.player.PlayerDataManager.getPlayerData(helper).isRecipeUnlocked("cask")
                && !com.stardew.craft.player.PlayerDataManager.getPlayerData(owner).isRecipeUnlocked("cask"),"Cellar teaches the resident");
    }

    private static void checkCabinRenovations(GameTestHelper h,net.minecraft.server.level.ServerPlayer owner,
            net.minecraft.server.level.ServerPlayer resident, com.stardew.craft.farm.FarmInstance farm, UUID id,UUID neighbor) {
        var level = resident.serverLevel();
        var homes = FarmhouseUpgrades.get(resident.server);
        var buildings = BuildingWorldData.get(resident.server);
        var original = buildings.cabinRoom(id).origin();
        int money = 900000;
        PlayerStardewDataAPI.setMoney(resident,money);
        h.assertTrue(homes.canRenovate(resident,farm) && !homes.canRenovate(owner,farm), "Personal tier controls renovation access");
        h.assertTrue(homes.renovate(resident,neighbor,0,FarmhouseRenovation.CRIB) == FarmhouseUpgrades.PurchaseResult.STALE,
                "A quote for another home never edits it");
        var crib = original.offset(29,4,-9);
        var flooring = original.offset(25,6,-17);
        var lamp = original.offset(18,10,-19);
        CabinRoom room;
        for (var change : FarmhouseRenovation.values()) {
            room = buildings.cabinRoom(id);
            money -= change.cost(room.flags(),room.paid());
            h.assertTrue(homes.renovate(resident,id,room.flags(),change) == FarmhouseUpgrades.PurchaseResult.ACCEPTED,"Build cabin " + change);
            h.assertTrue(PlayerStardewDataAPI.getMoney(resident) == money,"Charge just the buyer for " + change);
            if (change == FarmhouseRenovation.CRIB) h.assertTrue(level.isEmptyBlock(crib),"Remove cabin crib");
        }
        h.assertTrue(level.isEmptyBlock(original.offset(1,2,6)) && level.isEmptyBlock(original.offset(1,3,6))
                && level.isEmptyBlock(original.offset(1,2,4)) && !level.isEmptyBlock(original.offset(1,1,4)),
                "Open dining passage has no suspended window or wall cabinets; base counters stay in place");
        room = buildings.cabinRoom(id);
        h.assertTrue(room.bounds().contains(flooring) && BuildingProtection.protects(level,flooring),"Protect the cabin attic");
        h.assertTrue(FarmhouseWalls.redecorate(owner,flooring,"5",true)==0 && FarmhouseWalls.redecorate(resident,flooring,"5",true)>0,
                "The cabin resident controls the room's floor finish");
        h.assertTrue(level.destroyBlock(lamp,false),"Remove the attic fixture");
        var chestPos = flooring.above();
        level.setBlockAndUpdate(chestPos,Blocks.CHEST.defaultBlockState());
        var inventory = (net.minecraft.world.Container)level.getBlockEntity(chestPos);
        inventory.setItem(0,new ItemStack(net.minecraft.world.item.Items.DIAMOND,4));
        h.assertTrue(homes.renovate(resident,id,room.flags(),FarmhouseRenovation.ATTIC)==FarmhouseUpgrades.PurchaseResult.SITE_CHANGED
                && PlayerStardewDataAPI.getMoney(resident)==money && inventory.getItem(0).getCount()==4,"Block demolition before refund");
        var loaded = BuildingWorldData.load(buildings.save(new CompoundTag()),level.registryAccess());
        h.assertTrue(room.equals(loaded.cabinRoom(id)) && loaded.cabinRoom(neighbor).flags()==0
                && homes.renovations(farm.getInstanceId())==0,"Retain paid flags per building after reload");
        inventory.clearContent();
        level.removeBlock(chestPos,false);
        var changes = FarmhouseRenovation.values();
        for (int n=changes.length-1;n>=0;n--) {
            var change = changes[n];
            room=buildings.cabinRoom(id);
            money -= change.cost(room.flags(),room.paid());
            h.assertTrue(homes.renovate(resident,id,room.flags(),change)==FarmhouseUpgrades.PurchaseResult.ACCEPTED,"Remove cabin " + change);
            h.assertTrue(PlayerStardewDataAPI.getMoney(resident)==money,"Refund the paid price for " + change);
        }
        h.assertTrue(!level.isEmptyBlock(original.offset(1,2,6)) && !level.isEmptyBlock(original.offset(1,2,4))
                && !level.isEmptyBlock(crib) && money==900000 && buildings.cabinRoom(id).flags()==0,"Return to original layout and balance");
        h.assertTrue(homes.renovate(resident,id,0,FarmhouseRenovation.ATTIC)==FarmhouseUpgrades.PurchaseResult.ACCEPTED
                && level.isEmptyBlock(lamp) && level.getBlockEntity(flooring) instanceof com.stardew.craft.blockentity.DecorBlockEntity finish
                && "5".equals(finish.getStyleId()),"Rebuild without duplicating the taken lamp and restore the chosen flooring");
        com.stardew.craft.StardewCraft.LOGGER.info("[CABIN-RENOVATION-QA] All 18 options, occupant's quote, storage, paid refunds, attic finish and other homes passed");
    }

    private static void checkMarriedCabin(GameTestHelper h,net.minecraft.server.level.ServerPlayer player,
            com.stardew.craft.farm.FarmInstance farm,BuildingRecord house,UUID neighbor) {
        var level = player.serverLevel();
        var data = BuildingWorldData.get(player.server);
        var storage = player.server.overworld().getDataStorage();
        var previous = com.stardew.craft.npc.runtime.NpcFriendshipDataManager.get(level);
        var save = new CompoundTag();
        var person = new CompoundTag();
        var partner = new CompoundTag();
        person.putUUID("UUID",player.getUUID());
        person.putInt("NpcCount",1);
        partner.putString("NpcId","alex");
        partner.putInt("WeddingDay",2);
        partner.putUUID("HomeFarm",farm.getInstanceId());
        person.put("Npc_0",partner);
        save.putInt("PlayerCount",1);
        save.put("Player_0",person);
        var marriage = com.stardew.craft.npc.runtime.NpcFriendshipDataManager.load(save,level.registryAccess());
        var before = data.cabinRoom(house.id());
        var neighborBefore = data.cabinRoom(neighbor);
        var mainFloor = com.stardew.craft.farm.FarmhouseInterior.position(farm,32,0,2);
        var main = level.getBlockState(mainFloor);
        try {
            storage.set("stardew_npc_friendship",marriage);
            h.assertTrue(com.stardew.craft.farm.SpouseResidence.of(level,"alex")==null && !before.open(),"Engagement leaves helper's wing shut");
            h.assertTrue(marriage.finishWedding(player.getUUID(),2),"Complete the helper's wedding");
            var home = com.stardew.craft.farm.SpouseResidence.of(level,"alex");
            h.assertTrue(home != null && home.id().equals(house.id()) && home.prepare(level),"Install spouse room in the married helper's cabin");
            home = com.stardew.craft.farm.SpouseResidence.of(level,"alex");
            var furniture = home.position(32,1,2);
            var floor = home.position(32,0,2);
            var door = home.position(28,2,4);
            h.assertTrue(home.cabin().open() && "alex".equals(home.cabin().spouseRoom()) && level.isEmptyBlock(door)
                    && level.getBlockState(floor).is(com.stardew.craft.block.ModBlocks.FARMHOUSE_TRAINING_TURF.get()),
                    "Open the cabin threshold into Alex's finished gym");
            h.assertTrue(com.stardew.craft.farm.FarmhouseInterior.inhabited(level,furniture) && BuildingProtection.protects(level,floor)
                    && home.porch().equals(CabinRoom.outside(house).relative(house.facing())),"Use the rotated cabin entrance and protected gym floor");
            var bed = com.stardew.craft.farm.FarmhouseInterior.bedAt(level,home);
            h.assertTrue(bed != null && home.contains(bed.block()) && bed.block().equals(home.position(20,1,2))
                    && com.stardew.craft.farm.FarmhouseInterior.targetAt(level,home,com.stardew.craft.farm.FarmhouseInterior.KITCHEN)
                    .equals(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(4,1,3))),"Kitchen and double bed belong to the cabin");
            var restored = BuildingWorldData.load(data.save(new CompoundTag()),level.registryAccess());
            h.assertTrue(home.cabin().equals(restored.cabinRoom(house.id())) && neighborBefore.equals(restored.cabinRoom(neighbor))
                    && main.equals(level.getBlockState(mainFloor)),"Save just this cabin's wing");
            var ball = home.position(29,1,1);
            h.assertTrue(!BuildingProtection.protects(level,ball) && level.destroyBlock(ball,false),"Take the cabin's original training ball");
            storage.set("stardew_npc_friendship",previous);
            level.setBlockAndUpdate(furniture,Blocks.CHEST.defaultBlockState());
            h.assertTrue(home.prepare(level) && data.cabinRoom(house.id()).open() && level.getBlockState(furniture).is(Blocks.CHEST),
                    "Keep the gym accessible while former resident belongings remain");
            level.removeBlock(furniture,false);
            h.assertTrue(home.prepare(level) && !data.cabinRoom(house.id()).open() && !level.isEmptyBlock(door),"Close the emptied wing safely");
            partner.putString("NpcId","elliott");
            var remarriage = com.stardew.craft.npc.runtime.NpcFriendshipDataManager.load(save,level.registryAccess());
            storage.set("stardew_npc_friendship",remarriage);
            h.assertTrue(remarriage.finishWedding(player.getUUID(),3) && home.prepare(level)
                    && level.getBlockState(home.position(33,1,1)).is(com.stardew.craft.block.ModBlocks.ELLIOTT_BOOKCASE.get()),"Replace a former resident's room in this cabin");
            storage.set("stardew_npc_friendship",marriage);
            h.assertTrue(home.prepare(level) && level.isEmptyBlock(ball) && "alex".equals(data.cabinRoom(house.id()).spouseRoom())
                    && neighborBefore.equals(data.cabinRoom(neighbor)) && main.equals(level.getBlockState(mainFloor)),
                    "Retain taken stock across cabin remarriage without changing another house");
            com.stardew.craft.StardewCraft.LOGGER.info("[CABIN-SPOUSE-QA] Wedding, personal gym, rotated porch, bed, persistence, neighboring cabin and safe closure passed");
        } finally {
            storage.set("stardew_npc_friendship",previous);
        }
    }

    private static void verifyCabinPorch(GameTestHelper h, net.minecraft.server.level.ServerLevel level,
                                          com.stardew.craft.farm.FarmInstance farm, UUID helper, BuildingRecord house) {
        var rotation = PrefabDefinitions.rotation(house.facing());
        var door = PrefabDefinitions.world(new BlockPos(2,1,1), BlockPos.ZERO, house.anchor(), rotation);
        var wedding = farm.weddingReturnPoint(level, helper);
        h.assertTrue(wedding.equals(door.relative(house.facing()))
                && level.getBlockState(wedding.below()).is(Blocks.OAK_PLANKS),
                "Wedding returns the helper to their own wooden porch");
        h.assertTrue(farm.festivalReturnPoint(level, helper).equals(wedding.relative(house.facing().getClockWise())),
                "Festival return is the adjacent spouse standing spot, rotated with the house");
    }

    private static void prepareCabinGround(net.minecraft.server.level.ServerLevel level, BlockPos ground, Direction facing) {
        var bounds = PrefabDefinitions.transform(PrefabDefinitions.get(UtilityBuildings.CABIN).reservation(), ground,
                PrefabDefinitions.rotation(facing));
        for (var pos : BlockPos.betweenClosed(bounds.min().below(), bounds.maxInclusive())) {
            level.getChunkAt(pos);
            level.setBlock(pos, pos.getY() <= ground.getY() ? Blocks.GRASS_BLOCK.defaultBlockState()
                    : Blocks.AIR.defaultBlockState(), 2);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_buildings", template = "empty")
    public static void successfulPlacementConsumesTheAuthoritativeHandSlot(GameTestHelper helper) {
        var player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "BlueprintConsumer"));
        UUID permit = UUID.randomUUID();
        ItemStack held = new ItemStack(PrefabDefinitions.blueprintItem(UtilityBuildings.SILO));
        BuildingBlueprintItem.bind(held, permit);
        player.setItemInHand(InteractionHand.MAIN_HAND, held);

        // Simulate an interaction path that supplied a copy rather than the inventory reference.
        BuildingBlueprintItem.consumePlacedBlueprint(player, InteractionHand.MAIN_HAND, held.copy());
        helper.assertTrue(player.getMainHandItem().isEmpty(), "Successful placement left the main-hand blueprint");

        ItemStack offhand = new ItemStack(PrefabDefinitions.blueprintItem(UtilityBuildings.SILO));
        BuildingBlueprintItem.bind(offhand, UUID.randomUUID());
        player.setItemInHand(InteractionHand.OFF_HAND, offhand);
        BuildingBlueprintItem.consumePlacedBlueprint(player, InteractionHand.OFF_HAND, offhand.copy());
        helper.assertTrue(player.getOffhandItem().isEmpty(), "Successful placement left the off-hand blueprint");
        helper.succeed();
    }
}
