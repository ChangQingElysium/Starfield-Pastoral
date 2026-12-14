package com.stardew.craft.gingerisland;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import java.util.List;
import java.util.UUID;
import java.util.Optional;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_volcano_party")
@PrefixGameTestTemplate(false)
public final class VolcanoPartyGameTests {
    @GameTest(template = "empty")
    public static void bucketsCannotEmptyInTheVolcano(GameTestHelper test) {
        var level = test.getLevel().getServer().getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
        test.assertTrue(level != null, "Missing valley");
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "VolcanoBucket"));
        var target = VolcanoPassages.ZERO.offset(24, 12, 24);
        var before = level.getBlockState(target);
        var stairs = net.minecraft.world.level.block.Blocks.OAK_STAIRS.defaultBlockState();
        try {
            level.setBlockAndUpdate(target, stairs);
            for (var item : List.of(net.minecraft.world.item.Items.WATER_BUCKET, net.minecraft.world.item.Items.SALMON_BUCKET)) {
                var bucket = (net.minecraft.world.item.BucketItem) item;
                test.assertTrue(!bucket.emptyContents(player, level, target, null)
                        && level.getBlockState(target) == stairs, "Water bucket can waterlog a volcano cell");
            }
        } finally {
            level.setBlockAndUpdate(target, before);
        }
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void eachVolcanoGenerationRetiresOnlyItsOldEnemies(GameTestHelper test) {
        var level = test.getLevel();
        var origin = test.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1));
        var old = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
        var current = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
        var unrelated = net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
        var visitors = List.of(old, current, unrelated);
        for (var mob : visitors) {
            mob.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(origin.above()));
            level.addFreshEntity(mob);
        }
        old.getPersistentData().putInt(VolcanoEncounters.BORN_DAY, 13);
        current.getPersistentData().putInt(VolcanoEncounters.BORN_DAY, 14);
        var encounters = new VolcanoEncounters();
        encounters.plannedBirths = new int[0];
        encounters.sourceMarks = true;
        try {
            var start = net.minecraft.core.BlockPos.ZERO;
            encounters.update(level, origin, 0, start, start, "zero", 14, false);
            test.assertTrue(old.isRemoved() && !current.isRemoved() && !unrelated.isRemoved(),
                    "New generation retained yesterday's monster or removed an unrelated entity");
        } finally {
            visitors.forEach(net.minecraft.world.entity.Entity::discard);
        }
        test.succeed();
    }

    /** Load a saved floor-five fixture and use the normal resident-spawning path for a shop transaction. */
    public static void visitSupplyShop(GameTestHelper h, java.util.function.Consumer<VolcanoMerchantEntity> visit) {
        var level = h.getLevel();
        var stand = VolcanoMerchantEntity.STAND;
        var chunk = new net.minecraft.world.level.ChunkPos(stand);
        boolean forced = level.setChunkForced(chunk.x, chunk.z, true);
        var visited = new java.util.concurrent.atomic.AtomicBoolean();
        h.onEachTick(() -> {
            if (visited.get() || (!level.isNaturalSpawningAllowed(stand) && h.getTick() < 390)) return;
            visited.set(true);
            var oldRooms = VolcanoPassages.dataAt(level, stand);
            var fixture = new VolcanoPassages();
            var tag = new net.minecraft.nbt.CompoundTag();
            var floor = new net.minecraft.nbt.CompoundTag();
            floor.putBoolean("Ready", true);
            tag.put("Floor5", floor);
            fixture.floors.load(tag);
            var bounds = new net.minecraft.world.phys.AABB(stand).inflate(2);
            var residents = level.getEntitiesOfClass(VolcanoMerchantEntity.class, bounds);
            try {
                h.assertTrue(level.isNaturalSpawningAllowed(stand), "Supply room chunk never started ticking");
                level.getDataStorage().set("ginger_volcano_rooms", fixture);
                VolcanoMerchantEntity.visit(level, net.minecraft.core.BlockPos.ZERO);
                var merchant = com.stardew.craft.port.PortJava.getFirst(level.getEntitiesOfClass(VolcanoMerchantEntity.class, bounds));
                visit.accept(merchant);
            } finally {
                for (var merchant : level.getEntitiesOfClass(VolcanoMerchantEntity.class, bounds))
                    if (!residents.contains(merchant)) merchant.discard();
                level.getDataStorage().set("ginger_volcano_rooms", oldRooms);
                if (forced) level.setChunkForced(chunk.x, chunk.z, false);
            }
        });
    }

    /** Exercise death settlement with every possible birth roll, including repeats and rare scrolls. */
    @GameTest(templateNamespace = "stardewcraft_volcano_party", template = "empty")
    public static void allVolcanoBirthDropsReachTheWorld(GameTestHelper test) {
        var level = test.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "VolcanoHunter"));
        var position = net.minecraft.world.phys.Vec3.atBottomCenterOf(test.absolutePos(new net.minecraft.core.BlockPos(2, 3, 2)));
        int entries = 0;
        for (String species : List.of("lava_lurk", "magma_sprite", "magma_sparker", "false_magma_cap",
                "hot_head", "magma_duggy", "tiger_slime", "dwarvish_sentry")) {
            var monster = (com.stardew.craft.monster.StardewMonsterEntity) com.stardew.craft.event.MineMonsterSpawnHandler
                    .spawnConfiguredMonster(level, species, position, 0, 6);
            test.assertTrue(monster != null && monster.initialized(), "Spawn failed for " + species);
            var saved = monster.saveWithoutId(new net.minecraft.nbt.CompoundTag());
            var state = saved.getCompound("MonsterRuntime");
            var table = state.getList("DropTable", net.minecraft.nbt.Tag.TAG_COMPOUND);
            var expected = new java.util.HashMap<String, Integer>();
            var birthRoll = new net.minecraft.nbt.ListTag();
            for (int i = 0; i < table.size(); i++) {
                String item = table.getCompound(i).getString("Item");
                birthRoll.add(net.minecraft.nbt.StringTag.valueOf(item));
                expected.merge(item.equals("-4") ? "stardewcraft:coal" : item, 1, Integer::sum);
            }
            entries += table.size();
            state.put("BornDrops", birthRoll);
            monster.readAdditionalSaveData(saved);
            monster.setHealth(0);
            monster.die(level.damageSources().playerAttack(player));
            var items = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    monster.getBoundingBox().inflate(2));
            var actual = new java.util.HashMap<String, Integer>();
            for (var item : items) {
                var stack = item.getItem();
                String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
                actual.merge(id, stack.getCount(), Integer::sum);
                if (species.equals("lava_lurk")) {
                    var tag = item.getPersistentData();
                    test.assertTrue(tag.hasUUID("LavaLurkRecipient") && tag.getUUID("LavaLurkRecipient").equals(player.getUUID()),
                            "Lava Lurk loot lost its recipient");
                }
                item.discard();
            }
            expected.forEach((id, count) -> test.assertTrue(actual.getOrDefault(id, 0) >= count,
                    species + " failed to drop " + id + " x" + count + " actual " + actual));
            monster.discard();
        }
        test.assertTrue(entries == 41, "Unexpected number of base drop entries: " + entries);
        test.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_volcano_party", template = "empty")
    public static void sourceTerrainRandomTraces(GameTestHelper test) {
        // Original Layouts.png + TMX Paths, System.Random, and GenerateWalls in a separate C# process.
        var traces = java.util.Map.of(
                "layout_27_daily2ne51c977d", new int[]{1854421858,306912422,1579212572,921659166},
                "layout_11_daily2maa991e3d", new int[]{1223568887,2122214082,170366086,1560757056},
                "nine_machinery_daily2m33ae104a", new int[]{794820515,2034239068,909435754,204285724});
        for (var entry : traces.entrySet()) {
            for (int repeat=0; repeat<2; repeat++) {
                var rng = VolcanoDailyPieces.beforeDirt(entry.getKey());
                for (int expected : entry.getValue()) {
                    int actual = rng.nextInt(Integer.MAX_VALUE);
                    test.assertTrue(actual == expected, entry.getKey()+" before dirt expected "+expected+" got "+actual);
                }
            }
        }
        record RoomTrace(String name, int dirtHash, int[] burrows, int[] switches, int[] following) {}
        var rooms = List.of(
                new RoomTrace("layout_27_daily2ne51c977d", -2129125794, new int[]{}, new int[]{}, new int[]{1625290216,60157360,563626144}),
                new RoomTrace("layout_11_daily2maa991e3d", 1561451916, new int[]{}, new int[]{}, new int[]{2042919162,1896947230,765501537}),
                new RoomTrace("layout_2_daily2n9ceb0b1", -1114674793, new int[]{3356,3023}, new int[]{497,2563}, new int[]{501547490,1469303838,332011215}),
                new RoomTrace("layout_52_daily2m196a9610", -798191862, new int[]{3504,1904}, new int[]{2953}, new int[]{2143026135,164457542,838861482}),
                new RoomTrace("nine_machinery_daily2m33ae104a", 1086, new int[]{}, new int[]{2340,2851,1960}, new int[]{877424956,897010852,1659883982}));
        for (var room : rooms) {
            var name = room.name();
            test.assertTrue(java.util.Arrays.hashCode(VolcanoDailyPieces.dirt(name).stream().toArray()) == room.dirtHash(),
                    "Source dirt mask changed in "+name);
            test.assertTrue(java.util.Arrays.equals(VolcanoDailyPieces.burrows(name).stream().mapToInt(Integer::intValue).toArray(),
                    room.burrows()), "Source Duggy positions changed in "+name);
            var buttons = VolcanoDailyPieces.switches(name).stream().mapToInt(p -> p.getX()+64*p.getZ()).toArray();
            test.assertTrue(java.util.Arrays.equals(buttons,room.switches()), "Source door switches changed in "+name);
            var rng = VolcanoDailyPieces.beforeEntities(name);
            for (int value : room.following())
                test.assertTrue(rng.nextInt() == value, "Source RNG diverged before GenerateEntities in "+name);
        }
        test.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_volcano_party", template = "empty", timeoutTicks = 1200)
    public static void dailyRoomsLoadWithBothOrientations(GameTestHelper test) throws java.io.IOException {
        var resources=test.getLevel().getServer().getResourceManager();
        long seed=194783;
        var bones=new java.util.HashSet<Integer>();
        var partialBones=new java.util.HashSet<Integer>();
        for (var base : VolcanoLayouts.ALL) {
            if (base.index()==0 || base.index()==31) continue;
            int floor=base.index()==30 ? 9 : 6;
            var orientations=new java.util.HashSet<Boolean>();
            for (int day=1;day<=160;day++) {
                String name=VolcanoDailyPieces.draw(base,seed,floor,day);
                var plan=VolcanoDailyPieces.plan(name);
                boolean flip=VolcanoDailyPieces.mirrored(name);
                boolean newOrientation=orientations.add(flip);
                if (!newOrientation && (plan.looseTeeth().isEmpty() || bones.contains(base.index()) && partialBones.contains(base.index()))) continue;
                var buttons=VolcanoLayouts.chooseSwitches(plan,seed,floor,day);
                var room=VolcanoRoomTemplates.readFloor(resources,name,buttons);
                var roll = new VolcanoMinerals.Roll(seed,floor,day,0,1,true,true,true,true,false,true);
                VolcanoMinerals.populate(room,plan,roll);
                var palette=room.getList("palette",net.minecraft.nbt.Tag.TAG_COMPOUND);
                var cells=new java.util.HashMap<net.minecraft.core.BlockPos,String>();
                boolean skull=false;
                boolean rib=false;
                for (var raw : room.getList("blocks",net.minecraft.nbt.Tag.TAG_COMPOUND)) {
                    var cell=(net.minecraft.nbt.CompoundTag)raw;
                    var pos=cell.getList("pos",net.minecraft.nbt.Tag.TAG_INT);
                    var at=new net.minecraft.core.BlockPos(pos.getInt(0),pos.getInt(1),pos.getInt(2));
                    var state=palette.getCompound(cell.getInt("state"));
                    String id=state.getString("Name");
                    test.assertTrue(cells.put(at,id)==null,"Duplicated cell "+name+" "+at);
                    skull |= id.endsWith("volcano_dragon_skull");
                    rib |= id.endsWith("volcano_bone_spike");
                }
                boolean mushroom = base.index() >= 32 && base.index() <= 34;
                boolean ordinary = base.index() < 32 || base.index() > 37;
                var expected = new VolcanoMinerals(plan,roll).generate(plan,ordinary,mushroom);
                long projectedOres = cells.values().stream().filter(id -> id.startsWith("stardewcraft:mine_stone_")
                        || id.equals("stardewcraft:forage_magma_cap")).count();
                test.assertTrue(projectedOres == java.util.Arrays.stream(expected.nodes()).filter(id -> id != 0).count(),
                        "A 3D obstruction removed a source ore or forage in "+name);
                test.assertTrue(expected.births().size() == room.getIntArray("VolcanoPopulation").length,
                        "A 3D obstruction removed a source monster in "+name);
                for (int birth : room.getIntArray("VolcanoPopulation")) {
                    var at = new net.minecraft.core.BlockPos(birth & 63, 5, (birth >> 6) & 63);
                    test.assertTrue("minecraft:air".equals(cells.get(at)), "Ore or furniture blocks a planned monster at " + at);
                }
                if (skull) bones.add(base.index());
                if (rib && !skull && !plan.looseTeeth().isEmpty()) partialBones.add(base.index());
                for (var at : plan.looseTeeth())
                    test.assertTrue("stardewcraft:loose_dragon_tooth".equals(cells.get(at)), "Blocked tooth "+name+" "+at);
                for (var at : buttons)
                    test.assertTrue("stardewcraft:ginger_volcano_floor_switch".equals(cells.get(at)), "Missing switch "+name+" "+at);
                if (base.index()==30) {
                    var gate=plan.end().above(5);
                    test.assertTrue("stardewcraft:volcano_return_gate".equals(cells.get(gate)), "Ninth gate missing");
                    test.assertTrue("stardewcraft:volcano_return_gate".equals(cells.get(gate.above().west())), "Ninth panel missing");
                }
                if (orientations.size()==2 && bones.contains(base.index()) && partialBones.contains(base.index())) break;
            }
            test.assertTrue(orientations.size()==2,"Missing orientation "+base.name());
        }
        test.assertTrue(bones.containsAll(List.of(2,3,4,9,10,11,12,13,16,22,24,28,43,45,49,50,52,54)), "Missing 16-cell skeleton in "+bones);
        test.assertTrue(!partialBones.isEmpty(),"Eight-cell bone beds never spawned");
        test.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_volcano_party", template = "empty")
    @SuppressWarnings("unchecked")
    public static void separateOnlineFarmers(GameTestHelper test) throws ReflectiveOperationException {
        var level = test.getLevel();
        var server = level.getServer();
        var farms = FarmInstanceRegistry.get(server);
        var host = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "VolcanoHost"));
        var mate = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "VolcanoMate"));
        var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "VolcanoOther"));
        var farm = farms.createFarm(host.getUUID(), "Host", "A", FarmType.STANDARD);
        var otherFarm = farms.createFarm(other.getUUID(), "Other", "B", FarmType.STANDARD);
        var field = PlayerList.class.getDeclaredField("players");
        field.setAccessible(true);
        var online = (List<ServerPlayer>) field.get(server.getPlayerList());
        try {
            test.assertTrue(farms.addMember(host.getUUID(), mate.getUUID()), "Could not join farm A");
            online.addAll(List.of(host, mate, other));
            var island = Optional.of(farm.getInstanceId());
            test.assertTrue(IslandContext.onlineFarmers(server, Optional.empty()).isEmpty(), "Unbound island used server-wide modifiers");
            test.assertTrue(IslandContext.onlineFarmers(server, island).equals(List.of(host, mate)), "Cross-farm modifier or missing member");
            test.assertTrue(IslandContext.onlineFarmers(server, Optional.of(otherFarm.getInstanceId())).equals(List.of(other)), "Farm B used farm A's party");
            online.remove(host);
            test.assertTrue(IslandContext.onlineFarmers(server, island).equals(List.of(mate)), "Offline owner counted");
            online.remove(mate);
            test.assertTrue(IslandContext.onlineFarmers(server, island).isEmpty(), "Unrelated online farm counted");
        } finally {
            online.removeAll(List.of(host, mate, other));
            farms.deleteFarm(other.getUUID());
            farms.deleteFarm(host.getUUID());
        }
        test.succeed();
    }
}
