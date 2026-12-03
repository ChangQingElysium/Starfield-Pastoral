package com.stardew.craft.gingerisland;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.cutscene.network.MarkEventSeenPayload;
import com.stardew.craft.cutscene.network.TriggerEventPayload;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import com.stardew.craft.api.v1.farm.StardewFarmPersistentData;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.player.PlayerStardewDataAPI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import com.stardew.craft.port.net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_island_instances")
@PrefixGameTestTemplate(false)
public final class IslandTicketInstanceGameTests {
    private static final ResourceLocation COHORT = new ResourceLocation("stardewcraft_island_instances", "ticket_cohort");
    private static final UUID BOOT = UUID.randomUUID();

    // The start phase advances the shared calendar; register only on the dedicated fixture's explicit launch.
    @GameTestGenerator
    public static List<TestFunction> ticketCohort() {
        String template = "stardewcraft_island_instances:empty";
        return switch (System.getProperty("stardewcraft.islandTicketCohort", "")) {
            case "boarding" -> List.of(new TestFunction("ticketCohort", "twofarmticketstosummit", template,
                    10000, 0, true, test -> board(test, true)));
            case "restart" -> List.of(new TestFunction("ticketCohort", "twofarmticketsafterrestart", template,
                    300, 0, true, IslandTicketInstanceGameTests::verifyRestart));
            default -> List.of();
        };
    }

    private static final class Passenger extends FakePlayer {
        UUID offer;
        TriggerEventPayload scene;
        Passenger(ServerLevel level, UUID playerId, String name) {
            super(level, new GameProfile(playerId, name));
            connection = new ServerGamePacketListenerImpl(level.getServer(),new Connection(PacketFlow.SERVERBOUND),
                    this) {
                @Override public void send(Packet<?> packet) {
                    if (ClientboundCustomPayloadPacket.unwrap(packet) instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof WillyDockNetwork.Offer ticket)
                        offer = ticket.nonce();
                    if (ClientboundCustomPayloadPacket.unwrap(packet) instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof TriggerEventPayload start)
                        scene = start;
                }
            };
        }
        void acknowledgeScene() {
            if (scene == null) return;
            var start = scene;
            scene = null;
            var context = (IPayloadContext) java.lang.reflect.Proxy.newProxyInstance(IPayloadContext.class.getClassLoader(),
                    new Class<?>[]{IPayloadContext.class}, (proxy, method, args) -> switch (method.getName()) {
                        case "player" -> this;
                        case "enqueueWork" -> {
                            ((Runnable) args[0]).run();
                            yield java.util.concurrent.CompletableFuture.completedFuture(null);
                        }
                        default -> throw new AssertionError(method.getName());
                    });
            MarkEventSeenPayload.handle(new MarkEventSeenPayload(start.eventId(), start.sessionId()), context);
        }
        @Override public void teleportTo(ServerLevel target, double x, double y, double z, float yaw, float pitch) {
            setServerLevel(target);
            gameMode.setLevel(target);
            moveTo(x,y,z,yaw,pitch);
        }
    }

    /** The networkless actors both click and accept the real machine's offer before either ferry settles. */
    @GameTest(templateNamespace="stardewcraft_island_instances",template="empty",timeoutTicks=650)
    public static void twoFarmsBoardTogether(GameTestHelper test) {
        board(test, false);
    }

    @SuppressWarnings("unchecked")
    private static Map<UUID,ServerPlayer> connectedPlayers(PlayerList list) {
        try {
            var field = PlayerList.class.getDeclaredField("playersByUUID");
            field.setAccessible(true);
            return (Map<UUID,ServerPlayer>) field.get(list);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Cannot attach networkless ferry passengers", ex);
        }
    }

    private static void board(GameTestHelper test, boolean continueToSummit) {
        var server = test.getLevel().getServer();
        var mainland = java.util.Objects.requireNonNull(server.getLevel(ModDimensions.STARDEW_VALLEY));
        var farms = FarmInstanceRegistry.get(server);
        var connected = connectedPlayers(server.getPlayerList());
        // The initial mainland farm uses the authored quay. These two later farms must get sites from ticketing.
        if (continueToSummit && farms.getAllFarms().stream().noneMatch(f -> f.getSlotIndex() == 0))
            farms.createFarm(UUID.randomUUID(), "MainlandFixture", "Mainland", FarmType.STANDARD);
        var berths = new ArrayList<BlockPos>();
        Runnable[] climb = {null};
        var passengers = new ArrayList<Passenger>();
        var ids = new ArrayList<UUID>();
        var releaseChunks = new ArrayList<Runnable>();
        Runnable leave = () -> {
            releaseChunks.forEach(Runnable::run);
            releaseChunks.clear();
            for (var p : passengers) {
                connected.remove(p.getUUID(),p);
                WillyDockView.logout(p.getUUID());
                if (!continueToSummit) farms.deleteFarm(p.getUUID());
            }
        };
        var machine = WillyDockService.MACHINE;
        mainland.getChunkAt(machine);
        mainland.getChunkAt(WillyDockService.ANCHOR);
        WillyDockRooms.installInitialDock(mainland);
        try {
            for (int i=0;i<2;i++) {
                var p = new Passenger(mainland,UUID.randomUUID(),"BoatPair" + i);
                passengers.add(p);
                connected.put(p.getUUID(),p);
                var farm = farms.createFarm(p.getUUID(),"BoatPair"+i,"Ferry"+i,FarmType.STANDARD);
                ids.add(farm.getInstanceId());
                if (continueToSummit)
                    test.assertTrue(IslandInstanceSlots.get(server).origin(farm.getInstanceId()).isEmpty(),
                            "Independent farm already had a berth before ticketing");
                var repaired = new CompoundTag();
                repaired.putInt("Donated",7);
                repaired.putBoolean("Fixed",true);
                StardewFarmPersistentData.write(server,p.getUUID(),WillyDockService.PROGRESS,repaired);
                test.assertTrue(WillyDockRooms.enter(p,WillyDockRooms.INSIDE,WillyDockRooms.OUTSIDE),"Repaired dock unavailable");
                PlayerStardewDataAPI.setMoney(p,2*WillyDockService.PRICE);
                p.setPos(Vec3.atBottomCenterOf(machine.south()));
                var hit = new BlockHitResult(Vec3.atCenterOf(machine),Direction.SOUTH,machine,false);
                WillyDockService.interact(new PlayerInteractEvent.RightClickBlock(p,InteractionHand.MAIN_HAND,machine,hit));
                test.assertTrue(p.offer != null,"Ticket machine did not send an offer");
                WillyDockService.confirm(p,p.offer);
            }
        } catch (RuntimeException | Error failure) {
            com.stardew.craft.StardewCraft.LOGGER.error("Preparing the two ferry passengers",failure);
            leave.run();
            throw failure;
        }
        long[] paidAt = {-1};
        test.onEachTick(() -> {
            try {
                if (climb[0] != null) {
                    climb[0].run();
                    return;
                }
                if (paidAt[0] >= 0) {
                    for (var p : passengers) {
                        HutFirstParrot.tick(new PlayerTickEvent.Post(p));
                        if (continueToSummit) p.acknowledgeScene();
                    }
                    if (mainland.getGameTime() - paidAt[0] < 65) return;
                    for (int i=0;i<2;i++) {
                        var ledger = com.stardew.craft.mining.GoldenWalnutData.get(server,ids.get(i));
                        test.assertTrue(ledger.firstParrotFed() && ledger.balance() == 0,"First walnut was not settled in its own farm");
                    }
                    com.stardew.craft.StardewCraft.LOGGER.info("Both ferry passengers harvested their own first bush and fed their treehouse parrot");
                    if (continueToSummit) {
                        climb[0] = fromShoreToSummit(test, passengers, ids, berths, () -> {
                            checkpoint(test, passengers, ids, berths);
                            leave.run();
                            test.succeed();
                        });
                    } else {
                        leave.run();
                        test.succeed();
                    }
                    return;
                }
                for (var p : passengers) WillyDockService.tick(new PlayerTickEvent.Post(p));
                if (passengers.stream().anyMatch(p -> p.serverLevel() == mainland && p.blockPosition().getZ() < 1000)) {
                    test.assertTrue(test.getTick() < 600,"Paid boarding timed out at the mainland");
                    return;
                }
                for (int i=0;i<2;i++) {
                    var p = passengers.get(i);
                    test.assertTrue(PlayerStardewDataAPI.getMoney(p) == WillyDockService.PRICE,"Wrong ticket debit");
                    test.assertTrue(IslandContext.farmInstance(p.serverLevel(),p.blockPosition()).filter(ids.get(i)::equals).isPresent(),
                            "Ticket arrived on another farm's island");
                }
                var a=passengers.get(0);
                var b=passengers.get(1);
                test.assertTrue(a.serverLevel() != b.serverLevel() || !a.blockPosition().equals(b.blockPosition()),"Shared landing");
                boolean ready = true;
                for (var p : passengers) {
                    var level = p.serverLevel();
                    var offset = HutFirstParrot.offset(p);
                    for (var at : java.util.List.of(AuthoredEastJungle.BUSH, HutFirstParrot.PERCH, LeoTreehouseDoor.OUTSIDE)) {
                        var pos = at.offset(offset);
                        var chunk = new net.minecraft.world.level.ChunkPos(pos);
                        if (level.setChunkForced(chunk.x,chunk.z,true))
                            releaseChunks.add(() -> level.setChunkForced(chunk.x,chunk.z,false));
                        if (!level.isPositionEntityTicking(pos)) ready = false;
                    }
                }
                if (!ready) {
                    test.assertTrue(test.getTick() < 530,"Shore and treehouse chunks did not start ticking");
                    return;
                }
                com.stardew.craft.StardewCraft.LOGGER.info("Concurrent ferry tickets passed: two debits of {}, berths {} and {}",
                        WillyDockService.PRICE,a.blockPosition(),b.blockPosition());
                for (var p : passengers) {
                    var level = p.serverLevel();
                    berths.add(p.blockPosition());
                    if (continueToSummit)
                        com.stardew.craft.StardewCraft.LOGGER.info("Paid ticket berth: player {}, farm {}, berth {}, balance {}",
                                p.getUUID(), ids.get(berths.size()-1), p.blockPosition(), PlayerStardewDataAPI.getMoney(p));
                    var offset = HutFirstParrot.offset(p);
                    var bush = AuthoredEastJungle.BUSH.offset(offset);
                    level.getChunkAt(bush);
                    p.setPos(Vec3.atBottomCenterOf(bush.south()));
                    test.assertTrue(AuthoredEastJungle.harvest(p,bush,level.getBlockState(bush)), "First jungle bush is missing or unavailable at " + bush);
                    var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            new net.minecraft.world.phys.AABB(bush).inflate(3), e -> e.getItem().is(com.stardew.craft.item.ModItems.GOLDEN_WALNUT.get()));
                    test.assertTrue(drops.size() == 1,"Expected one walnut on the ground");
                    com.stardew.craft.port.PortJava.getFirst(drops).setNoPickUpDelay();
                    com.stardew.craft.port.PortJava.getFirst(drops).playerTouch(p);
                    var perch = HutFirstParrot.PERCH.offset(offset);
                    level.getChunkAt(perch);
                    p.setPos(Vec3.atBottomCenterOf(perch.south(2)));
                    HutFirstParrot.prepare(level,offset);
                    test.assertTrue(HutFirstParrot.station(level,offset),"Missing treehouse parrot perch at " + perch);
                    p.offer = null;
                    var hit = new BlockHitResult(Vec3.atCenterOf(perch),Direction.SOUTH,perch,false);
                    HutFirstParrot.click(new PlayerInteractEvent.RightClickBlock(p,InteractionHand.MAIN_HAND,perch,hit));
                    test.assertTrue(p.offer != null && HutFirstParrot.confirm(p,p.offer),"Could not feed this island's parrot");
                }
                paidAt[0] = mainland.getGameTime();
            } catch (RuntimeException | Error failure) {
                com.stardew.craft.StardewCraft.LOGGER.error("Settling ferry and first parrot",failure);
                leave.run();
                throw failure;
            }
        });
    }
    /** Reposition from the perch to the mouth, and across the prepared door for the headless passengers.
     * The floor driver positions them on landings, switches and exits; it does not simulate walking the routes. */
    private static Runnable fromShoreToSummit(GameTestHelper test, List<Passenger> passengers, List<UUID> ids,
                                               List<BlockPos> berths, Runnable finished) {
        var level = com.stardew.craft.port.PortJava.getFirst(passengers).server.getLevel(IslandInstanceSlots.DIMENSION);
        var sites = IslandInstanceSlots.get(com.stardew.craft.port.PortJava.getFirst(passengers).server);
        var origins = ids.stream().map(id -> sites.origin(id).orElseThrow()).toList();
        test.assertTrue(!origins.get(0).equals(origins.get(1)), "Ferry passengers share a site");
        for (int i = 0; i < passengers.size(); i++) {
            var p = passengers.get(i);
            var offset = origins.get(i);
            test.assertTrue(level != null && p.serverLevel() == level && offset.offset(WillyDockLanding.FEET).equals(berths.get(i)),
                    "Ticket berth does not match passenger's reserved site");
            test.assertTrue(!p.isSpectator() && !ServerCutsceneTracker.isActive(p.getUUID()), "Treehouse cutscene still owns passenger " + p.getUUID());
            var approach = offset.offset(174, 62, 1801);
            level.getChunkAt(approach);
            p.setPos(Vec3.atBottomCenterOf(approach));
        }
        var dungeon = IslandInstanceGameTests.climb(test, passengers, ids, origins, true, finished);
        long started = test.getTick();
        boolean[] entered = new boolean[2];
        return () -> {
            for (int i = 0; i < passengers.size(); i++) {
                if (entered[i]) continue;
                var p = passengers.get(i);
                var approach = p.blockPosition();
                level.getChunkSource().addRegionTicket(TicketType.POST_TELEPORT, new ChunkPos(approach), 2, p.getId());
                if ((test.getTick() - started) % 100 == 1) {
                    var state = VolcanoPassages.dataAt(level, approach).save(new CompoundTag());
                    com.stardew.craft.StardewCraft.LOGGER.info("Ticket entrance farm {} tick {} spectator {} ticking {} zero {} southFace {} gateStart {}",
                            ids.get(i), test.getTick(), p.isSpectator(), level.isPositionEntityTicking(approach),
                            state.getBoolean("Zero"), state.getInt("SouthFaceZ"), state.getLong("GateStart"));
                }
                test.assertTrue(test.getTick() - started < 600, "Floor zero timed out for farm " + ids.get(i));
                var link = VolcanoPassages.southPortal(p, true);
                VolcanoPassages.tick(new PlayerTickEvent.Post(p));
                if (link == null) continue;
                var arrival = origins.get(i).offset(175, -43, 1796);
                test.assertTrue(sites.owner(BlockPos.containing(link.inside())).filter(ids.get(i)::equals).isPresent()
                        && VolcanoPassages.floorAt(level, arrival) == 0, "Wrong floor-zero portal");
                p.setPos(LeoTreehouseDoor.landing(level, arrival, p).orElseThrow());
                entered[i] = true;
                com.stardew.craft.StardewCraft.LOGGER.info("Ticket floor zero entered: farm {}, position {}", ids.get(i), p.blockPosition());
            }
            if (entered[0] && entered[1]) dungeon.run();
        };
    }

    private static void checkpoint(GameTestHelper test, List<Passenger> passengers, List<UUID> farms, List<BlockPos> berths) {
        var tag = new CompoundTag();
        tag.putUUID("Boot", BOOT);
        tag.putInt("Day", StardewTimeManager.get().getAbsoluteDay());
        var rows = new ListTag();
        for (int i = 0; i < passengers.size(); i++) {
            var p = passengers.get(i);
            var row = new CompoundTag();
            row.putUUID("Player", p.getUUID());
            row.putString("Name", p.getGameProfile().getName());
            row.putUUID("Farm", farms.get(i));
            row.putLong("Berth", berths.get(i).asLong());
            row.putLong("Summit", p.blockPosition().asLong());
            row.putInt("OresBroken", PlayerDataManager.getPlayerData(p).getMineOresBroken());
            rows.add(row);
        }
        tag.put("Passengers", rows);
        test.getLevel().getServer().getCommandStorage().set(COHORT, tag);
        com.stardew.craft.StardewCraft.LOGGER.info("Ticket cohort reached summit and renewed all floors: {}", tag);
    }

    private static void verifyRestart(GameTestHelper test) {
        var server = test.getLevel().getServer();
        var tag = server.getCommandStorage().get(COHORT);
        test.assertTrue(tag.hasUUID("Boot") && !BOOT.equals(tag.getUUID("Boot")), "Missing checkpoint from an earlier server process");
        int day = tag.getInt("Day");
        test.assertTrue(StardewTimeManager.get().getAbsoluteDay() == day, "Calendar did not survive restart");
        var level = java.util.Objects.requireNonNull(server.getLevel(IslandInstanceSlots.DIMENSION));
        var sites = IslandInstanceSlots.get(server);
        var rows = tag.getList("Passengers", Tag.TAG_COMPOUND);
        test.assertTrue(rows.size() == 2 && !rows.getCompound(0).getUUID("Farm").equals(rows.getCompound(1).getUUID("Farm"))
                && !rows.getCompound(0).getUUID("Player").equals(rows.getCompound(1).getUUID("Player")), "Expected two original passengers and farms");
        for (int i = 0; i < rows.size(); i++) {
            var row = rows.getCompound(i);
            UUID id = row.getUUID("Farm");
            test.assertTrue(row.getString("Name").equals("BoatPair" + i), "Original passenger name missing");
            var p = new Passenger(level, row.getUUID("Player"), row.getString("Name"));
            var farm = FarmInstanceRegistry.get(server).getFarmForPlayer(p.getUUID());
            test.assertTrue(farm != null && id.equals(farm.getInstanceId()), "Passenger's farm changed");
            var berth = BlockPos.of(row.getLong("Berth"));
            var summit = BlockPos.of(row.getLong("Summit"));
            test.assertTrue(sites.origin(id).orElseThrow().offset(WillyDockLanding.FEET).equals(berth)
                    && sites.owner(summit).filter(id::equals).isPresent(), "Berth or summit changed ownership");
            var ledger = GoldenWalnutData.get(server, id);
            test.assertTrue(ledger.firstParrotFed() && ledger.isCollected(AuthoredEastJungle.SOURCE), "Bush or parrot progress missing");
            test.assertTrue(PlayerStardewDataAPI.getMoney(p) == WillyDockService.PRICE && WillyDockService.fixed(p),
                    "Fare or repaired dock missing");
            p.setPos(Vec3.atBottomCenterOf(summit));
            test.assertTrue(VolcanoPassages.floorAt(level, summit) == 10, "Summit progress missing");
            var floors = VolcanoPassages.dataAt(level, summit).floors;
            for (int f = 1; f <= 9; f++)
                test.assertTrue(floors.ready(floors.room(f)) && floors.encounterDay(f, Integer.MIN_VALUE) == day,
                        "Missing renewed floor " + f + " for farm " + id);
            var chest = IslandInstanceSlots.summitOffset(summit).offset(VolcanoSummit.REWARD);
            level.getChunkAt(chest);
            var state = level.getBlockState(chest);
            test.assertTrue(state.getBlock() instanceof VolcanoTreasureBlock && state.getValue(VolcanoTreasureBlock.SUMMIT)
                    && level.getBlockEntity(chest) instanceof VolcanoTreasureBlock.Treasure, "Summit reward chest missing");
            test.assertTrue(row.getInt("OresBroken") > 0 && PlayerDataManager.getPlayerData(p).getMineOresBroken() == row.getInt("OresBroken"),
                    "Passenger's mining statistic changed after restart");
            test.assertTrue(PlayerDataManager.getPlayerData(p).hasMailFlag(VolcanoTreasureBlock.PERSONAL_REWARD), "Personal summit claim missing");
            var hit = new BlockHitResult(Vec3.atCenterOf(chest), Direction.UP, chest, false);
            ((VolcanoTreasureBlock) state.getBlock()).useWithoutItem(state, level, chest, p, hit);
            test.assertTrue(p.getInventory().countItem(com.stardew.craft.item.ModItems.PRISMATIC_SHARD.get()) == 0,
                    "Repeat visit awarded another shard after restart");
        }
        com.stardew.craft.StardewCraft.LOGGER.info("Cold ticket cohort verified: {}", tag);
        test.succeed();
    }

    private IslandTicketInstanceGameTests() {}
}
