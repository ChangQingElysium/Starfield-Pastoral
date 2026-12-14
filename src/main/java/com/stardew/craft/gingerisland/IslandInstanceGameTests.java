package com.stardew.craft.gingerisland;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.mine.MineStoneBlock;
import com.stardew.craft.entity.monster.MagmaSpriteEntity;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.mining.GoldenWalnutData;
import com.stardew.craft.monster.StardewMonsterEntity;
import com.stardew.craft.time.StardewTimeManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Requires a server with the production data-pack dimensions loaded. */
@GameTestHolder("stardewcraft_island_instances")
@PrefixGameTestTemplate(false)
public final class IslandInstanceGameTests {
    @GameTest(templateNamespace = "stardewcraft_island_instances", template = "empty", timeoutTicks = 600)
    public static void slingshotHitsOnlyVisitedPalm(GameTestHelper test) {
        var server = test.getLevel().getServer();
        var level = java.util.Objects.requireNonNull(server.getLevel(IslandInstanceSlots.DIMENSION));
        var sites = IslandInstanceSlots.get(server);
        var farms = FarmInstanceRegistry.get(server);
        var owner = UUID.randomUUID();
        var farm = farms.createFarm(owner, "NutOwner", "Palm test", FarmType.STANDARD).getInstanceId();
        var other = NorthPalmWalnut.NUT.offset(sites.reserve(UUID.randomUUID()));
        var nut = NorthPalmWalnut.NUT.offset(sites.reserve(farm));
        var data = GoldenWalnutData.get(server, farm);
        var target = GingerIslandBlocks.get("ginger_slingshot_walnut_target").defaultBlockState()
                .setValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING, Direction.SOUTH);
        var shooter = new FakePlayer(level, new GameProfile(owner, "NutOwner"));
        level.getChunkSource().addRegionTicket(TicketType.POST_TELEPORT, new ChunkPos(nut), 2, shooter.getId());
        test.runAfterDelay(5, () -> {
            try {
                test.assertTrue(level.getBlockState(other) == target && level.getBlockState(nut) == target,
                        "Island generator omitted the slingshot target");
                data.discover(1);
                test.assertTrue(data.beginFirstParrot(0) && data.finishFirstParrot(60), "North gate still locked");
                var from = Vec3.atCenterOf(nut).add(0, -7, 1);
                shooter.setPos(from.add(0, -shooter.getEyeHeight(), 0));
                var shot = new com.stardew.craft.entity.projectile.SlingshotProjectile(level, shooter,
                        new ItemStack(ModItems.SLINGSHOT.get()), new ItemStack(Items.STONE), 10);
                shot.setDeltaMovement(Vec3.atCenterOf(nut).subtract(shot.position()).normalize().scale(60 / 64d));
                test.assertTrue(level.addFreshEntity(shot), "Shot rejected before launch");
                for (int i = 0; i < 14 && !shot.isRemoved(); i++) level.tickNonPassenger(shot);
                test.assertTrue(data.isCollected("TreeNutShot") && level.isEmptyBlock(nut),
                        "Upward shot missed the farm's palm at " + nut + ", ended at " + shot.position());
                test.assertTrue(level.getBlockState(other) == target, "Another farm lost its walnut");
                var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(nut).inflate(2),
                        item -> item.getItem().is(ModItems.GOLDEN_WALNUT.get()));
                test.assertTrue(drops.size() == 1 && WalnutDebris.owner(drops.get(0).getItem()).filter(farm::equals).isPresent(),
                        "Expected one owned walnut, found " + drops);
                drops.get(0).discard();
            } finally {
                level.setBlock(nut, target, 18);
                farms.deleteFarm(owner);
            }
            test.succeed();
        });
    }

    /** Exercise the same incremental installation and summit landing used by a visitor approaching the stairs. */
    @GameTest(templateNamespace = "stardewcraft_island_instances", template = "empty", timeoutTicks = 7200)
    public static void twoFarmVolcanoFloorsAndSummit(GameTestHelper test) {
        var server = test.getLevel().getServer();
        var level = java.util.Objects.requireNonNull(server.getLevel(IslandInstanceSlots.DIMENSION));
        var sites = IslandInstanceSlots.get(server);
        var visitors = new java.util.ArrayList<FakePlayer>();
        var origins = new java.util.ArrayList<BlockPos>();
        var farmIds = new java.util.ArrayList<UUID>();
        for (int i = 0; i < 2; i++) {
            UUID farm = UUID.randomUUID();
            var instance = FarmInstanceRegistry.get(server).createFarm(farm, "VolcanoClimb" + i,
                    "Volcano test " + i, FarmType.STANDARD);
            var ledger = GoldenWalnutData.get(server, instance.getInstanceId());
            ledger.discover(1);
            test.assertTrue(ledger.beginFirstParrot(0) && ledger.finishFirstParrot(60), "Could not unlock north gate");
            farmIds.add(instance.getInstanceId());
            origins.add(sites.reserve(instance.getInstanceId()));
            var player = new FakePlayer(level, new GameProfile(farm, "VolcanoClimb" + i)) {
                // MinecraftForge's fake network listener discards same-dimension teleports.
                @Override public void teleportTo(ServerLevel target, double x, double y, double z,
                        float yaw, float pitch) {
                    setServerLevel(target);
                    moveTo(x, y, z, yaw, pitch);
                }
            };
            player.setPos(Vec3.atBottomCenterOf(origins.get(i).offset(175, -43, 1796)));
            visitors.add(player);
        }
        test.onEachTick(climb(test, visitors, farmIds, origins, false, test::succeed));
    }

    /** Ticket passengers enter the same floor driver with their original identities and berths. */
    static Runnable climb(GameTestHelper test, List<? extends FakePlayer> visitors, List<UUID> farmIds,
                          List<BlockPos> origins, boolean advanceCalendar, Runnable finished) {
        var level = com.stardew.craft.port.PortJava.getFirst(visitors).serverLevel();
        var sites = IslandInstanceSlots.get(level.getServer());
        int firstDay = StardewTimeManager.get().getAbsoluteDay();
        int[] nextFloor = {1,1};
        int[] kills = new int[2];
        MagmaSpriteEntity[] opponents = new MagmaSpriteEntity[2];
        long[] firstSwing = {-1, -1};
        int[] rocks = new int[2];
        int[] opened = new int[2];
        int[] renewal = {1};
        long[] stageStarted = {-1,-1};
        int[] lastStage = {-1,-1};
        boolean[] beganSecond = {false};
        return () -> {
            for (int i = 0; i < visitors.size(); i++) {
                var visitor = visitors.get(i);
                var offset = origins.get(i);
                int floor = nextFloor[i];
                if (advanceCalendar) {
                    int stage = floor > 10 ? 10 + renewal[0] : floor;
                    if (stage != lastStage[i]) {
                        lastStage[i] = stage;
                        stageStarted[i] = test.getTick();
                        com.stardew.craft.StardewCraft.LOGGER.info("Ticket farm {} {} floor {} at tick {}", farmIds.get(i),
                                floor > 10 ? "renewing" : "climbing", floor > 10 ? renewal[0] : floor, test.getTick());
                    }
                    test.assertTrue(test.getTick() - stageStarted[i] < 900, "Timed out at stage " + stage + " for farm " + farmIds.get(i));
                }
                if (floor > 10) continue;
                if (floor == 10) {
                    var progress = VolcanoPassages.dataAt(level,visitor.blockPosition());
                    var ninth = progress.floors.current(progress.floors.room(9));
                    var gate = ninth.origin().offset(ninth.end()).above(5);
                    var button = gate.south(3);
                    var stateAtButton = level.getBlockState(button);
                    test.assertTrue(stateAtButton.getBlock() instanceof VolcanoFloorSwitchBlock, "Missing ninth-floor switch");
                    visitor.setPos(Vec3.atBottomCenterOf(button));
                    visitor.setOnGround(true);
                    stateAtButton.getBlock().stepOn(level,button,stateAtButton,visitor);
                    progress.tickNinthGate(level);
                    if (level.getBlockState(gate).getValue(VolcanoGatePartBlock.PART) != 2) continue;
                    visitor.setPos(Vec3.atBottomCenterOf(ninth.northWarp()));
                    VolcanoPassages.tick(new PlayerTickEvent.Post(visitor));
                    test.assertTrue(VolcanoPassages.floorAt(level,visitor.blockPosition()) == 10, "Ninth-floor exit failed " + offset);
                    test.assertTrue(VolcanoSummit.contains(level, visitor.blockPosition()) && sites.owner(visitor.blockPosition())
                            .filter(farmIds.get(i)::equals).isPresent(), "Summit belongs to another farm");
                    var chest = IslandInstanceSlots.summitOffset(visitor.blockPosition()).offset(VolcanoSummit.REWARD);
                    test.assertTrue(level.getBlockEntity(chest) instanceof VolcanoTreasureBlock.Treasure, "Missing summit reward chest");
                    var state = level.getBlockState(chest);
                    var hit = new BlockHitResult(Vec3.atCenterOf(chest),
                            Direction.UP, chest, false);
                    var shard = BuiltInRegistries.ITEM.get(
                            new ResourceLocation("stardewcraft:prismatic_shard"));
                    var block = (VolcanoTreasureBlock) state.getBlock();
                    block.useWithoutItem(state, level, chest, visitor, hit);
                    block.useWithoutItem(state, level, chest, visitor, hit);
                    test.assertTrue(visitor.getInventory().countItem(shard) == 1, "Summit chest must grant exactly one shard");
                    nextFloor[i]++;
                    continue;
                }
                var floors = VolcanoPassages.dataAt(level, visitor.blockPosition()).floors;
                var room = floors.room(floor);
                if (!floors.prepare(visitor, level, room)) continue;
                var plan = floors.current(room);
                test.assertTrue(VolcanoPassages.floorAt(level, plan.southWarp()) == floor
                        && sites.owner(plan.southWarp()).filter(farmIds.get(i)::equals).isPresent(), "Stair belongs to wrong room");
                test.assertTrue(LeoTreehouseDoor.landing(level, plan.origin().offset(plan.start()).above(5), visitor).isPresent(),
                        "No entry landing on floor " + floor);
                visitor.setPos(Vec3.atBottomCenterOf(plan.origin().offset(plan.start()).above(5)));
                floors.visit(visitor, room);
                var bounds = new AABB(Vec3.atLowerCornerOf(plan.origin()),
                        Vec3.atLowerCornerOf(plan.origin().offset(64,16,64)));
                if (advanceCalendar && kills[i] == 0) {
                    if (opponents[i] == null)
                        opponents[i] = level.getEntitiesOfClass(MagmaSpriteEntity.class, bounds, LivingEntity::isAlive)
                                .stream().findFirst().orElse(null);
                    var enemy = opponents[i];
                    if (enemy != null) {
                        long tick = level.getGameTime();
                        if (firstSwing[i] < 0) firstSwing[i] = tick;
                        test.assertTrue(tick - firstSwing[i] < 400, "Sword combat timed out at " + enemy.blockPosition()
                                + " health " + enemy.getHealth() + " for " + farmIds.get(i));
                        level.getChunkSource().addRegionTicket(TicketType.POST_TELEPORT, new ChunkPos(enemy.blockPosition()), 2, visitor.getId());
                        visitor.setPos(enemy.position().add(0, 0, 1.25));
                        if (!visitor.getMainHandItem().is(ModItems.INFINITY_BLADE.get()))
                            visitor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.INFINITY_BLADE.get()));
                        visitor.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, enemy.getEyePosition());
                        if ((tick - firstSwing[i]) % 10 == 0) {
                            visitor.swing(InteractionHand.MAIN_HAND);
                            visitor.attack(enemy);
                        }
                        if (enemy.isAlive()) continue;
                        test.assertTrue(enemy.getLastHurtByMob() == visitor, "Ferry passenger did not kill the monster");
                        kills[i]++;
                        com.stardew.craft.StardewCraft.LOGGER.info("Ticket monster: player {}, farm {}, floor {}, type {}, position {}",
                                visitor.getUUID(), farmIds.get(i), floor, BuiltInRegistries.ENTITY_TYPE.getKey(enemy.getType()), enemy.blockPosition());
                    }
                } else if (!advanceCalendar) {
                    for (var enemy : level.getEntitiesOfClass(StardewMonsterEntity.class, bounds, LivingEntity::isAlive)) {
                        enemy.setHealth(0);
                        enemy.die(level.damageSources().playerAttack(visitor));
                        kills[i]++;
                    }
                }
                for (var chunk : ChunkPos.rangeClosed(
                        new ChunkPos(plan.origin()), new ChunkPos(plan.origin().offset(63,0,63))).toList()) {
                    for (var pos : java.util.Set.copyOf(level.getChunk(chunk.x,chunk.z).getBlockEntitiesPos())) {
                        var state = level.getBlockState(pos);
                        if (!VolcanoPassages.inside(pos,plan.origin()) || !(state.getBlock() instanceof VolcanoTreasureBlock treasure)
                                || state.getValue(VolcanoTreasureBlock.OPENED)) continue;
                        var hit = new BlockHitResult(Vec3.atCenterOf(pos),
                                Direction.UP, pos, false);
                        treasure.useWithoutItem(state,level,pos,visitor,hit);
                        test.assertTrue(level.getBlockState(pos).getValue(VolcanoTreasureBlock.OPENED), "Farm owner could not open dungeon chest");
                        opened[i]++;
                    }
                }
                if (rocks[i] == 0) {
                    for (var pos : BlockPos.betweenClosed(plan.origin().above(5), plan.origin().offset(63,5,63))) {
                        if (!(level.getBlockState(pos).getBlock() instanceof MineStoneBlock stone)) continue;
                        if (advanceCalendar) {
                            var ore = switch (stone.sourceId()) {
                                case "849" -> ModItems.COPPER_ORE.get();
                                case "850" -> ModItems.IRON_ORE.get();
                                case "VolcanoGoldNode" -> ModItems.GOLD_ORE.get();
                                case "765" -> ModItems.IRIDIUM_ORE.get();
                                default -> null;
                            };
                            if (ore == null) continue;
                            visitor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.IRIDIUM_PICKAXE.get()));
                            visitor.setPos(Vec3.atBottomCenterOf(pos.south()));
                            var stats = PlayerDataManager.getPlayerData(visitor);
                            int before = stats.getMineOresBroken();
                            float energy = stats.getEnergy();
                            test.assertTrue(visitor.gameMode.destroyBlock(pos) && level.isEmptyBlock(pos), "Pickaxe failed at " + pos);
                            test.assertTrue(stats.getMineOresBroken() == before + 1 && stats.getEnergy() < energy, "Ore break did not settle");
                            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                                    new AABB(pos).inflate(1), e -> e.getItem().is(ore));
                            test.assertTrue(!drops.isEmpty(), "Missing ore drop at " + pos);
                            int held = visitor.getInventory().countItem(ore);
                            com.stardew.craft.port.PortJava.getFirst(drops).setNoPickUpDelay();
                            com.stardew.craft.port.PortJava.getFirst(drops).playerTouch(visitor);
                            test.assertTrue(visitor.getInventory().countItem(ore) > held, "Passenger did not collect generated ore");
                            com.stardew.craft.StardewCraft.LOGGER.info("Ticket ore: player {}, farm {}, floor {}, source {}, position {}",
                                    visitor.getUUID(), farmIds.get(i), floor, stone.sourceId(), pos);
                        } else if (!level.destroyBlock(pos, true, visitor)) continue;
                        rocks[i]++;
                        break;
                    }
                }
                visitor.setPos(Vec3.atBottomCenterOf(plan.origin().offset(plan.end()).above(5)));
                nextFloor[i]++;
            }
            if (nextFloor[0] == 11 && nextFloor[1] == 11) {
                int nextDay = firstDay + 1;
                if (advanceCalendar) {
                    var clock = StardewTimeManager.get();
                    if (clock.getAbsoluteDay() == firstDay) clock.advanceDay();
                    test.assertTrue(clock.getAbsoluteDay() == nextDay, "Expected one calendar rollover");
                }
                var left = VolcanoPassages.dataAt(level, visitors.get(0).blockPosition()).floors;
                var right = VolcanoPassages.dataAt(level, visitors.get(1).blockPosition()).floors;
                int floor = renewal[0];
                if (!left.prepare(visitors.get(0), level, left.room(floor), nextDay)) return;
                test.assertTrue(left.encounterDay(floor, Integer.MIN_VALUE) == nextDay, "First farm kept stale floor " + floor);
                if (!beganSecond[0]) {
                    test.assertTrue(right.encounterDay(floor,Integer.MIN_VALUE) == firstDay, "Other farm renewed without a visit");
                    beganSecond[0] = true;
                }
                if (!right.prepare(visitors.get(1), level, right.room(floor), nextDay)) return;
                test.assertTrue(right.encounterDay(floor, Integer.MIN_VALUE) == nextDay, "Second farm kept stale floor " + floor);
                beganSecond[0] = false;
                if (++renewal[0] <= 9) return;
                test.assertTrue(kills[0] > 0 && kills[1] > 0, "Both farms must generate actual enemies");
                test.assertTrue(opened[0] > 0 && opened[1] > 0, "Both ninth floors must supply treasure");
                test.assertTrue(rocks[0] == 1 && rocks[1] == 1, "Both farms must have mineable rock");
                com.stardew.craft.StardewCraft.LOGGER.info("Volcano two-site climb passed: farms {}, offsets {}, mined {}, monsters {}, dungeon chests {}, day rollover and one personal summit reward each",
                        farmIds, origins, java.util.Arrays.toString(rocks), java.util.Arrays.toString(kills), java.util.Arrays.toString(opened));
                finished.run();
            }
        };
    }

    @GameTest(templateNamespace = "stardewcraft_island_instances", template = "empty", timeoutTicks = 1800)
    public static void twoFarmVolcanoEntrances(GameTestHelper test) {
        var server = test.getLevel().getServer();
        var level = java.util.Objects.requireNonNull(server.getLevel(IslandInstanceSlots.DIMENSION));
        var sites = IslandInstanceSlots.get(server);
        var players = new java.util.ArrayList<FakePlayer>();
        var farms = new java.util.ArrayList<UUID>();
        for (int i = 0; i < 2; i++) {
            var farm = UUID.randomUUID();
            farms.add(farm);
            var offset = sites.reserve(farm);
            var player = new FakePlayer(level, new GameProfile(farm, "VolcanoWalk" + i));
            var approach = offset.offset(174, 62, 1801);
            player.setPos(Vec3.atBottomCenterOf(approach));
            level.getChunkAt(approach);
            test.assertTrue(VolcanoPassages.southPortal(player, true) == null, "Unfed parrot allowed entrance");
            var walnuts = GoldenWalnutData.get(server, farm);
            walnuts.discover(1);
            test.assertTrue(walnuts.beginFirstParrot(0) && walnuts.finishFirstParrot(60), "Farm failed to feed parrot");
            players.add(player);
        }
        test.onEachTick(() -> {
            int open = 0;
            for (int i = 0; i < players.size(); i++) {
                var player = players.get(i);
                var offset = sites.origin(farms.get(i)).orElseThrow();
                var link = VolcanoPassages.southPortal(player, true);
                VolcanoPassages.tick(new PlayerTickEvent.Post(player));
                if (link == null) continue;
                var inside = BlockPos.containing(link.inside());
                test.assertTrue(sites.owner(inside).filter(farms.get(i)::equals).isPresent(), "Portal crosses farm boundary");
                test.assertTrue(VolcanoPassages.floorAt(level, inside) == 0, "Missing installed floor zero");
                var arrival = offset.offset(175,-43,1796);
                test.assertTrue(LeoTreehouseDoor.landing(level, arrival, player).isPresent(), "Inside landing obstructed");
                open++;
            }
            if (open == 2) test.succeed();
        });
    }

    @GameTest(templateNamespace = "stardewcraft_island_instances", template = "empty")
    public static void repairedDockResolvesDistinctFarmLandings(GameTestHelper test) {
        var server = test.getLevel().getServer();
        var level = java.util.Objects.requireNonNull(server.getLevel(ModDimensions.STARDEW_VALLEY));
        var farms = FarmInstanceRegistry.get(server);
        var sites = IslandInstanceSlots.get(server);
        var owners = new java.util.ArrayList<UUID>();
        var landings = new java.util.HashSet<GingerIslandArrivalService.Destination>();
        try {
            for (int i = 0; i < 3; i++) {
                UUID owner = UUID.randomUUID();
                owners.add(owner);
                var player = new FakePlayer(level,
                        new GameProfile(owner, "BoatTester" + i));
                var farm = farms.createFarm(owner, "BoatTester" + i, "Island " + i, FarmType.STANDARD);
                var visit = new CompoundTag();
                visit.putUUID("Farm", farm.getInstanceId());
                visit.putString("Source", level.dimension().location().toString());
                player.getPersistentData().put("stardewcraft_willy_dock_visit", visit);
                player.setPos(Vec3.atBottomCenterOf(WillyDockRooms.INSIDE));
                var landing = GingerIslandArrivalService.resolve(player, GingerIslandArrivalService.ArrivalKind.BOAT).orElseThrow();
                if (landing.dimension().equals(IslandInstanceSlots.DIMENSION.location())) {
                    test.assertTrue(sites.claim(farm.getInstanceId(), landing.feet()), "Could not claim resolved quay");
                    for (var other : landings) test.assertTrue(!landing.dimension().equals(other.dimension())
                            || !landing.feet().equals(other.feet()), "Boats from different farms share one physical quay");
                }
                var target = landing.level(server);
                target.getChunkAt(landing.feet());
                test.assertTrue(GingerIslandArrivalService.isUsable(player, landing), "Ticket recheck rejected own quay " + landing);
                landings.add(landing);
            }
            test.assertTrue(landings.stream().filter(d -> d.dimension().equals(IslandInstanceSlots.DIMENSION.location())).count() >= 2,
                    "Subsequent farms reused the legacy quay");
        } finally {
            owners.forEach(farms::deleteFarm);
        }
        test.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_island_instances", template = "empty")
    public static void islandTerrainAndStorageAreIndependent(GameTestHelper test) {
        var server=test.getLevel().getServer();
        var level=java.util.Objects.requireNonNull(server.getLevel(IslandInstanceSlots.DIMENSION));
        var registry=IslandInstanceSlots.get(server);
        UUID a=UUID.randomUUID(),b=UUID.randomUUID();
        var first=registry.reserve(a);
        var second=registry.reserve(b);
        var saved=registry.save(new CompoundTag());
        var restored=IslandInstanceSlots.load(saved,server.registryAccess());
        test.assertTrue(first.equals(restored.origin(a).orElseThrow()) && second.equals(restored.origin(b).orElseThrow()),
                "Island addresses changed on serialization");
        var dock=WillyDockLanding.FEET;
        for (var offset : List.of(first,second)) {
            var feet=offset.offset(dock);
            test.assertTrue(WillyRepairNight.safeFeet(level,feet),"Missing initial _1 dock at "+feet);
            test.assertTrue(IslandInstanceSlots.local(feet).equals(dock),"Wrong local coordinates");
        }
        test.assertTrue(!registry.claim(b,first.offset(dock)),"Farm B claimed occupied terrain");
        var local=new BlockPos(251,51,1893);
        var left=first.offset(local);
        var right=second.offset(local);
        var generator = level.getChunkSource().getGenerator();
        for (var at : List.of(left, right)) {
            var column = generator.getBaseColumn(at.getX(), at.getZ(), level, level.getChunkSource().randomState());
            for (int y = 48; y < 60; y++) {
                var actual = level.getBlockState(at.atY(y));
                test.assertTrue(actual == column.getBlock(y), "Decoration changed interior at " + at.atY(y));
            }
        }
        test.assertTrue(level.getBlockState(left)==level.getBlockState(right),"Starting interiors disagree");
        var barrel=Blocks.BARREL.defaultBlockState();
        level.setBlockAndUpdate(left,barrel); level.setBlockAndUpdate(right,barrel);
        var one=(BarrelBlockEntity)level.getBlockEntity(left);
        var two=(BarrelBlockEntity)level.getBlockEntity(right);
        one.setItem(0,new ItemStack(Items.DIAMOND,3));
        test.assertTrue(!two.getItem(0).is(Items.DIAMOND),"Inventory leaked across islands");
        test.assertTrue(IslandContext.farmInstance(level,left).filter(a::equals).isPresent()
                && IslandContext.farmInstance(level,right).filter(b::equals).isPresent(),"Physical islands lost ownership");
        var stone=first.offset(dock).east(2);
        level.setBlockAndUpdate(stone,Blocks.GOLD_BLOCK.defaultBlockState());
        test.assertTrue(!level.getBlockState(second.offset(dock).east(2)).is(Blocks.GOLD_BLOCK),
                "Terrain leaked across islands");
        test.succeed();
    }

}
