package com.stardew.craft.farm;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.building.runtime.BuildingProtection;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload;
import com.stardew.craft.network.payload.OpenRobinMenuPayload;
import com.stardew.craft.npc.runtime.NpcCentralMovementService;
import com.stardew.craft.npc.runtime.NpcDialogueEventData;
import com.stardew.craft.npc.runtime.NpcInteractionService;
import com.stardew.craft.npc.runtime.NpcSpawnManager;
import com.stardew.craft.shop.RobinService;
import com.stardew.craft.mining.StructureLoader;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public class FarmhouseExteriorGameTests {
    @GameTest(batch = "authored_farmhouse_exterior", timeoutTicks = 1800, templateNamespace = "stardewcraft_farmhouse_exterior", template = "empty")
    public static void authoredFarmhouseExteriorRepairsOldShell(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var registry = FarmInstanceRegistry.get(level.getServer());
        var owner = UUID.randomUUID();
        var farm = registry.createFarm(owner, "Exterior test", "Workshop façades", FarmType.STANDARD);
        var chunks = java.util.Set.copyOf(FarmhouseExterior.siteChunks(farm));
        // Earlier suites leave a long chunk-save queue behind every farm they created. Hold the site and load it
        // with its entity-ticking ring now, so the wait below measures the exterior and not disk IO.
        FarmhouseRenovation.prepareSite(level, chunks);
        for (var chunk : chunks) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
            level.getChunk(chunk.x + dx, chunk.z + dz);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(FarmhouseRenovation.prepareSite(level, chunks),
                "Wait for saved occupants at the whole exterior")).thenExecute(() -> {
            h.assertTrue(StructureLoader.loadAndPlaceFarmSchematicWithResult(level,
                    farm.getFarmLayout().schematic(), farm.getOrigin()), "Load the generated farm");
            farm.markInitialized();
            var door = FarmhousePlans.frontDoor(farm);
            var eastBrick = door.offset(8, 1, -4);
            var rearBrick = door.offset(-11, 1, -12);
            var westWall = door.offset(-12, 2, -10);
            var shedInWall = door.offset(-12, 1, -7);
            var gapInWall = door.offset(-12, 2, -6);
            var westRoof = door.offset(-12, 7, -4);
            var displacedSlope = door.offset(-10, 7, -4);
            var originalSlope = door.offset(-6, 7, -5);
            var oldSlopeState = level.getBlockState(originalSlope);
            var oldSlope = (com.stardew.craft.templates.TemplateBlockEntity) level.getBlockEntity(originalSlope);
            var oldMaterial = oldSlope.material();
            var oldFill = oldSlope.fillMaterial();
            h.assertTrue(level.getBlockState(eastBrick).is(Blocks.BRICKS) && level.getBlockState(rearBrick).is(Blocks.BRICKS),
                    "The brick return starts present on both sides of the starter layout");
            var stockShed = level.getBlockState(shedInWall);
            h.assertTrue(stockShed.is(Blocks.CAMPFIRE) && level.isEmptyBlock(gapInWall),
                    "The starter wood pile occupies part of the future wall");
            h.assertTrue(FarmhouseExterior.update(level, farm, 0, 1, true), "Install authored stage one");
            assertCompleteExterior(h, level, door, 1);
            BuildingProtection.internal(() -> {
                level.setBlock(door.offset(-7,2,-6), com.stardew.craft.block.ModBlocks.WOOD_BUNDLE.get().defaultBlockState(), 18);
                level.setBlock(door.offset(-3,0,-5), Blocks.SPRUCE_STAIRS.defaultBlockState(), 18);
                level.setBlock(door.offset(5,2,-1), Blocks.AIR.defaultBlockState(), 18);
            });
            h.assertTrue(FarmhouseExterior.restoreAuthoredExterior(level, farm, 1, 1), "Rebuild mixed first upgrade");
            assertCompleteExterior(h, level, door, 1);
            h.assertTrue(level.isEmptyBlock(eastBrick) && level.getBlockState(rearBrick).is(Blocks.GRANITE)
                    && level.getBlockState(westWall).is(Blocks.BIRCH_PLANKS)
                    && level.getBlockState(door.offset(3, 7, -9)).is(Blocks.CAMPFIRE)
                    && !level.getBlockState(door.offset(5, 7, -9)).is(Blocks.CAMPFIRE)
                    && !level.getBlockState(door.offset(0, 11, -1)).is(Blocks.COBWEB)
                    && net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(door.offset(-13, 6, -4)).getBlock())
                    .getPath().equals("material_template_slab"),
                    "Stage one follows the workshop side walls and eaves");
            var roofPocket = door.offset(3, 9, -2);
            var drop = new ItemEntity(level, roofPocket.getX() + .5, roofPocket.getY() + .5,
                    roofPocket.getZ() + .5, new ItemStack(Items.STICK));
            h.assertTrue(level.isEmptyBlock(roofPocket) && level.addFreshEntity(drop),
                    "Reproduce a loose item in the stage-one roof pocket");
            h.assertTrue(FarmhouseExterior.update(level, farm, 1, 2, true)
                    && level.isEmptyBlock(rearBrick) && level.getBlockState(westWall).is(Blocks.STRIPPED_MANGROVE_WOOD)
                    && level.getBlockState(shedInWall).is(Blocks.OAK_PLANKS)
                    && level.getBlockState(gapInWall).is(Blocks.OAK_PLANKS)
                    && level.getBlockState(westRoof).getBlock() instanceof com.stardew.craft.templates.SmartRoofTemplateBlock
                    && level.getBlockState(door).is(Blocks.OAK_DOOR)
                    && level.getBlockState(door.offset(5, 7, -9)).is(Blocks.CAMPFIRE)
                    && !level.getBlockState(door.offset(3, 7, -9)).is(Blocks.CAMPFIRE)
                    && !level.isEmptyBlock(roofPocket) && drop.isAlive(),
                    "Stage two replaces the rear return and connects the roof without deleting the loose item");
            assertCompleteExterior(h, level, door, 2);
            drop.discard();

            BuildingProtection.internal(() -> {
                level.setBlockAndUpdate(eastBrick, Blocks.BRICKS.defaultBlockState());
                level.setBlockAndUpdate(shedInWall, stockShed);
                level.setBlockAndUpdate(gapInWall, Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(displacedSlope, oldSlopeState);
                var stale = (com.stardew.craft.templates.TemplateBlockEntity) level.getBlockEntity(displacedSlope);
                stale.setMaterial(oldMaterial);
                stale.setFillMaterial(oldFill);
                level.setBlockAndUpdate(westRoof, Blocks.CHEST.defaultBlockState());
            });
            var stored = (net.minecraft.world.Container) level.getBlockEntity(westRoof);
            stored.setItem(0, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
            h.assertTrue(FarmhouseExterior.restoreAuthoredExterior(level, farm, 2, 2)
                    && level.isEmptyBlock(eastBrick) && level.isEmptyBlock(displacedSlope)
                    && level.getBlockState(shedInWall).is(Blocks.OAK_PLANKS)
                    && level.getBlockState(gapInWall).is(Blocks.OAK_PLANKS)
                    && level.getBlockEntity(westRoof) == stored && stored.getItem(0).getCount() == 3,
                    "Repair old finished façades without replacing a player's stocked chest");
            com.stardew.craft.StardewCraft.LOGGER.info("[FARMHOUSE-SHELL] Authored walls and roofs at both stages, legacy masonry and slope removal, and stocked chest preservation passed");
        }).thenExecute(() -> {
            registry.deleteFarm(owner);
        }).thenSucceed();
    }

    @GameTest(batch = "farmhouse_window_finishes", timeoutTicks = 1800, templateNamespace = "stardewcraft_farmhouse_exterior", template = "empty")
    public static void farmhouseWindowFinishesFollowAllFourWalls(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var registry = FarmInstanceRegistry.get(level.getServer());
        var homes = FarmhouseUpgrades.get(level.getServer());
        var types = java.util.List.of(FarmType.FOREST, FarmType.RIVERLAND, FarmType.HILLTOP, FarmType.WILDERNESS);
        var farms = types.stream().map(type -> registry.createFarm(UUID.randomUUID(), "Window test", type.name(), type)).toList();
        var chunks = new java.util.HashSet<net.minecraft.world.level.ChunkPos>();
        for (var farm : farms) {
            bindTestHouse(farm, farm.getFarmType() == FarmType.RIVERLAND);
            chunks.addAll(net.minecraft.world.level.ChunkPos.rangeClosed(
                    new net.minecraft.world.level.ChunkPos(FarmhouseInterior.position(farm, 0, 0, -1)),
                    new net.minecraft.world.level.ChunkPos(FarmhouseInterior.position(farm, 28, 0, 9))).toList());
        }
        h.startSequence().thenWaitUntil(() -> awaitChunkWork(h, FarmhouseRenovation.prepareSite(level, chunks), "Load four themed rooms"))
                .thenExecute(() -> {
                    var roots = java.util.List.of(new BlockPos(9, 2, 1), new BlockPos(16, 2, 3), new BlockPos(13, 2, 7), new BlockPos(7, 2, 4));
                    var faces = java.util.List.of(net.minecraft.core.Direction.SOUTH, net.minecraft.core.Direction.WEST,
                            net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.EAST);
                    for (var farm : farms) {
                        h.assertTrue(FarmhouseInterior.prepare(level, farm), "Install " + farm.getFarmType());
                        if (farm.getFarmType() == FarmType.WILDERNESS) {
                            h.assertTrue(level.getBlockState(FarmhouseInterior.position(farm, 7, 2, 1)).is(ModBlocks.BOARDED_WINDOW.get())
                                            && level.getBlockState(FarmhouseInterior.position(farm, 16, 2, 1)).is(ModBlocks.ORNATE_WINDOW.get()),
                                    "Wilderness retains the north wall's two source windows");
                        }
                        for (int face = 0; face < roots.size(); face++) {
                            // Wilderness's source north wall uses two separate windows and replaces the generic one with other furniture.
                            if (face == 0 && farm.getFarmType() == FarmType.WILDERNESS) continue;
                            var at = FarmhouseInterior.position(farm, roots.get(face));
                            var expected = switch (farm.getFarmType()) {
                                case FOREST -> ModBlocks.CARVED_WINDOW.get();
                                case RIVERLAND -> ModBlocks.PORTHOLE.get();
                                case HILLTOP -> ModBlocks.METAL_WINDOW.get();
                                case WILDERNESS -> face == 3 ? ModBlocks.BOARDED_WINDOW.get() : ModBlocks.ORNATE_WINDOW.get();
                                default -> throw new IllegalStateException();
                            };
                            var state = level.getBlockState(at);
                            h.assertTrue(state.is(expected) && state.getValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING)
                                    == FarmhouseInterior.rotation(farm).rotate(faces.get(face)), "Incorrect " + farm.getFarmType() + " window at " + roots.get(face));
                            var window = (com.stardew.craft.block.decor.MapDecorStaticBlock) expected;
                            h.assertTrue(window.placementPositions(at, state.getValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING)).contains(at.above())
                                    ? level.getBlockState(at.above()).is(expected) : level.isEmptyBlock(at.above()), "Window upper cell at " + at);
                        }
                    }
                    var forest = farms.getFirst();
                    var south = FarmhouseInterior.position(forest, roots.get(2));
                    BuildingProtection.internal(() -> level.removeBlock(south, false));
                    homes.setFinishedWindows(forest.getInstanceId(), -1);
                    h.assertTrue(FarmhouseInterior.prepare(level, forest) && level.isEmptyBlock(south), "Migration restored a removed window");
                    h.assertTrue(FarmhouseFloorPlan.apply(level, forest, 0, 1, true), "A themed window blocked the kitchen upgrade");
                    homes.setLayout(forest.getInstanceId(), 1);
                    h.assertTrue(FarmhouseInterior.prepare(level, forest)
                                    && level.isEmptyBlock(FarmhouseInterior.position(forest, roots.getLast()))
                                    && level.getBlockState(FarmhouseInterior.position(forest, 1, 2, 6)).is(ModBlocks.CARVED_WINDOW.get()),
                            "The old side window must retire and the new kitchen window must match");
                }).thenSucceed();
    }

    @GameTest(batch = "pet_underground_farmhouse", timeoutTicks = 1800, templateNamespace = "stardewcraft_farmhouse_exterior", template = "empty")
    public static void petsUseTheInstalledUndergroundFarmhouse(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var registry = FarmInstanceRegistry.get(level.getServer());
        var farm = registry.createFarm(UUID.randomUUID(), "Pet house", "Pet house", FarmType.STANDARD);
        bindTestHouse(farm, false);
        var outside = FarmhouseInterior.position(farm, 10, 0, 5).atY(farm.getSpawnPoint().getY());
        var chunks = new java.util.HashSet<net.minecraft.world.level.ChunkPos>();
        chunks.add(new net.minecraft.world.level.ChunkPos(outside));
        chunks.addAll(net.minecraft.world.level.ChunkPos.rangeClosed(
                new net.minecraft.world.level.ChunkPos(FarmhouseInterior.position(farm, 0, 0, 0)),
                new net.minecraft.world.level.ChunkPos(FarmhouseInterior.position(farm, 28, 0, 9))).toList());
        h.startSequence().thenWaitUntil(() -> awaitChunkWork(h, FarmhouseRenovation.prepareSite(level, chunks), "Load pet's new house"))
                .thenExecute(() -> {
                    h.assertTrue(FarmhouseInterior.prepare(level, farm), "Install pet's farmhouse");
                    BuildingProtection.internal(() -> level.setBlockAndUpdate(outside.below(), Blocks.OAK_PLANKS.defaultBlockState()));
                    var time = StardewTimeManager.get();
                    int previousTime = time.getCurrentTime();
                    var weather = com.stardew.craft.weather.WeatherManager.getCurrentWeather(level);
                    var data = com.stardew.craft.pet.PetWorldData.get(level.getServer());
                    var pet = new com.stardew.craft.pet.PetRecord(UUID.randomUUID(), farm.getInstanceId(),
                            com.stardew.craft.pet.PetVariant.CAT0, "Cat", time.getAbsoluteDay());
                    pet.bowl = outside;
                    // Old saves could set the indoor flag while the entity was still on the surface.
                    pet.indoors = true;
                    pet.position = outside.getBottomCenter();
                    data.put(pet);
                    var entity = com.stardew.craft.entity.ModEntities.PET.get().create(level);
                    entity.setUUID(pet.id);
                    entity.refresh(pet);
                    entity.setPos(pet.position);
                    level.addFreshEntity(entity);
                    try {
                        time.setCurrentTime(720);
                        com.stardew.craft.weather.WeatherManager.setWeather(level, "Rain");
                        com.stardew.craft.pet.PetService.environment(level, pet, entity);
                        h.assertTrue(pet.indoors && FarmhouseInterior.isFurnishedRoomFloor(level, farm, entity.blockPosition()), "Rain must move the old save off the surface");
                        com.stardew.craft.weather.WeatherManager.setWeather(level, "Sun");
                        com.stardew.craft.pet.PetService.environment(level, pet, entity);
                        h.assertTrue(!pet.indoors && outside.equals(entity.blockPosition()), "Sunny morning must return to the assigned bowl");
                        h.assertTrue(FarmhouseFloorPlan.apply(level, farm, 0, 1, true), "Install the expanded farmhouse");
                        FarmhouseUpgrades.get(level.getServer()).setLayout(farm.getInstanceId(), 1);
                        h.assertTrue(FarmhouseInterior.prepare(level, farm), "Open the expanded farmhouse");
                        pet.restDay = time.getAbsoluteDay();
                        pet.restPosition = outside.getBottomCenter();
                        time.setCurrentTime(1200);
                        com.stardew.craft.pet.PetService.environment(level, pet, entity);
                        h.assertTrue(pet.indoors && FarmhouseInterior.isFurnishedRoomFloor(level, farm, entity.blockPosition())
                                        && !pet.restPosition.equals(outside.getBottomCenter()), "Night must replace the saved surface sleeping spot");
                    } finally {
                        entity.discard();
                        data.removeFarm(farm.getInstanceId());
                        time.setCurrentTime(previousTime);
                        com.stardew.craft.weather.WeatherManager.setWeather(level, weather);
                    }
                }).thenSucceed();
    }

    private static void bindTestHouse(FarmInstance farm, boolean westFacing) {
        var door = farm.getSpawnPoint().east(4);
        var room = door.offset(westFacing ? 9 : -9, 0, -9).atY(FarmhouseInterior.FLOOR);
        farm.bindMainHouse(new com.stardew.craft.building.runtime.MainFarmhouse(farm.getInstanceId(), door, room, westFacing));
        farm.markInitialized();
    }

    @GameTest(batch = "robin_works_across_two_ordered_farms", timeoutTicks = 4200, templateNamespace = "stardewcraft_farmhouse_exterior", template = "empty")
    public static void robinWorksAcrossTwoOrderedFarms(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        var registry = FarmInstanceRegistry.get(server);
        var one = registry.createFarm(UUID.randomUUID(),"One","First Farm",FarmType.STANDARD);
        var two = registry.createFarm(UUID.randomUUID(),"Two","Second Farm",FarmType.STANDARD);
        var chunks = furnishedUpgradeChunks(one);
        chunks.addAll(furnishedUpgradeChunks(two));
        chunks.add(new net.minecraft.world.level.ChunkPos(robinCounterCell()));
        var homes = FarmhouseUpgrades.get(server);
        var clock = StardewTimeManager.get();
        int originalDay = clock.getCurrentDay(), originalTime = clock.getCurrentTime();
        var first = FakePlayerFactory.get(level,new GameProfile(one.getOwnerUUID(),"One"));
        var second = FakePlayerFactory.get(level,new GameProfile(two.getOwnerUUID(),"Two"));
        var firstPackets = captureCarpenterPackets(first);
        var secondPackets = captureCarpenterPackets(second);
        var robinId = new java.util.concurrent.atomic.AtomicReference<UUID>();
        var firstSite = new java.util.concurrent.atomic.AtomicReference<BlockPos>();
        var blocked = FarmhouseInterior.position(one, FRIDGE);
        // An empty dedicated test world does not tick routes or distant actors automatically.
        var previousActorTick = new java.util.concurrent.atomic.AtomicInteger(-1);
        h.onEachTick(() -> {
            if (robinId.get()==null || !level.players().isEmpty() || Boolean.getBoolean("stardewcraft.npcHeadlessScheduleTest")) return;
            var robin = NpcSpawnManager.getTrackedNpc(level,"robin");
            if (robin==null) return;
            if (previousActorTick.get()==robin.tickCount) level.tickNonPassenger(robin);
            previousActorTick.set(robin.tickCount);
            NpcCentralMovementService.tick(level);
        });
        h.startSequence()
                .thenWaitUntil(() -> FarmhouseExteriorGameTests.awaitChunkWork(h, FarmhouseRenovation.prepareSite(level,chunks),"Load two farmhouses and the counter"))
                .thenExecute(() -> {
                    for (var farm : java.util.List.of(one,two)) {
                        h.assertTrue(StructureLoader.loadAndPlaceFarmSchematicWithResult(level,farm.getFarmLayout().schematic(),farm.getOrigin()),"Generate "+farm.getFarmName());
                        farm.markInitialized();
                        h.assertTrue(FarmhouseInterior.prepare(level,farm),"Open "+farm.getFarmName());
                    }
                    clock.setCurrentDay(1);
                    clock.setCurrentTime(600);
                    h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,"robin"),"Load the real Robin resident");
                    var robin = NpcSpawnManager.getTrackedNpc(level,"robin");
                    robinId.set(robin.getUUID());
                    // Isolate the initial counter entrance. The work trips below use ordinary schedule routing.
                    robin.setPos(robinCounterCell().getBottomCenter());
                    for (var player : java.util.List.of(first,second)) {
                        PlayerStardewDataAPI.setMoney(player,20000);
                        for (int slot=0;slot<8;slot++)
                            player.getInventory().setItem(slot,new ItemStack(ModItems.WOOD_NORMAL.get(),slot==7?2:64));
                        var counter = robinCounterCell();
                        player.setPos(counter.getX()+.5,counter.getY(),counter.getZ()+3.5);
                        var packets = player == first ? firstPackets : secondPackets;
                        RobinService.handleCarpenterInteraction(player,robin);
                        h.assertTrue(packets.getLast() instanceof OpenRobinMenuPayload menu && menu.upgrade()==1,
                                "Robin makes a kitchen offer to "+player.getName().getString());
                        RobinService.handleMenuChoice(player,RobinService.ASK_UPGRADE);
                        RobinService.handleMenuChoice(player,RobinService.CONFIRM_UPGRADE);
                        h.assertTrue(PlayerStardewDataAPI.getMoney(player)==10000
                                && player.getInventory().countItem(ModItems.WOOD_NORMAL.get())==0
                                && hasRobinLine(packets,"stardewcraft.robin.upgrade.accepted.house"),"Accept exactly one normal counter order");
                        NpcInteractionService.handleDialogueClosed(player,"robin");
                        packets.clear();
                        RobinService.handleCarpenterInteraction(player,robin);
                        RobinService.handleMenuChoice(player,RobinService.ASK_UPGRADE);
                        h.assertTrue(packets.size()==2 && packets.stream().allMatch(
                                packet -> packet instanceof com.stardew.craft.network.payload.OpenShopScreenPayload),
                                "A paid farm sees materials, while the other farm still receives a quote");
                    }
                    var saved = FarmhouseUpgrades.load(homes.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess()),level.registryAccess());
                    int today = clock.getAbsoluteDay();
                    h.assertTrue(saved.remainingDays(one.getInstanceId(),today)==3 && saved.remainingDays(two.getInstanceId(),today)==3,
                            "Two payments persist with independent farm IDs and three-night deadlines");
                    firstPackets.clear();
                    secondPackets.clear();
                    clock.setCurrentDay(2);
                    NpcSpawnManager.prepareCurrentScheduleTargets(level);
                    h.assertTrue(FarmhouseUpgrades.activeRobinWork(level)!=null,"The farms must have a valid construction worksite on the first day");
                }).thenWaitUntil(() -> {
                    var robin = robinAtWork(h,level,robinId.get(),2);
                    firstSite.set(robin.blockPosition());
                }).thenExecute(() -> talkAtRobinWork(first,NpcSpawnManager.getTrackedNpc(level,"robin")))
                .thenWaitUntil(() -> h.assertTrue(hasRobinLine(firstPackets,"stardewcraft.robin.construction.working"),"First workday dialogue"))
                .thenExecute(() -> NpcInteractionService.handleDialogueClosed(first,"robin"))
                .thenWaitUntil(() -> robinAtWork(h,level,robinId.get(),2))
                .thenExecute(() -> {
                    clock.setCurrentDay(3);
                    NpcSpawnManager.prepareCurrentScheduleTargets(level);
                }).thenWaitUntil(() -> {
                    var robin = robinAtWork(h,level,robinId.get(),1);
                    h.assertTrue(!robin.blockPosition().equals(firstSite.get())
                            && !registry.getOwnerAt(robin.blockPosition()).equals(registry.getOwnerAt(firstSite.get())),
                            "The same Robin finishes the second workday on the other farm");
                }).thenExecute(() -> talkAtRobinWork(second,NpcSpawnManager.getTrackedNpc(level,"robin")))
                .thenWaitUntil(() -> h.assertTrue(hasRobinLine(secondPackets,"stardewcraft.robin.construction.tomorrow"),"Last workday dialogue"))
                .thenExecute(() -> {
                    NpcInteractionService.handleDialogueClosed(second,"robin");
                    BuildingProtection.internal(() -> level.setBlockAndUpdate(blocked,Blocks.CHEST.defaultBlockState()));
                    ((net.minecraft.world.Container)level.getBlockEntity(blocked)).setItem(0,new ItemStack(net.minecraft.world.item.Items.EMERALD,4));
                    clock.setCurrentDay(4);
                }).thenWaitUntil(() -> {
                    FarmhouseUpgrades.finishDueOrders(level);
                    h.assertTrue(homes.tier(two.getInstanceId())==1,"Ready the second farm's delivery chunks");
                }).thenExecute(() -> {
                    var topics = NpcDialogueEventData.get(server);
                    h.assertTrue(homes.tier(two.getInstanceId())==1 && homes.tier(one.getInstanceId())==0
                            && topics.isActive(two.getOwnerUUID(),"houseUpgrade_1") && !topics.isActive(one.getOwnerUUID(),"houseUpgrade_1"),
                            "Deliver the clear farm and notify only its buyer, even with the other site obstructed");
                    var robin = NpcSpawnManager.getTrackedNpc(level,"robin");
                    firstPackets.clear();
                    secondPackets.clear();
                    RobinService.handleCarpenterInteraction(first,robin);
                    RobinService.handleCarpenterInteraction(second,robin);
                    h.assertTrue(firstPackets.getLast() instanceof com.stardew.craft.network.payload.OpenShopScreenPayload
                            && secondPackets.getLast() instanceof OpenRobinMenuPayload menu && menu.upgrade()==2,
                            "Counter availability follows each farm's delivery");
                    var chest = (net.minecraft.world.Container)level.getBlockEntity(blocked);
                    h.assertTrue(chest.getItem(0).getCount()==4,"Leave the blocking chest and its contents in place");
                    chest.clearContent();
                    level.removeBlock(blocked,false);
                    clock.setCurrentDay(5);
                }).thenWaitUntil(() -> {
                    FarmhouseUpgrades.finishDueOrders(level);
                    h.assertTrue(homes.tier(one.getInstanceId())==1,"Ready the unblocked first farm's delivery chunks");
                }).thenExecute(() -> {
                    var topics = NpcDialogueEventData.get(server);
                    var robin = NpcSpawnManager.getTrackedNpc(level,"robin");
                    h.assertTrue(homes.tier(one.getInstanceId())==1 && topics.isActive(one.getOwnerUUID(),"houseUpgrade_1")
                            && !homes.hasOrder(one.getInstanceId()) && !homes.hasOrder(two.getInstanceId())
                            && level.getBlockState(FarmhouseInterior.position(one,FRIDGE)).is(ModBlocks.FRIDGE.get())
                            && level.getBlockState(FarmhouseInterior.position(two,FRIDGE)).is(ModBlocks.FRIDGE.get())
                            && PlayerStardewDataAPI.getMoney(first)==10000 && PlayerStardewDataAPI.getMoney(second)==10000,
                            "Retry the paid order without charging again and finish both kitchens");
                    RobinService.handleCarpenterInteraction(first,robin);
                    h.assertTrue(firstPackets.getLast() instanceof OpenRobinMenuPayload menu && menu.upgrade()==2,
                            "The unblocked farm can order the next upgrade");
                    clock.setCurrentDay(originalDay);
                    clock.setCurrentTime(originalTime);
                    com.stardew.craft.StardewCraft.LOGGER.info("[ROBIN-TWO-FARMS] Passed two counter payments, one travelling Robin, both workday lines and independent delivery");
                }).thenSucceed();
    }

    private static StardewNpcEntity robinAtWork(GameTestHelper h, net.minecraft.server.level.ServerLevel level, UUID id, int days) {
        var robin = NpcSpawnManager.getTrackedNpc(level,"robin");
        var work = FarmhouseUpgrades.activeRobinWork(level);
        h.assertTrue(robin!=null && robin.getUUID().equals(id) && work!=null && work.daysLeft()==days
                && robin.position().distanceToSqr(work.position())<.01
                && com.stardew.craft.npc.data.NpcActivityCatalog.find("robin","robin_farmhouse_hammer").id()
                        .equals(robin.getScheduleActivityEvent().getString("definition")),
                "Robin reaches and hammers at the scheduled site with "+days+" days left. Position="
                        +(robin==null ? null : robin.position())+" work="+work+" state="
                        +com.stardew.craft.npc.runtime.NpcRuntimeDataManager.get(level).getOrCreate("robin").namedPointId()
                        +" activity="+(robin==null?null:robin.getScheduleActivityEvent())+" movement="
                        +java.util.Optional.ofNullable(NpcCentralMovementService.getDebugSnapshot("robin")).map(row -> row.stage+"/"+row.repathReason).orElse("none"));
        return robin;
    }

    private static void talkAtRobinWork(net.minecraft.server.level.ServerPlayer player, StardewNpcEntity robin) {
        player.getInventory().selected=10;
        player.setPos(robin.position().add(0,0,1));
        NpcInteractionService.onInteract(player,robin,net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    private static boolean hasRobinLine(java.util.List<net.minecraft.network.protocol.common.custom.CustomPacketPayload> packets, String key) {
        return packets.stream().anyMatch(packet -> packet instanceof OpenNpcDialogueScreenPayload line && line.translateKey().equals(key));
    }

    /** Give chunk IO and the lighting worker a normal tick of wall time on the fast-forward GameTest server. */
    public static void awaitChunkWork(GameTestHelper helper, boolean ready, String reason) {
        if (!ready) {
            java.util.concurrent.locks.LockSupport.parkNanos(java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(50));
            helper.assertTrue(false, reason);
        }
    }

    @GameTest(batch = "first_visit_and_kitchen_order", timeoutTicks = 1800, templateNamespace = "stardewcraft_farmhouse_exterior", template = "empty")
    public static void firstVisitAndKitchenOrder(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var owner = UUID.randomUUID();
        var farm = FarmInstanceRegistry.get(level.getServer()).createFarm(owner, "FirstVisit", "Home", FarmType.STANDARD);
        var window = FarmhouseInterior.position(farm,16,2,3);
        var prepared = FarmInstanceInitializer.prepareFarmForTeleport(level, farm);
        var homes = FarmhouseUpgrades.get(level.getServer());
        var player = new net.minecraft.server.level.ServerPlayer(level.getServer(), level, new GameProfile(owner, "FirstVisit"),
                net.minecraft.server.level.ClientInformation.createDefault());
        var source = level.getChunkSource();
        var windowChunk = new net.minecraft.world.level.ChunkPos(window);
        var watched = new java.util.concurrent.atomic.AtomicBoolean();
        var received = new java.util.concurrent.atomic.AtomicReference<net.minecraft.world.level.chunk.DataLayer>();
        player.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(level.getServer(),
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), player,
                net.minecraft.server.network.CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) {
                if (packet instanceof net.minecraft.network.protocol.game.ClientboundBundlePacket bundle) {
                    bundle.subPackets().forEach(this::send);
                    return;
                }
                if (packet instanceof net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket initial
                        && initial.getX() == windowChunk.x && initial.getZ() == windowChunk.z) watched.set(true);
                if (packet instanceof net.minecraft.network.protocol.game.ClientboundChunkBatchFinishedPacket)
                    chunkSender.onChunkBatchReceivedByClient(64);
                if (packet instanceof net.minecraft.network.protocol.game.ClientboundLightUpdatePacket update
                        && update.getX() == windowChunk.x && update.getZ() == windowChunk.z) {
                    var data = update.getLightData();
                    int section = (window.getY() >> 4) - source.getLightEngine().getMinLightSection();
                    var mask = data.getBlockYMask();
                    if (mask.get(section)) received.set(new net.minecraft.world.level.chunk.DataLayer(
                            data.getBlockUpdates().get(mask.get(0, section).cardinality())));
                }
            }
        };
        var obstruction = FarmhousePlans.frontDoor(farm).offset(-8,7,-4);
        var clock = StardewTimeManager.get();
        int startDay = clock.getCurrentDay();
        h.startSequence().thenWaitUntil(() -> awaitChunkWork(h, prepared.isDone(), "Wait for the new farm"))
                .thenExecute(() -> {
                    h.assertTrue(prepared.join(), "Complete farm initialization");
                    player.setPos(FarmhousePlans.frontDoor(farm).above(34).getBottomCenter());
                    player.setNoGravity(true);
                    level.addNewPlayer(player);
                }).thenWaitUntil(() -> {
                    player.connection.chunkSender.sendNextChunks(player);
                    h.assertTrue(watched.get(), "Watch the chunk before the room is installed, tracked="
                            + player.getChunkTrackingView().contains(windowChunk) + ", pending="
                            + player.connection.chunkSender.isPending(windowChunk.toLong()));
                }).thenExecute(() -> {
                    received.set(null);
                    h.assertTrue(FarmhouseInterior.prepare(level, farm), "Install the starter room");
                }).thenWaitUntil(() -> {
                    var light = received.get();
                    h.assertTrue(light != null, "Receive light for the previously empty section");
                    h.assertTrue(level.getBlockState(window).is(ModBlocks.SHOP_WINDOW_1.get()), "Starter window");
                    int emission = level.getBlockState(window).getLightEmission(level, window);
                    for (int step = 0; step <= 3; step++) {
                        var cell = window.west(step);
                        int brightness = level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, cell);
                        h.assertTrue(brightness >= emission - step
                                        && light.get(cell.getX() & 15, cell.getY() & 15, cell.getZ() & 15) == brightness,
                                "Window light agrees with the packet at distance " + step);
                    }
                }).thenExecute(() -> {
                    player.teleportTo(robinCounterCell().getX() + .5, robinCounterCell().getY(), robinCounterCell().getZ() + .5);
                    PlayerStardewDataAPI.setMoney(player, 20000);
                    for (int slot = 0; slot < 8; slot++)
                        player.getInventory().setItem(slot, new ItemStack(ModItems.WOOD_NORMAL.get(), slot == 7 ? 2 : 64));
                    var secondRoof = FarmhousePlans.frontDoor(farm).offset(-12,7,-4);
                    var porch = FarmhousePlans.frontDoor(farm).offset(3,0,1);
                    h.assertTrue(!level.setBlockAndUpdate(obstruction, Blocks.CHEST.defaultBlockState())
                                    && !level.setBlockAndUpdate(secondRoof, Blocks.STONE.defaultBlockState())
                                    && !BuildingProtection.protects(level, porch),
                            "Reserve both future rooflines and leave porch furniture movable");
                    // Import the kind of occupied eave an earlier version allowed.
                    BuildingProtection.internal(() -> level.setBlockAndUpdate(obstruction, Blocks.CHEST.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED, true)));
                    ((net.minecraft.world.Container) level.getBlockEntity(obstruction)).setItem(0, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
                    var purchased = homes.purchase(player, FarmhouseUpgrades.Offer.KITCHEN);
                    h.assertTrue(purchased == FarmhouseUpgrades.PurchaseResult.ACCEPTED && homes.hasOrder(farm.getInstanceId())
                                    && PlayerStardewDataAPI.getMoney(player) == 10000, "Order and charge once: " + purchased);
                    clock.setCurrentDay(startDay + 3);
                }).thenWaitUntil(() -> {
                    FarmhouseUpgrades.finishDueOrders(level);
                    h.assertTrue(homes.tier(farm.getInstanceId()) == 1 && !homes.hasOrder(farm.getInstanceId())
                                    && level.getBlockState(FarmhouseInterior.position(farm, FRIDGE)).is(ModBlocks.FRIDGE.get()),
                            "Deliver the kitchen to the first standard farm");
                }).thenExecute(() -> {
                    h.assertTrue(level.getBlockEntity(obstruction) instanceof net.minecraft.world.Container chest
                                    && chest.getItem(0).is(net.minecraft.world.item.Items.DIAMOND) && chest.getItem(0).getCount() == 3,
                            "The roof extension preserves the stocked chest");
                    h.assertTrue(level.destroyBlock(obstruction, false) && !level.isEmptyBlock(obstruction)
                                    && !level.getBlockState(obstruction).is(Blocks.CHEST) && !level.destroyBlock(obstruction, false),
                            "Recover the old chest and restore the completed protected roof");
                    com.stardew.craft.StardewCraft.LOGGER.info("[FARMHOUSE-SHELL] First Robin order delivered with protected authored eaves and waterlogged chest recovery");
                    clock.setCurrentDay(startDay);
                    level.removePlayerImmediately(player, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                    var farms = FarmInstanceRegistry.get(level.getServer());
                    farms.deleteFarm(owner);
                    var saved = farms.save(new net.minecraft.nbt.CompoundTag(), level.registryAccess());
                    var restored = FarmInstanceRegistry.factory().deserializer().apply(saved, level.registryAccess());
                    var replacement = restored.createFarm(UUID.randomUUID(), "NewOwner", "NextFarm", FarmType.STANDARD);
                    h.assertTrue(replacement.getSlotIndex() != farm.getSlotIndex()
                                    && level.getBlockState(FarmhouseInterior.position(farm, FRIDGE)).is(ModBlocks.FRIDGE.get()),
                            "A new farm after restart gets its own plot and the retired kitchen remains intact");
                    com.stardew.craft.StardewCraft.LOGGER.info("[FIRST-VISIT] Verified window propagation and first kitchen order");
                }).thenSucceed();
    }

    private static final String FURNISHED_RESTART_FIXTURE = "stardewcraft.furnishedRestartFixture";
    private static final UUID FURNISHED_UPGRADE_OWNER = UUID.fromString("8761918f-b086-4a0a-a794-1fc9b574cdff");
    private static final BlockPos STARTER_BED = new BlockPos(15,1,6);
    private static final BlockPos MOVED_BED = new BlockPos(9,1,4);
    private static final BlockPos DOUBLE_BED = new BlockPos(20,1,2);
    private static final BlockPos FRIDGE = new BlockPos(6,1,1);

    @GameTest(batch = "occupied_farmhouse_upgrade_saves_furniture", timeoutTicks = 3000, templateNamespace = "stardewcraft_farmhouse_exterior", template = "empty")
    public static void occupiedFarmhouseUpgradeSavesFurniture(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        var owner = Boolean.getBoolean(FURNISHED_RESTART_FIXTURE) ? FURNISHED_UPGRADE_OWNER : UUID.randomUUID();
        var farm = FarmInstanceRegistry.get(server).createFarm(owner,"Furnished","Keepsakes",FarmType.STANDARD);
        h.startSequence().thenWaitUntil(() -> FarmhouseExteriorGameTests.awaitChunkWork(h, FarmhouseRenovation.prepareSite(level,furnishedUpgradeChunks(farm)),"Load the farm and expansion"))
                .thenExecute(() -> {
                    h.assertTrue(StructureLoader.loadAndPlaceFarmSchematicWithResult(level,farm.getFarmLayout().schematic(),farm.getOrigin()),"Generate standard farm");
                    farm.markInitialized();
                    h.assertTrue(FarmhouseInterior.prepare(level,farm),"Install the existing starter room");
                    var player = FakePlayerFactory.get(level,new GameProfile(owner,"Furnished"));
                    var homes = FarmhouseUpgrades.get(server);
                    PlayerStardewDataAPI.setMoney(player,250000);
                    var formerWall = FarmhouseInterior.position(farm,6,1,4);
                    BuildingProtection.internal(() -> level.setBlockAndUpdate(formerWall, Blocks.BARREL.defaultBlockState()));
                    var barrel = (net.minecraft.world.Container) level.getBlockEntity(formerWall);
                    barrel.setItem(0, new ItemStack(net.minecraft.world.item.Items.APPLE, 5));
                    for (int slot=0;slot<8;slot++)
                        player.getInventory().setItem(slot,new ItemStack(ModItems.WOOD_NORMAL.get(),slot==7?2:64));
                    player.getInventory().setItem(8,new ItemStack(ModItems.WOOD_HARD.get(),64));
                    player.getInventory().setItem(9,new ItemStack(ModItems.WOOD_HARD.get(),36));

                    var oldBed = FarmhouseInterior.position(farm,STARTER_BED);
                    var moved = FarmhouseInterior.position(farm,MOVED_BED);
                    var bed = (com.stardew.craft.block.decor.BedDecorBlock)ModBlocks.BED_1.get();
                    var dyed = level.getBlockState(oldBed).setValue(com.stardew.craft.block.decor.BedDecorBlock.DYED,true)
                            .setValue(com.stardew.craft.block.decor.BedDecorBlock.COLOR,3);
                    level.destroyBlock(oldBed,false);
                    level.setBlockAndUpdate(moved,dyed);
                    h.assertTrue(bed.placeExtensions(level,moved,dyed),"Place a dyed single bed at a new anchor");

                    // A container now occupies the former bed's floor tile.
                    level.setBlockAndUpdate(oldBed,Blocks.CHEST.defaultBlockState());
                    ((net.minecraft.world.Container)level.getBlockEntity(oldBed)).setItem(0,new ItemStack(net.minecraft.world.item.Items.DIAMOND,7));
                    var clock = StardewTimeManager.get();
                    int initial = clock.getCurrentDay();
                    try {
                        for (int tier=1;tier<=3;tier++) {
                            var offer = FarmhouseUpgrades.Offer.values()[tier-1];
                            h.assertTrue(homes.purchase(player,offer)==FarmhouseUpgrades.PurchaseResult.ACCEPTED,"Order tier "+tier+" with existing possessions");
                            clock.setCurrentDay(initial+3*tier-1);
                            FarmhouseUpgrades.finishDueOrders(level);
                            h.assertTrue(homes.tier(farm.getInstanceId())==tier-1,"Wait for the full work period");
                            clock.setCurrentDay(initial+3*tier);
                            FarmhouseUpgrades.finishDueOrders(level);
                            h.assertTrue(homes.tier(farm.getInstanceId())==tier,"Deliver tier "+tier);
                            if (tier==1) {
                                var fridge = (net.minecraft.world.Container)level.getBlockEntity(FarmhouseInterior.position(farm,FRIDGE));
                                h.assertTrue(fridge!=null,"First upgrade installs the kitchen fridge");
                                fridge.setItem(8,new ItemStack(net.minecraft.world.item.Items.APPLE,11));
                            }
                            verifyFurnishedUpgrade(h,level,farm,tier);
                            h.assertTrue(level.getBlockEntity(formerWall) == barrel && barrel.getItem(0).getCount() == 5,
                                    "Keep the stocked barrel where the starter wall opens into the kitchen");
                        }
                        FarmhouseUpgrades.finishDueOrders(level);
                        verifyFurnishedUpgrade(h,level,farm,3);
                    } finally {
                        clock.setCurrentDay(initial);
                    }
                    com.stardew.craft.StardewCraft.LOGGER.info("[FURNISHED-UPGRADE] Passed three paid deliveries with moved dyed bed, filled chest, fridge and four-cell furniture");
                }).thenSucceed();
    }

    @GameTest(timeoutTicks = 1200, templateNamespace = "stardewcraft_farmhouse_exterior", template = "empty")
    public static void occupiedFarmhouseUpgradeSurvivesRestart(GameTestHelper h) {
        // This target is run separately after starting a JVM on the saved upgrade fixture.
        if (!Boolean.getBoolean(FURNISHED_RESTART_FIXTURE)) {
            h.succeed();
            return;
        }
        var server = h.getLevel().getServer();
        var level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        var farm = FarmInstanceRegistry.get(server).getFarm(FURNISHED_UPGRADE_OWNER);
        h.assertTrue(farm!=null,"Restart the server with the paid deliveries' world");
        h.startSequence().thenWaitUntil(() -> FarmhouseExteriorGameTests.awaitChunkWork(h, FarmhouseRenovation.prepareSite(level,furnishedUpgradeChunks(farm)),"Load saved house"))
                .thenExecute(() -> {
                    h.assertTrue(FarmhouseUpgrades.get(server).tier(farm.getInstanceId())==3,"Read delivered tier after restart");
                    verifyFurnishedUpgrade(h,level,farm,3);
                    h.assertTrue(FarmhouseInterior.prepare(level,farm),"Open the reloaded home");
                    verifyFurnishedUpgrade(h,level,farm,3);
                    com.stardew.craft.StardewCraft.LOGGER.info("[FURNISHED-RESTART] Passed real server restart with no duplicate bed, restored storage or furniture changes");
                }).thenSucceed();
    }

    private static java.util.Set<net.minecraft.world.level.ChunkPos> furnishedUpgradeChunks(FarmInstance farm) {
        var start = new net.minecraft.world.level.ChunkPos(FarmhouseInterior.position(farm,-2,0,-12));
        var end = new net.minecraft.world.level.ChunkPos(FarmhouseInterior.position(farm,43,0,33));
        var chunks = net.minecraft.world.level.ChunkPos.rangeClosed(start,end).collect(java.util.stream.Collectors.toSet());
        chunks.addAll(FarmhouseExterior.siteChunks(farm));
        return chunks;
    }

    private static void verifyFurnishedUpgrade(GameTestHelper h, net.minecraft.server.level.ServerLevel level, FarmInstance farm, int tier) {
        var inside = FarmhouseInterior.origin(farm);
        var chest = (net.minecraft.world.Container)level.getBlockEntity(inside.offset(STARTER_BED));
        var fridge = (net.minecraft.world.Container)level.getBlockEntity(inside.offset(FRIDGE));
        h.assertTrue(chest!=null && chest.getItem(0).is(net.minecraft.world.item.Items.DIAMOND) && chest.getItem(0).getCount()==7
                && fridge!=null && fridge.getItem(8).is(net.minecraft.world.item.Items.APPLE) && fridge.getItem(8).getCount()==11,
                "Packed chest and fridge each retain their exact stack");
        for (var cell : BlockPos.betweenClosed(inside.offset(7,1,1),inside.offset(8,1,2)))
            h.assertTrue(level.getBlockState(cell).is(ModBlocks.REDWOOD_DRESSER.get()),"Preserve each furniture part");
        var converted = level.getBlockState(inside.offset(DOUBLE_BED));
        var legacy = inside.offset(MOVED_BED);
        h.assertTrue(converted.is(ModBlocks.BED_2.get())
                && converted.getValue(com.stardew.craft.block.decor.BedDecorBlock.DYED)
                && converted.getValue(com.stardew.craft.block.decor.BedDecorBlock.COLOR)==3
                && level.isEmptyBlock(legacy) && level.isEmptyBlock(legacy.north()),"Consume the moved bed once and transfer its dye at tier "+tier);
    }

    @GameTest(templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=500)
    public static void partiallyLoadedBedroomKeepsLastMorningRecord(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var registry = FarmInstanceRegistry.get(level.getServer());
        var owners = new java.util.ArrayList<UUID>();
        try {
            // A recycled slot can still have its entire bedroom loaded from an earlier test.
            // Reserve such slots until we have a real farm with an unread bedroom chunk.
            int existingSlots = registry.getNextSlotIndex();
            SpouseResidence home;
            BlockPos unread;
            do {
                var owner = UUID.randomUUID();
                owners.add(owner);
                var farm = registry.createFarm(owner,"MorningBed","Maple",FarmType.STANDARD);
                home = SpouseResidence.main(farm);
                FarmhouseUpgrades.get(level.getServer()).setLayout(home.id(),2);
                level.getChunkAt(home.position(20,1,2));
                unread = FarmhouseInterior.floorLocations(level,home).filter(pos -> !level.hasChunkAt(pos)).findFirst().orElse(null);
                h.assertTrue(unread != null || owners.size() <= existingSlots + 1,
                        "The partial-load fixture needs at least one unloaded bedroom chunk");
            } while (unread == null);
            var beds = FarmhouseBedLocations.forDoubleBeds(level);
            h.assertTrue(beds.residentDoubleBed(level,home)==FarmhouseBedLocations.BedPresence.UNKNOWN && !level.hasChunkAt(unread),
                    "Seeing an empty original bedroom chunk leaves the other rooms unloaded and the morning undecided");
            var bed = (com.stardew.craft.block.decor.BedDecorBlock)com.stardew.craft.block.ModBlocks.BED_2.get();
            var state = bed.defaultBlockState();
            level.setBlock(unread,state,2);
            h.assertTrue(bed.placeExtensions(level,unread,state),"Place an old moved bed outside the original chunk");
            beds.removed(unread); // Pre-index save, with real bed blocks but no placement ledger entry.
            h.assertTrue(beds.residentDoubleBed(level,home)==FarmhouseBedLocations.BedPresence.PRESENT,"Discover legacy double bed");
            level.destroyBlock(unread,false);
            FarmhouseInterior.floorLocations(level,home).map(net.minecraft.world.level.ChunkPos::new).distinct()
                    .forEach(chunk -> level.getChunk(chunk.x,chunk.z));
            h.assertTrue(beds.residentDoubleBed(level,home)==FarmhouseBedLocations.BedPresence.ABSENT,"Only the completely surveyed empty home reports no bed");
            com.stardew.craft.StardewCraft.LOGGER.info("[MORNING-BED] Passed partial old house, deferred survey without chunk loads, moved unindexed bed, removal and confirmed absence");
            h.succeed();
        } finally {
            owners.forEach(registry::deleteFarm);
        }
    }

    public static UUID furnishedLegacyCabin(GameTestHelper h, net.minecraft.server.level.ServerLevel level,
                                            FarmInstance farm, UUID resident) {
        return furnishedLegacyCabin(h, level, farm, resident, farm.getSpawnPoint().east(48));
    }

    public static UUID furnishedLegacyCabin(GameTestHelper h, net.minecraft.server.level.ServerLevel level,
                                            FarmInstance farm, UUID resident, BlockPos anchor) {
        var buildings = com.stardew.craft.building.runtime.BuildingWorldData.get(level.getServer());
        var cabin = com.stardew.craft.building.runtime.BuildingRecord.waiting(farm.getInstanceId(), farm.getSlotIndex(),
                com.stardew.craft.building.runtime.UtilityBuildings.CABIN, com.stardew.craft.building.runtime.BuildingRecord.Mode.PREFAB,
                level.dimension().location(), anchor, anchor, net.minecraft.core.Direction.SOUTH,
                new com.stardew.craft.building.runtime.BuildingBounds(anchor, anchor.offset(3, 2, 3)));
        h.assertTrue(buildings.register(cabin) == com.stardew.craft.building.runtime.BuildingWorldData.Result.SUCCESS, "Register legacy cabin");
        buildings.advance(cabin.id(), 0, com.stardew.craft.building.runtime.BuildingRecord.Action.START_CONSTRUCTION);
        buildings.advance(cabin.id(), 1, com.stardew.craft.building.runtime.BuildingRecord.Action.FINISH_CONSTRUCTION);
        h.assertTrue(FarmInstanceRegistry.get(level.getServer()).addMember(farm.getOwnerUUID(), resident), "Assign cabin resident");
        buildings.assignCabins(farm,level.getServer());
        var room = CabinRoom.prepare(level, buildings, buildings.find(cabin.id()), farm);
        h.assertTrue(room != null && FarmhouseFloorPlan.upgradeCabin(level, farm, cabin.id(), room, 1, true), "Furnish and upgrade the assigned cabin");
        buildings.finishCabinUpgrade(cabin.id(), 1);
        return cabin.id();
    }

    // Each visit lays its venue overlay a fixed batch per tick, after restoring the previous one.
    @GameTest(batch = "children_attend_the_town_festivals", timeoutTicks=8000,templateNamespace="stardewcraft_farmhouse_exterior",template="empty")
    public static void childrenAttendTheTownFestivals(GameTestHelper helper) {
        com.stardew.craft.npc.runtime.FestivalHouseholdGameTests.seasonalVisits(helper);
    }

    @GameTest(batch = "robin_household", timeoutTicks = 3000, templateNamespace = "stardewcraft_farmhouse_exterior", template = "empty")
    public static void robinOrdersAndProtectedExterior(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var level = server.getLevel(ModDimensions.STARDEW_VALLEY);
        var id = UUID.randomUUID();
        helper.assertTrue(level != null,"Run this scenario on a server with the Stardew Valley dimension");
        var farm = FarmInstanceRegistry.get(server).createFarm(id, "Builder", "Home", FarmType.STANDARD);
        var registry = FarmInstanceRegistry.get(server);
        var south = registry.createFarm(UUID.randomUUID(),"LegacySouth","Nursery",FarmType.STANDARD);
        var west = registry.createFarm(UUID.randomUUID(),"LegacyWest","Nursery",FarmType.STANDARD);
        west.bindMainHouse(new com.stardew.craft.building.runtime.MainFarmhouse(west.getInstanceId(),FarmhousePlans.frontDoor(west),
                FarmhouseInterior.origin(west),true));
        var chunks = new java.util.HashSet<net.minecraft.world.level.ChunkPos>();
        chunks.add(new net.minecraft.world.level.ChunkPos(robinCounterCell()));
        chunks.add(new net.minecraft.world.level.ChunkPos(com.stardew.craft.world.WitchAreaService.SELFISHNESS_SHRINE));
        for (var home : java.util.List.of(farm,south,west)) {
            var a = home == farm ? FarmhouseInterior.position(home,-15,0,-20) : FarmhouseInterior.position(home,28,4,-9);
            var b = home == farm ? FarmhouseInterior.position(home,61,0,29) : FarmhouseInterior.position(home,30,5,-8);
            net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(a),
                    new net.minecraft.world.level.ChunkPos(b)).forEach(chunks::add);
        }
        helper.startSequence()
                .thenWaitUntil(() -> FarmhouseExteriorGameTests.awaitChunkWork(helper, FarmhouseRenovation.prepareSite(level,chunks),"Waiting for farm occupants to load"))
                .thenExecute(() -> {
                    var existingRobin = NpcSpawnManager.getTrackedNpc(level, "robin");
                    var robin = existingRobin;
                    if (robin == null) {
                        robin = com.stardew.craft.entity.ModEntities.STARDEW_NPC.get().create(level);
                        helper.assertTrue(robin != null, "Create the carpenter for the empty counter");
                        robin.setNpcId("robin");
                        robin.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(robinCounterCell()));
                        helper.assertTrue(level.addFreshEntity(robin), "Register the carpenter at the loaded counter");
                    }
                    try {
                        exerciseHouse(helper,level,farm,south,west);
                    } finally {
                        if (existingRobin == null) robin.discard();
                    }
                    com.stardew.craft.npc.runtime.MarriageHouseholdGameTests.checkRoommateArrival(
                        helper,level,SpouseResidence.main(farm),() -> {
                            com.stardew.craft.StardewCraft.LOGGER.info("[FARMHOUSE-QA] All tiers, protected shell, 18 renovations, both crib orientations, all twelve spouse rooms and furniture recovery passed");
                            helper.succeed();
                        });
                });
    }

    private static void checkCellarCraft(GameTestHelper helper, net.minecraft.server.level.ServerPlayer player, boolean delivered) {
        var inventory = player.getInventory();
        inventory.setItem(0, new ItemStack(ModItems.WOOD_NORMAL.get(), 20));
        inventory.setItem(1, new ItemStack(ModItems.WOOD_HARD.get(), 1));
        var data = PlayerStardewDataAPI.getData(player);
        var payload = new com.stardew.craft.network.payload.CraftingMenuCraftSubmitPayload("cask", 1);
        var context = new net.neoforged.neoforge.network.handling.ServerPayloadContext(player.connection, payload.type().id());
        com.stardew.craft.network.payload.CraftingMenuCraftSubmitPayload.handle(payload, context);
        var result = player.containerMenu.getCarried();
        if (delivered) {
            helper.assertTrue(result.is(ModItems.CASK.get()) && result.getCount() == 1 && inventory.getItem(0).isEmpty()
                    && inventory.getItem(1).isEmpty() && data.getRecipeCraftCount("cask") == 1,
                    "Cellar delivery allows crafting one cask with exactly 20 wood and one hardwood");
            player.containerMenu.setCarried(ItemStack.EMPTY);
            data.lockRecipe("cask");
            FarmhouseUpgrades.recoverCellarRecipe(player);
            FarmhouseUpgrades.recoverCellarRecipe(player);
            helper.assertTrue(data.isRecipeUnlocked("cask") && data.getRecipeCraftCount("cask") == 1,
                    "An existing cellar restores its missing recipe without changing crafting history");
        } else {
            helper.assertTrue(result.isEmpty() && inventory.getItem(0).getCount() == 20 && inventory.getItem(1).getCount() == 1
                    && data.getRecipeCraftCount("cask") == 0, "Before cellar delivery crafting must leave both materials intact");
            inventory.setItem(0, ItemStack.EMPTY);
            inventory.setItem(1, ItemStack.EMPTY);
        }
    }

    private static BlockPos robinCounterCell() {
        var point = com.stardew.craft.npc.data.NpcRoutePoints.get("robin_sciencehouse_counter");
        return BlockPos.containing(point.get("x").getAsDouble(), point.get("y").getAsDouble(), point.get("z").getAsDouble());
    }

    private static void checkRobinCounter(GameTestHelper helper, net.minecraft.server.level.ServerLevel level,
                                          UUID owner, boolean working) {
        var player = new net.neoforged.neoforge.common.util.FakePlayer(level, new GameProfile(owner, "Builder"));
        var packets = captureCarpenterPackets(player);
        var robin = NpcSpawnManager.getTrackedNpc(level, "robin");
        helper.assertTrue(robin != null, "Robin is present for the counter appointment");
        var previousPosition = robin.position();
        var counter = robinCounterCell();
        player.setPos(counter.getX() + .5, counter.getY(), counter.getZ() + 3.5);
        robin.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(counter));
        try {
            com.stardew.craft.shop.RobinService.handleCarpenterInteraction(player, robin);
            if (working) {
                com.stardew.craft.shop.RobinService.handleMenuChoice(player, com.stardew.craft.shop.RobinService.ASK_RENOVATE);
                helper.assertTrue(packets.size() == 2 && packets.stream().allMatch(
                        p -> p instanceof com.stardew.craft.network.payload.OpenShopScreenPayload),
                        "Both the counter and a stale renovation selection should open only the material shop; replies=" + packets.size());
            } else {
                helper.assertTrue(packets.size() == 1 && packets.getFirst() instanceof com.stardew.craft.network.payload.OpenRobinMenuPayload,
                        "Full carpenter services resume on delivery");
            }
        } finally {
            robin.setPos(previousPosition);
        }
    }

    private static java.util.List<net.minecraft.network.protocol.common.custom.CustomPacketPayload> captureCarpenterPackets(
            net.minecraft.server.level.ServerPlayer player) {
        var packets = new java.util.ArrayList<net.minecraft.network.protocol.common.custom.CustomPacketPayload>();
        player.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(player.server,
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), player,
                net.minecraft.server.network.CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) {
                if (packet instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket msg)
                    packets.add(msg.payload());
            }
        };
        return packets;
    }

    private static void verifyNurseryBeds(GameTestHelper h, net.minecraft.server.level.ServerLevel level, FarmInstance farm) {
        var home = SpouseResidence.main(farm);
        var first = home.position(34,4,-8);
        var second = home.position(37,4,-8);
        var block = com.stardew.craft.block.ModBlocks.CHILD_BED.get();
        h.assertTrue(level.getBlockState(first).is(block) && level.getBlockState(second).is(block),
                "Robin furnished both nursery beds on delivery");
        var other = level.getBlockState(first);
        var otherHead = level.getBlockState(first.north());
        var single = com.stardew.craft.block.ModBlocks.BED_1.get();
        var dye = com.stardew.craft.block.decor.BedDecorBlock.DYED;
        int flags = net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE;
        com.stardew.craft.block.decor.MapDecorStaticBlock.replaceStructureCell(level,first,single.withPropertiesOf(other).setValue(dye,true),flags);
        com.stardew.craft.block.decor.MapDecorStaticBlock.replaceStructureCell(level,first.north(),single.withPropertiesOf(otherHead).setValue(dye,true),flags);
        level.destroyBlock(second,false);
        h.assertTrue(FarmhouseFloorPlan.repairNurseryBeds(level,home) && level.getBlockState(first).is(block)
                && level.getBlockState(first.north()).getValue(dye) && level.isEmptyBlock(second),
                "Migrate a dyed legacy bed without restoring a removed sibling bed");
    }

    private static void exerciseHouse(GameTestHelper helper, net.minecraft.server.level.ServerLevel level,
            FarmInstance farm, FarmInstance south, FarmInstance west) {
        var server = level.getServer();
        var id = farm.getOwnerUUID();
        helper.assertTrue(StructureLoader.loadAndPlaceFarmSchematicWithResult(level,
                farm.getFarmLayout().schematic(), farm.getOrigin()), "Load authored standard farm");
        farm.markInitialized();
        var door = FarmhousePlans.frontDoor(farm);
        var homes = FarmhouseUpgrades.get(server);
        var player = FakePlayerFactory.get(level, new GameProfile(id, "Builder"));
        var clock = StardewTimeManager.get();
        int day = clock.getCurrentDay();
        try {
            PlayerStardewDataAPI.setMoney(player, 250000);
            for (int slot = 0; slot < 8; slot++)
                player.getInventory().setItem(slot, new ItemStack(ModItems.WOOD_NORMAL.get(), slot == 7 ? 2 : 64));
            player.getInventory().setItem(8, new ItemStack(ModItems.WOOD_HARD.get(), 64));
            player.getInventory().setItem(9, new ItemStack(ModItems.WOOD_HARD.get(), 36));
            var inside = FarmhouseInterior.origin(farm);
            helper.assertTrue(FarmhouseInterior.prepare(level,farm) && homes.layout(farm.getInstanceId()) == 0,
                    "New farm must open its starter home");
            var keepsake = inside.offset(10,1,4);
            level.setBlockAndUpdate(keepsake, Blocks.CHEST.defaultBlockState());
            var chest = (net.minecraft.world.Container)level.getBlockEntity(keepsake);
            chest.setItem(0, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 7));
            var ridge = door.offset(0, 13, -4);
            helper.assertTrue(!level.destroyBlock(ridge, false), "Original ridge must resist demolition");
            helper.assertTrue(!BuildingProtection.protects(level, door.offset(3, 0, 1)), "Porch furniture must stay movable");
            var obstruction = door.offset(-8, 7, -4);
            BuildingProtection.internal(() -> level.setBlockAndUpdate(obstruction, Blocks.CHEST.defaultBlockState()));
            var southStorage = inside.offset(24,-2,15);
            for (int tier = 1; tier <= 3; tier++) {
                var result = homes.purchase(player, FarmhouseUpgrades.Offer.values()[tier-1]);
                helper.assertTrue(result == FarmhouseUpgrades.PurchaseResult.ACCEPTED, "Order " + tier + ": " + result);
                helper.assertTrue(homes.purchase(player, FarmhouseUpgrades.Offer.values()[tier-1])
                        == FarmhouseUpgrades.PurchaseResult.STALE, "Repeated purchase must not charge");
                if (tier == 1) checkRobinCounter(helper, level, id, true);
                clock.setCurrentDay(day + 3 * tier);
                FarmhouseUpgrades.finishDueOrders(level);
                helper.assertTrue(homes.tier(farm.getInstanceId()) == tier, "Finish paid order " + tier);
                if (tier == 1) {
                    helper.assertTrue(level.getBlockState(obstruction).is(Blocks.CHEST), "Retain storage at the roof extension");
                    checkRobinCounter(helper, level, id, false);
                }
                helper.assertTrue(homes.layout(farm.getInstanceId()) == tier, "Interior must advance with exterior");
                helper.assertTrue(level.getBlockEntity(keepsake) == chest && chest.getItem(0).getCount() == 7,
                        "Keep the same occupied chest across construction");
                helper.assertTrue(com.stardew.craft.player.PlayerDataManager.getPlayerData(player).isRecipeUnlocked("cask") == (tier == 3),
                        "Unlock cask recipe on cellar delivery");
                if (tier >= 2) checkCellarCraft(helper, player, tier == 3);
                if (tier == 2) helper.assertTrue(level.getBlockState(inside.offset(24,1,0)).isAir()
                        && level.getBlockState(inside.offset(24,4,0)).isAir()
                        && level.getBlockState(inside.offset(23,4,0)).is(Blocks.STRIPPED_SPRUCE_WOOD)
                        && level.getBlockState(inside.offset(24,1,-1)).is(Blocks.OAK_STAIRS)
                        && !level.getBlockState(inside.offset(3,1,8)).isAir(), "Nursery opens before cellar");
                if (tier == 2) {
                    verifyNurseryBeds(helper,level,farm);
                    com.stardew.craft.npc.runtime.PlayerFamilyQuestionGameTest.run(helper,level,SpouseResidence.main(farm));
                    com.stardew.craft.npc.runtime.MarriageHouseholdGameTests.checkYoungerChildrenAtRail(helper,level,SpouseResidence.main(farm));
                    com.stardew.craft.npc.runtime.MarriageHouseholdGameTests.checkCrawlerAtCribRail(helper,level,SpouseResidence.main(farm));
                    com.stardew.craft.npc.runtime.MarriageHouseholdGameTests.checkReturnAfterBirth(helper,level,SpouseResidence.main(farm));
                    com.stardew.craft.npc.runtime.MarriageHouseholdGameTests.checkCoupleArrival(helper,level,SpouseResidence.main(farm));
                    com.stardew.craft.npc.runtime.MarriageHouseholdGameTests.checkToddlersUpstairs(helper,level,SpouseResidence.main(farm));
                    com.stardew.craft.npc.runtime.MarriageHouseholdGameTests.checkChildShrine(helper,level,SpouseResidence.main(farm));
                }
                if (tier == 2) {
                    helper.assertTrue(homes.renovate(player,farm.getInstanceId(),0,FarmhouseRenovation.SOUTHERN)
                            == FarmhouseUpgrades.PurchaseResult.ACCEPTED, "Renovate at tier two");
                    for (int x = 23; x <= 24; x++) for (int step = 0; step < 3; step++) {
                        var tread = level.getBlockState(inside.offset(x, -step, 8 + step));
                        helper.assertTrue(tread.is(Blocks.OAK_STAIRS)
                                && tread.getValue(net.minecraft.world.level.block.StairBlock.FACING) == net.minecraft.core.Direction.NORTH
                                && tread.getValue(net.minecraft.world.level.block.StairBlock.HALF) == net.minecraft.world.level.block.state.properties.Half.BOTTOM,
                                "South stair reaches the bedroom floor in half-block increments");
                    }
                    level.setBlockAndUpdate(southStorage,Blocks.CHEST.defaultBlockState());
                    ((net.minecraft.world.Container)level.getBlockEntity(southStorage)).setItem(0,new ItemStack(net.minecraft.world.item.Items.EMERALD,3));
                }
                if (tier == 3) {
                    helper.assertTrue(level.getBlockEntity(southStorage) instanceof net.minecraft.world.Container stash
                            && stash.getItem(0).getCount() == 3, "Installing cellar preserves furnished southern wing");
                    ((net.minecraft.world.Container)level.getBlockEntity(southStorage)).clearContent();
                    level.destroyBlock(southStorage,false);
                    helper.assertTrue(homes.renovate(player,farm.getInstanceId(),FarmhouseRenovation.SOUTHERN.bit(),FarmhouseRenovation.SOUTHERN)
                            == FarmhouseUpgrades.PurchaseResult.ACCEPTED, "Restore wing after cellar delivery");
                    helper.assertTrue(level.getBlockState(inside.offset(3,1,8)).isAir()
                            && level.getBlockState(inside.offset(2,4,8)).isAir()
                            && level.getBlockState(inside.offset(2,1,9)).is(Blocks.STRIPPED_SPRUCE_WOOD)
                            && level.getBlockState(inside.offset(7,-8,21)).is(com.stardew.craft.block.ModBlocks.CASK.get()), "Cellar stairs and first cask");
                    level.removeBlock(inside.offset(7,-8,21), false);
                    FarmhouseInterior.prepare(level,farm);
                    helper.assertTrue(level.isEmptyBlock(inside.offset(7,-8,21)), "Never restock a removed cask");
                }
                com.stardew.craft.player.HatShopAchievements.refresh(player);
                helper.assertTrue(com.stardew.craft.player.HatShopAchievements.earned(
                        com.stardew.craft.player.PlayerDataManager.getPlayerData(player), 19) == (tier >= 2),
                        "Hunter's cap must unlock upon completion of the second paid upgrade");
                var window = door.offset(tier == 1 ? -2 : -5, 9, 0);
                // The reworked facades glaze the new bay with filled window templates.
                var pane = level.getBlockState(window);
                boolean glazed = java.util.stream.Stream.of(com.stardew.craft.templates.TemplateShape.WINDOW_FRAME,
                                com.stardew.craft.templates.TemplateShape.WINDOW_TRANSOM)
                        .anyMatch(shape -> pane.is(com.stardew.craft.templates.TemplateContent.TEMPLATE_BLOCKS.get(shape).get()))
                        && pane.getOptionalValue(com.stardew.craft.templates.CompositeTemplateBlock.FILLED).orElse(false);
                helper.assertTrue(glazed && !level.destroyBlock(window, false),
                        "New upstairs window must exist and be protected: " + pane);
            }
            helper.assertTrue(PlayerStardewDataAPI.getMoney(player) == 75000, "Charge three orders once");
            var structure = inside.offset(1,0,4);
            helper.assertTrue(!level.destroyBlock(structure, true), "Interior floor resists destruction");
            var bed = inside.offset(20,1,1);
            helper.assertTrue(!BuildingProtection.protects(level,bed), "Double bed remains movable");
            helper.assertTrue(!BuildingProtection.protects(level,keepsake), "Player chest remains movable");
            helper.assertTrue(BuildingProtection.protects(level,inside.offset(29,5,-9)), "Crib can be removed at Robin's counter");
            helper.assertTrue(!level.destroyBlock(inside.offset(7,-7,19),true)
                    && !level.destroyBlock(inside.offset(4,-9,27),true), "Cellar load-bearing column and soil floor resist mining");
            var cribAnchor = inside.offset(29,4,-9);
            var cribBlock = com.stardew.craft.block.ModBlocks.FARMHOUSE_CRIB.get();
            helper.assertTrue(level.getBlockState(cribAnchor).is(cribBlock)
                    && !level.destroyBlock(cribAnchor.east().above(),true), "Protected multi-block crib at delivery");
            helper.assertTrue(!level.getBlockState(cribAnchor.east().above()).getShape(level,cribAnchor.east().above()).isEmpty(),
                    "Crib extensions resolve their installed collision and outline");
            var cribShape = level.getBlockState(cribAnchor).getCollisionShape(level, cribAnchor);
            for (int x : new int[] {-8,-6}) {
                var ray = net.minecraft.world.phys.Vec3.atLowerCornerOf(cribAnchor).add(x / 16.0,20.5 / 16,31.5 / 16);
                helper.assertTrue((cribShape.clip(ray,ray.add(0,0,-6.0 / 16),cribAnchor) != null) == (x == -8),
                        "Front crib slats have open gaps");
            }
            var cellarPos = inside.offset(7,-8,21);
            var caskBlock = com.stardew.craft.block.ModBlocks.CASK.get().defaultBlockState();
            var kitchenPos = inside.offset(11,1,4);
            level.setBlockAndUpdate(kitchenPos,caskBlock);
            var kitchenCask = (com.stardew.craft.blockentity.CaskBlockEntity)level.getBlockEntity(kitchenPos);
            var cheese = new ItemStack(ModItems.CHEESE.get(),2);
            helper.assertTrue(!kitchenCask.tryInsert(cheese,player) && kitchenCask.insertAutomation(cheese,true).getCount() == 2
                    && kitchenCask.insertAutomation(cheese,false).getCount() == 2 && cheese.getCount() == 2, "Kitchen cask refuses input");
            level.setBlockAndUpdate(cellarPos,caskBlock);
            var cellarCask = (com.stardew.craft.blockentity.CaskBlockEntity)level.getBlockEntity(cellarPos);
            helper.assertTrue(cellarCask.insertAutomation(cheese,true).getCount() == 1 && cellarCask.tryInsert(cheese,player),
                    "Cellar cask accepts cheese");
            var farmId = farm.getInstanceId();
            var visitor = FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"Visitor"));
            helper.assertTrue(!homes.canRenovate(visitor,farm)
                    && homes.renovate(visitor,farmId,0,FarmhouseRenovation.CRIB) == FarmhouseUpgrades.PurchaseResult.STALE,
                    "Visitor cannot authorize a renovation");
            helper.assertTrue(homes.renovate(player,farmId,0,FarmhouseRenovation.EXTENDED) == FarmhouseUpgrades.PurchaseResult.STALE
                    && homes.renovate(player,farmId,0,FarmhouseRenovation.DINING_WALL) == FarmhouseUpgrades.PurchaseResult.STALE,
                    "Dependent rooms require their parent");
            PlayerStardewDataAPI.setMoney(player, 800000);
            int expected = 800000;
            for (var change : FarmhouseRenovation.values()) {
                int flags = homes.renovations(farmId);
                expected -= change.cost(flags, homes.paidRenovations(farmId));
                var plan = change.preview(level,3,flags);
                var site = RenovationSite.forHome(farm,null,change,3,flags);
                helper.assertTrue(level.getBlockState(site.lens()).getCollisionShape(level,site.lens()).isEmpty(),
                        "The interior camera stands clear of the building for " + change);
                boolean atWorksite = false;
                for (var pos : BlockPos.betweenClosed(BlockPos.min(site.first(),site.last()),BlockPos.max(site.first(),site.last()))) {
                    var local = FarmhouseInterior.local(farm,pos);
                    int column = (local.getZ()+20)*FarmhouseRenovation.PLAN_WIDTH+local.getX()+15;
                    atWorksite |= plan[column] == 3;
                }
                helper.assertTrue(atWorksite, "The selectable area includes the actual alteration for " + change);
                var purchased = homes.renovate(player, farmId, flags, change);
                helper.assertTrue(purchased == FarmhouseUpgrades.PurchaseResult.ACCEPTED, "Install " + change + ": " + purchased);
                helper.assertTrue(PlayerStardewDataAPI.getMoney(player) == expected, "Debit " + change);
                helper.assertTrue(homes.renovate(player, farmId, flags, change) == FarmhouseUpgrades.PurchaseResult.STALE, "Duplicate confirmation");
            }
            var atticLamp = inside.offset(18,10,-19);
            var cap = inside.offset(24,11,-12);
            var jamb = inside.offset(23,4,0);
            var originalCap = level.getBlockState(cap);
            helper.assertTrue(originalCap.is(Blocks.OAK_STAIRS), "The sloping attic ceiling meets its landing");
            BuildingProtection.internal(() -> {
                level.setBlockAndUpdate(jamb, level.getBlockState(inside.offset(22,4,0)));
                level.setBlockAndUpdate(cap, Blocks.CHEST.defaultBlockState());
            });
            var atticChest = (net.minecraft.world.Container)level.getBlockEntity(cap);
            atticChest.setItem(0, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 3));
            helper.assertTrue(!FarmhouseFloorPlan.repairStairOpenings(level,farm,3,homes.renovations(farmId))
                    && !level.getBlockState(jamb).is(Blocks.STRIPPED_SPRUCE_WOOD)
                    && level.getBlockEntity(cap) == atticChest && atticChest.getItem(0).getCount() == 3,
                    "An occupied legacy ceiling cell defers the whole repair and preserves storage");
            atticChest.clearContent();
            BuildingProtection.internal(() -> level.removeBlock(cap,false));
            helper.assertTrue(FarmhouseFloorPlan.repairStairOpenings(level,farm,3,homes.renovations(farmId))
                    && level.getBlockState(jamb).is(Blocks.STRIPPED_SPRUCE_WOOD) && level.getBlockState(cap) == originalCap,
                    "Retry restores the original nursery post and attic roof");
            helper.assertTrue(!level.getBlockState(atticLamp).isAir() && level.destroyBlock(atticLamp,false),
                    "Removable furnished attic lamp");
            var atticFloor = inside.offset(25,6,-17);
            helper.assertTrue(BuildingProtection.protects(level,atticFloor), "Attic floor is structural");
            helper.assertTrue(FarmhouseWalls.redecorate(visitor,atticFloor,"5",true) == 0, "Visitor cannot refinish attic");
            helper.assertTrue(FarmhouseWalls.redecorate(player,atticFloor,"5",true) > 0, "Owner can refinish attic");
            helper.assertTrue(FarmhouseWalls.redecorate(player,atticFloor,"5",true) == 0, "Identical floor is unchanged");
            level.setBlockAndUpdate(atticFloor.above(), Blocks.CHEST.defaultBlockState());
            var storage = (net.minecraft.world.level.block.entity.ChestBlockEntity)level.getBlockEntity(atticFloor.above());
            storage.setItem(0,new ItemStack(net.minecraft.world.item.Items.DIAMOND,4));
            var obstructed = homes.renovate(player,farmId,homes.renovations(farmId),FarmhouseRenovation.ATTIC);
            helper.assertTrue(obstructed == FarmhouseUpgrades.PurchaseResult.SITE_CHANGED && storage.getItem(0).getCount() == 4
                    && PlayerStardewDataAPI.getMoney(player) == expected, "Occupied room retains items and refund");
            level.destroyBlock(atticFloor.above(),false);
            // destroyBlock spills the chest contents; the owner clears them before removing the room.
            for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(atticFloor.above()).inflate(2))) item.discard();
            for (var change : java.util.Arrays.asList(FarmhouseRenovation.values()).reversed()) {
                int flags = homes.renovations(farmId);
                expected -= change.cost(flags, homes.paidRenovations(farmId));
                helper.assertTrue(homes.renovate(player,farmId,flags,change) == FarmhouseUpgrades.PurchaseResult.ACCEPTED, "Restore " + change);
                helper.assertTrue(PlayerStardewDataAPI.getMoney(player) == expected, "Refund " + change);
            }
            helper.assertTrue(expected == 800000 && homes.renovations(farmId) == 0, "Original house and balance restored");
            helper.assertTrue(homes.renovate(player,farmId,0,FarmhouseRenovation.ATTIC) == FarmhouseUpgrades.PurchaseResult.ACCEPTED
                    && level.getBlockEntity(atticFloor) instanceof com.stardew.craft.blockentity.DecorBlockEntity floor
                    && floor.getStyleId().equals("5"), "Reopened attic remembers its floor finish");
            helper.assertTrue(level.getBlockState(atticLamp).isAir(), "Dismantled furnished lamp must not respawn");
            var serialized = homes.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess());
            var restored = FarmhouseUpgrades.load(serialized,level.registryAccess());
            helper.assertTrue(restored.renovations(farmId) == homes.renovations(farmId)
                    && restored.paidRenovations(farmId) == homes.paidRenovations(farmId)
                    && restored.finish(farmId,"Floor_ATTIC").equals("5"), "Farm-scoped save round trip");
            checkStoredCrib(helper,level,south);
            checkStoredCrib(helper,level,west);
            checkFormerSpouseRoom(helper,level,farm);
            checkFirstElliottRoom(helper,level,west,south);
        } catch (RuntimeException | AssertionError failure) {
            com.stardew.craft.StardewCraft.LOGGER.error("[FARMHOUSE-QA] {}", failure.getMessage());
            throw failure;
        } finally {
            clock.setCurrentDay(day);
        }
    }
    private static FarmhouseUpgrades reloadOldNursery(net.minecraft.server.level.ServerLevel level, UUID id) {
        var server = level.getServer();
        var saved = FarmhouseUpgrades.get(server).save(new net.minecraft.nbt.CompoundTag(),level.registryAccess());
        for (var tag : saved.getList("Homes",net.minecraft.nbt.Tag.TAG_COMPOUND)) {
            var home = (net.minecraft.nbt.CompoundTag)tag;
            if (home.getUUID("Farm").equals(id)) {
                home.remove("UpdatedCrib");
                home.putInt("Tier",2);
            }
        }
        var homes = FarmhouseUpgrades.load(saved,level.registryAccess());
        server.overworld().getDataStorage().set("stardew_farmhouses",homes);
        return homes;
    }

    private static void checkStoredCrib(GameTestHelper helper, net.minecraft.server.level.ServerLevel level, FarmInstance farm) {
        var server = level.getServer();
        boolean west = farm.westFacingHouse();
        farm.markInitialized();
        var id = farm.getInstanceId();
        var homes = FarmhouseUpgrades.get(server);
        homes.setLayout(id,2);
        homes = reloadOldNursery(level,id);
        var lo = FarmhouseInterior.position(farm,28,4,-9);
        var hi = FarmhouseInterior.position(farm,30,5,-8);
        var start = FarmhouseInterior.position(farm,16,0,-10);
        var template = level.getStructureManager().get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                "stardewcraft","farmhouse/upper_rooms")).orElseThrow();
        var settings = new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings()
                .setKnownShape(true).setRotation(FarmhouseInterior.rotation(farm))
                .setBoundingBox(net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(lo.below(),hi));
        BuildingProtection.internal(() -> template.placeInWorld(level,start,start,settings,level.random,2 | 16));
        var anchor = FarmhouseInterior.position(farm,29,4,-9);
        var table = (com.stardew.craft.blockentity.TableDisplayBlockEntity)level.getBlockEntity(anchor);
        table.setDisplayItem(new ItemStack(net.minecraft.world.item.Items.EMERALD));
        FarmhouseInterior.prepareLayout(level,farm,2);
        helper.assertTrue(homes.usesLegacyCrib(id) && level.getBlockEntity(anchor) == table && !table.getDisplayItem().isEmpty(),
                "Preserve displayed items during migration");
        table.removeDisplayItem();
        var changed = anchor.west();
        var previousTable = level.getBlockState(changed);
        BuildingProtection.internal(() -> level.setBlockAndUpdate(changed,Blocks.CHEST.defaultBlockState()));
        var keepsake = (net.minecraft.world.Container)level.getBlockEntity(changed);
        keepsake.setItem(0,new ItemStack(net.minecraft.world.item.Items.DIAMOND,2));
        FarmhouseInterior.prepareLayout(level,farm,2);
        helper.assertTrue(homes.usesLegacyCrib(id) && level.getBlockEntity(changed) == keepsake
                && keepsake.getItem(0).getCount() == 2,"Preserve modified legacy furniture");
        keepsake.clearContent();
        BuildingProtection.internal(() -> level.setBlockAndUpdate(changed,previousTable));
        var occupant = new net.minecraft.world.entity.item.ItemEntity(level,anchor.getX()+.5,anchor.getY()+1,anchor.getZ()+.5,
                new ItemStack(net.minecraft.world.item.Items.DIAMOND));
        level.addFreshEntity(occupant);
        FarmhouseInterior.prepareLayout(level,farm,2);
        helper.assertTrue(homes.usesLegacyCrib(id) && level.getBlockEntity(anchor) == table, "Wait for occupied nursery");
        occupant.discard();
        FarmhouseInterior.prepareLayout(level,farm,2);
        var block = com.stardew.craft.block.ModBlocks.FARMHOUSE_CRIB.get();
        helper.assertTrue(!homes.usesLegacyCrib(id) && BlockPos.betweenClosedStream(lo,hi).allMatch(pos ->
                level.getBlockState(pos).is(block) && BuildingProtection.protects(level,pos)), "Migrate all twelve cells together (" + (west ? "west" : "south") + ")");
        var state = level.getBlockState(anchor);
        helper.assertTrue(state.getValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING)
                == (west ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.NORTH), "Rotate bed with old front door");
        helper.assertTrue(!level.getBlockState(hi).getShape(level,hi).isEmpty(),"Rotated extension resolves to its anchor");
        var player = FakePlayerFactory.get(level,new GameProfile(farm.getOwnerUUID(),"Legacy"));
        var dropped = new net.minecraft.world.entity.item.ItemEntity(level,anchor.getX()+.5,anchor.getY()+1,anchor.getZ()+.5,
                new ItemStack(net.minecraft.world.item.Items.GOLD_INGOT));
        level.addFreshEntity(dropped);
        helper.assertTrue(homes.renovate(player,id,0,FarmhouseRenovation.CRIB) == FarmhouseUpgrades.PurchaseResult.SITE_CHANGED
                && level.getBlockState(anchor) == state && dropped.isAlive(), "Do not dismantle an occupied crib");
        dropped.discard();
        helper.assertTrue(homes.renovate(player,id,0,FarmhouseRenovation.CRIB) == FarmhouseUpgrades.PurchaseResult.ACCEPTED
                && BlockPos.betweenClosedStream(lo,hi).allMatch(level::isEmptyBlock), "Remove entire fixture");
        homes = reloadOldNursery(level,id);
        level.setBlockAndUpdate(anchor,Blocks.CHEST.defaultBlockState());
        var storage = (net.minecraft.world.Container)level.getBlockEntity(anchor);
        storage.setItem(0,new ItemStack(net.minecraft.world.item.Items.BOOK,3));
        FarmhouseInterior.prepareLayout(level,farm,2);
        helper.assertTrue(!homes.usesLegacyCrib(id) && level.getBlockEntity(anchor)==storage && storage.getItem(0).getCount()==3,
                "Previously removed crib and furniture survive loading a pre-migration save");
        helper.assertTrue(homes.renovate(player,id,FarmhouseRenovation.CRIB.bit(),FarmhouseRenovation.CRIB)
                == FarmhouseUpgrades.PurchaseResult.SITE_CHANGED, "Never rebuild over a keepsake chest");
        storage.clearContent();
        level.destroyBlock(anchor,false);
        helper.assertTrue(homes.renovate(player,id,FarmhouseRenovation.CRIB.bit(),FarmhouseRenovation.CRIB)
                == FarmhouseUpgrades.PurchaseResult.ACCEPTED && level.getBlockState(anchor) == state, "Restore original orientation");
    }

    private static void checkFirstElliottRoom(GameTestHelper helper, net.minecraft.server.level.ServerLevel level,
            FarmInstance west, FarmInstance other) {
        // Load a saved engagement tied to the west-facing farm. Use the normal finishWedding and house entry paths.
        var storage = level.getServer().overworld().getDataStorage();
        var original = com.stardew.craft.npc.runtime.NpcFriendshipDataManager.get(level);
        var saved = new net.minecraft.nbt.CompoundTag();
        var farmer = new net.minecraft.nbt.CompoundTag();
        var partner = new net.minecraft.nbt.CompoundTag();
        partner.putString("NpcId","elliott");
        partner.putInt("WeddingDay",2);
        partner.putUUID("HomeFarm",west.getInstanceId());
        farmer.putUUID("UUID",west.getOwnerUUID());
        farmer.putInt("NpcCount",1);
        farmer.put("Npc_0",partner);
        saved.putInt("PlayerCount",1);
        saved.put("Player_0",farmer);
        var engagement = com.stardew.craft.npc.runtime.NpcFriendshipDataManager.load(saved,level.registryAccess());
        storage.set("stardew_npc_friendship", engagement);
        try {
            var shelf = FarmhouseInterior.position(west,33,1,1);
            helper.assertTrue(FarmhouseInterior.prepare(level,west) && level.isEmptyBlock(shelf),"Engagement leaves the wing empty");
            helper.assertTrue(engagement.finishWedding(west.getOwnerUUID(),2),"Finish the wedding");
            helper.assertTrue(FarmhouseInterior.prepare(level,other) && level.isEmptyBlock(FarmhouseInterior.position(other,33,1,1)),
                    "Neighbouring farm keeps its own floor plan");
            helper.assertTrue(FarmhouseInterior.prepare(level,west),"Open the married owner's farmhouse");
            var bookcase = com.stardew.craft.block.ModBlocks.ELLIOTT_BOOKCASE.get();
            var homes = FarmhouseUpgrades.get(level.getServer());
            helper.assertTrue(homes.installedRoom(west.getInstanceId()).equals("elliott") && level.getBlockState(shelf).is(bookcase)
                    && level.getBlockState(shelf).getValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING)==net.minecraft.core.Direction.WEST,
                    "Place and rotate the new bookcase in the married farmer's home");
            checkRoomFurniture(helper,level,west);
            var restored = FarmhouseUpgrades.load(homes.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess()),level.registryAccess());
            helper.assertTrue(restored.installedRoom(west.getInstanceId()).equals("elliott"),"Save the installed study with its farm");

            partner.putString("NpcId","emily");
            var emily = com.stardew.craft.npc.runtime.NpcFriendshipDataManager.load(saved,level.registryAccess());
            storage.set("stardew_npc_friendship",emily);
            helper.assertTrue(emily.finishWedding(west.getOwnerUUID(),2) && FarmhouseInterior.prepare(level,west),
                    "Install Emily's room from a marriage on the west-facing farm");
            var perch = FarmhouseInterior.position(west,32,1,1);
            var owner = west.getOwnerUUID();
            var visitor = other.getOwnerUUID();
            var events = com.stardew.craft.cutscene.server.EventSeenData.get(level);
            boolean ownerSeen = events.hasSeen(owner,"463391"), visitorSeen = events.hasSeen(visitor,"463391");
            try {
                events.clearSeen(owner,"463391");
                events.markSeen(visitor,"463391");
                helper.assertTrue(!com.stardew.craft.block.decor.EmilyPerchBlock.canCall(level,perch,owner)
                        && !com.stardew.craft.block.decor.EmilyPerchBlock.canCall(level,perch,visitor),
                        "The owner's rescue event and marriage are both required to call the parrot");
                events.markSeen(owner,"463391");
                helper.assertTrue(com.stardew.craft.block.decor.EmilyPerchBlock.canCall(level,perch,owner)
                        && !com.stardew.craft.block.decor.EmilyPerchBlock.canCall(level,
                                FarmhouseInterior.position(other,32,1,1),owner),
                        "The bird answers its spouse at the bound farm only");
            } finally {
                if (ownerSeen) events.markSeen(owner,"463391"); else events.clearSeen(owner,"463391");
                if (!visitorSeen) events.clearSeen(visitor,"463391");
            }
        } finally {
            storage.set("stardew_npc_friendship",original);
        }
    }

    private static void checkRoomFurniture(GameTestHelper helper, net.minecraft.server.level.ServerLevel level,
            FarmInstance farm) {
        for (int x=0;x<6;x++) for (int y=1;y<=4;y++) for (int z=1;z<=7;z++) {
            var pos = FarmhouseInterior.position(farm,29+x,y,z);
            var state = level.getBlockState(pos);
            if (state.getBlock() instanceof com.stardew.craft.block.decor.MapDecorStaticBlock decor
                    && state.getValue(com.stardew.craft.block.decor.MapDecorStaticBlock.PART)
                        ==com.stardew.craft.block.decor.MapDecorStaticBlock.Part.MAIN) {
                for (var part:decor.placementPositions(pos,state.getValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING)))
                    helper.assertTrue(level.getBlockState(part).is(decor),"Incomplete room furnishing: "+state+" main "+pos+" missing "+part+" found "+level.getBlockState(part));
            }
        }
    }

    private static void checkFormerSpouseRoom(GameTestHelper helper, net.minecraft.server.level.ServerLevel level, FarmInstance farm) {
        var homes = FarmhouseUpgrades.get(level.getServer());
        var id = farm.getInstanceId();
        var room = FarmhouseInterior.position(farm,29,0,0);
        var template = level.getStructureManager().get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                "stardewcraft","farmhouse/alex_room")).orElseThrow();
        BuildingProtection.internal(() -> template.placeInWorld(level,room,room,
                new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings().setKnownShape(true),level.random,2 | 16));
        homes.setInterior(id,3); // A historical closed room with belongings left behind.
        var spot = FarmhouseInterior.position(farm,33,1,4);
        helper.assertTrue(level.isEmptyBlock(spot),"Place the keepsake chest in an empty part of the room");
        level.setBlockAndUpdate(spot,Blocks.CHEST.defaultBlockState());
        var box = (net.minecraft.world.Container)level.getBlockEntity(spot);
        box.setItem(0,new ItemStack(net.minecraft.world.item.Items.EMERALD,4));
        var door = FarmhouseInterior.position(farm,28,1,4);
        FarmhouseInterior.prepare(level,farm);
        helper.assertTrue(level.isEmptyBlock(door) && box.getItem(0).getCount()==4,"Former spouse room opens for retrieval");
        FarmhouseInterior.prepare(level,farm);
        helper.assertTrue(level.isEmptyBlock(door) && level.getBlockEntity(spot)==box,"Never wall off an occupied chest");
        box.clearContent();
        level.destroyBlock(spot,false);
        var loose = new net.minecraft.world.entity.item.ItemEntity(level,spot.getX()+.5,spot.getY()+.1,spot.getZ()+.5,
                new ItemStack(net.minecraft.world.item.Items.EMERALD));
        level.addFreshEntity(loose);
        FarmhouseInterior.prepare(level,farm);
        helper.assertTrue(level.isEmptyBlock(door),"Keep the doorway open for items on the floor");
        loose.discard();
        FarmhouseInterior.prepare(level,farm);
        helper.assertTrue(!level.isEmptyBlock(door),"Close the recovered room once cleared");
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"elliott"),"Fit Elliott's study in the recovered wing");
        var bookcase = com.stardew.craft.block.ModBlocks.ELLIOTT_BOOKCASE.get();
        var shelf = FarmhouseInterior.position(farm,33,1,1);
        for (int i=0;i<10;i++) {
            var pos = FarmhouseInterior.position(farm,33-i%5,1+i/5,1);
            var state = level.getBlockState(pos);
            helper.assertTrue(state.is(bookcase) && state.getValue(com.stardew.craft.block.decor.DesertPrizeFurniture.CELL)==i
                    && state.canSurvive(level,pos),"Bookcase section "+i+" attaches to the same standing cabinet");
        }
        helper.assertTrue(FarmhouseInterior.protects(level,FarmhouseInterior.position(farm,35,2,4))
                && !FarmhouseInterior.protects(level,shelf),"Protect the study walls and leave the bookcase movable");
        level.setBlockAndUpdate(spot,Blocks.CHEST.defaultBlockState());
        helper.assertTrue(!FarmhouseFloorPlan.changeSpouseRoom(level,farm,"alex")
                && homes.installedRoom(id).equals("elliott") && level.getBlockState(shelf).is(bookcase),
                "A player's chest prevents a room change");
        level.removeBlock(spot,false);
        level.destroyBlock(shelf,false);
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"alex")
                && FarmhouseFloorPlan.changeSpouseRoom(level,farm,"elliott") && level.isEmptyBlock(shelf),
                "Changing spouses does not duplicate removed bookshelves");
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"abigail"),"Install Abigail's room");
        checkRoomFurniture(helper,level,farm);
        var cage = FarmhouseInterior.position(farm,32,1,1);
        var sword = FarmhouseInterior.position(farm,34,1,1);
        helper.assertTrue(level.getBlockState(cage).is(com.stardew.craft.block.ModBlocks.ABIGAIL_GUINEA_PIG_HUTCH.get())
                && level.getBlockState(sword).is(com.stardew.craft.block.ModBlocks.ABIGAIL_WALL_SWORD.get())
                && level.getBlockState(sword).canSurvive(level,sword),"David Jr.'s cage and mounted sword are supported");
        helper.assertTrue(FarmhouseInterior.protects(level,FarmhouseInterior.position(farm,35,2,4))
                && !FarmhouseInterior.protects(level,cage),"Keep the aquatic wallpaper protected and cage movable");
        var spiritTable = FarmhouseInterior.position(farm,33,1,1);
        helper.assertTrue(level.getBlockState(spiritTable).is(com.stardew.craft.block.ModBlocks.ABIGAIL_SPIRIT_TABLE.get())
                && level.getBlockState(FarmhouseInterior.position(farm,29,1,3)).is(com.stardew.craft.block.ModBlocks.ARCADE_MACHINE.get())
                && level.isEmptyBlock(FarmhouseInterior.position(farm,33,4,1)), "Spirit table, console and single wall shelf");
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"penny"),"Install Penny's reading room");
        checkRoomFurniture(helper,level,farm);
        var cup = FarmhouseInterior.position(farm,31,2,7);
        helper.assertTrue(level.getBlockState(cup).is(com.stardew.craft.block.ModBlocks.WHITE_TEACUP.get())
                && level.getBlockState(cup).canSurvive(level,cup), "The white cup stands on the joined reading table");
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"leah"),"Install Leah's studio");
        checkRoomFurniture(helper,level,farm);
        var palm = FarmhouseInterior.position(farm,30,1,2);
        var rug = FarmhouseInterior.position(farm,32,1,5);
        helper.assertTrue(level.getBlockState(palm).is(com.stardew.craft.block.ModBlocks.STUDIO_POTTED_PALM.get())
                && level.getBlockState(rug).is(com.stardew.craft.block.ModBlocks.LEAH_STUDIO_RUG.get())
                && !FarmhouseInterior.protects(level,rug), "The studio installs its palm and movable rug");
        var canvases = FarmhouseInterior.position(farm,34,1,1);
        helper.assertTrue(level.getBlockState(canvases).is(com.stardew.craft.block.ModBlocks.LEAH_STACKED_CANVASES.get())
                && level.getBlockState(canvases.above()).canSurvive(level,canvases.above())
                && !FarmhouseInterior.protects(level,canvases), "The stacked canvases stand together as movable furniture");
        level.destroyBlock(canvases,false);
        helper.assertTrue(level.isEmptyBlock(canvases.above()),"Removing the canvases also clears their upper section");
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"alex"),"Remove the studio without leaving furniture behind");
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"leah") && level.isEmptyBlock(canvases),
                "A removed pair of paintings stays removed on the next room install");
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"haley"),"Install Haley's photo room");
        checkRoomFurniture(helper,level,farm);
        var desk = FarmhouseInterior.position(farm,34,1,6);
        var dresser = FarmhouseInterior.position(farm,32,1,1);
        var secondDrawer = FarmhouseInterior.position(farm,33,1,1);
        helper.assertTrue(level.getBlockState(desk).is(com.stardew.craft.block.ModBlocks.HALEY_COMPUTER_DESK.get())
                && level.getBlockState(secondDrawer).is(com.stardew.craft.block.ModBlocks.DRESSER_2.get())
                && !FarmhouseInterior.protects(level,desk), "Desk and two-cell storage installed");
        var drawers = (net.minecraft.world.Container)level.getBlockEntity(dresser);
        drawers.setItem(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD));
        helper.assertTrue(!FarmhouseFloorPlan.changeSpouseRoom(level,farm,"alex")
                && !drawers.getItem(0).isEmpty(), "Keep belongings in Haley's dresser");
        drawers.removeItem(0,1);
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"alex"),"Recover the room after emptying the drawer");
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"maru"),"Install Maru's workshop");
        checkRoomFurniture(helper,level,farm);
        var robot=FarmhouseInterior.position(farm,31,1,6);
        var device=FarmhouseInterior.position(farm,34,1,5);
        helper.assertTrue(level.getBlockState(robot).is(com.stardew.craft.block.ModBlocks.MARU_ROBOT_MODEL.get())
                && level.getBlockState(device).is(com.stardew.craft.block.ModBlocks.MARU_REPAIR_UNIT.get())
                && !FarmhouseInterior.protects(level,device),"The model robot and removable repair unit are installed");
        level.destroyBlock(robot,false);
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"alex")
                && FarmhouseFloorPlan.changeSpouseRoom(level,farm,"maru")
                && level.isEmptyBlock(robot),"Keep removed workshop furniture removed after changing residents");
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"sebastian"),"Install the tabletop room");
        checkRoomFurniture(helper,level,farm);
        var ornament = FarmhouseInterior.position(farm,32,2,1);
        var table = FarmhouseInterior.position(farm,32,1,6);
        helper.assertTrue(level.getBlockState(ornament).is(com.stardew.craft.block.ModBlocks.SEBASTIAN_BLUE_ORNAMENT.get()),
                "Blue ornament rests on the cabinet");
        level.destroyBlock(ornament,false);
        level.setBlockAndUpdate(table,Blocks.CHEST.defaultBlockState());
        helper.assertTrue(!FarmhouseFloorPlan.changeSpouseRoom(level,farm,"sebastian_frog")
                && level.getBlockState(table).is(Blocks.CHEST),"Keep player storage in the terrarium site");
        level.removeBlock(table,false);
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"sebastian_frog"),"Install frog habitat");
        checkRoomFurniture(helper,level,farm);
        helper.assertTrue(level.getBlockState(table).is(com.stardew.craft.block.ModBlocks.SEBASTIAN_FROG_TERRARIUM.get())
                && level.isEmptyBlock(ornament),"Keep shared decorations removed across the habitat change");
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"harvey"),"Install Harvey's radio and aircraft workshop");
        checkRoomFurniture(helper,level,farm);
        var kit = FarmhouseInterior.position(farm,32,2,7);
        var planeShelf = FarmhouseInterior.position(farm,34,2,1);
        helper.assertTrue(level.getBlockState(kit).is(com.stardew.craft.block.ModBlocks.HARVEY_MODEL_KIT.get()),
                "The model kit sits on the front of the workbench");
        helper.assertTrue(level.getBlockState(kit).canSurvive(level,kit),"Both tabletop cells support the model kit");
        helper.assertTrue(level.getBlockState(planeShelf).is(com.stardew.craft.block.ModBlocks.MODEL_PLANES.get())
                && level.getBlockState(planeShelf).canSurvive(level,planeShelf),"Wall supports both aircraft shelves");
        var workbench = com.stardew.craft.block.ModBlocks.HARVEY_MODEL_WORKBENCH.get();
        helper.assertTrue(level.getBlockState(kit.below()).is(workbench)
                && level.getBlockState(kit.below()).canSurvive(level,kit.below()),
                "The six-cell workbench is supported and carries the kit");
        level.destroyBlock(kit,false);
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"maru")
                && FarmhouseFloorPlan.changeSpouseRoom(level,farm,"harvey") && level.isEmptyBlock(kit),
                "A removed model kit stays removed when Harvey returns");
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"sam"),"Install Sam's music room");
        checkRoomFurniture(helper,level,farm);
        var pc = FarmhouseInterior.position(farm,34,1,6);
        helper.assertTrue(level.getBlockState(pc).is(com.stardew.craft.block.ModBlocks.SAM_GAME_COMPUTER.get())
                && !FarmhouseInterior.protects(level,pc),"Sam's computer is removable");
        level.destroyBlock(pc,false);
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"harvey")
                && FarmhouseFloorPlan.changeSpouseRoom(level,farm,"sam") && level.isEmptyBlock(pc),
                "Remember Sam's removed computer");
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"emily"),"Install Emily's tailoring room");
        checkRoomFurniture(helper,level,farm);
        var perch = FarmhouseInterior.position(farm,32,1,1);
        helper.assertTrue(level.getBlockEntity(perch) instanceof com.stardew.craft.blockentity.EmilyPerchBlockEntity
                && level.getBlockState(perch).getValue(com.stardew.craft.block.decor.EmilyPerchBlock.RESIDENT),
                "Only the household perch is marked for Emily's rescued bird");
        var scissors = FarmhouseInterior.position(farm,33,2,6);
        helper.assertTrue(level.getBlockState(scissors).is(com.stardew.craft.block.ModBlocks.EMILY_TAILORING_TOOLS.get())
                && !FarmhouseInterior.protects(level,scissors),"Emily's cloth and shears can be taken");
        level.destroyBlock(scissors,false);
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"sam")
                && FarmhouseFloorPlan.changeSpouseRoom(level,farm,"emily") && level.isEmptyBlock(scissors),
                "Remember Emily's removed shears");
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"shane"),"Install Shane's room");
        checkRoomFurniture(helper,level,farm);
        var trail = FarmhouseInterior.position(farm,32,0,2);
        var tiles = com.stardew.craft.block.decor.SpouseRoomFloorBlock.TILE;
        helper.assertTrue(level.getBlockState(trail).is(com.stardew.craft.block.ModBlocks.FARMHOUSE_ROOM_FLOOR.get())
                && level.getBlockState(trail).getValue(tiles)==8 && FarmhouseInterior.protects(level,trail),
                "Shane's bootprints are part of the protected floor");
        var cans = FarmhouseInterior.position(farm,33,1,7);
        helper.assertTrue(level.getBlockState(cans).is(com.stardew.craft.block.ModBlocks.SHANE_SPILLED_CAN.get())
                && !FarmhouseInterior.protects(level,cans),"The tipped can is removable");
        level.destroyBlock(cans,false);
        helper.assertTrue(FarmhouseFloorPlan.changeSpouseRoom(level,farm,"emily")
                && FarmhouseFloorPlan.changeSpouseRoom(level,farm,"shane") && level.isEmptyBlock(cans),
                "Remember Shane's removed can");
    }


    private static void assertCompleteExterior(GameTestHelper h, net.minecraft.server.level.ServerLevel level,
                                               net.minecraft.core.BlockPos door, int tier) {
        try (var stream = level.getServer().getResourceManager().open(net.minecraft.resources.ResourceLocation
                .parse("stardewcraft:farmhouse/standard/exterior.nbt"))) {
            var plan = net.minecraft.nbt.NbtIo.readCompressed(stream, net.minecraft.nbt.NbtAccounter.create(4L << 20));
            var palette = plan.getList("palette", 10);
            var cells = plan.getIntArray("cells");
            h.assertTrue(cells.length >= 2700 * 6, "Exterior lost complete workshop footprint");
            for (int i = 0; i < cells.length; i += 6) {
                var pos = door.offset(cells[i], cells[i+1], cells[i+2]);
                var name = palette.getCompound(cells[i+3+tier]).getCompound("state").getString("Name");
                var actual = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
                h.assertTrue(actual.toString().equals(name), "Stage " + tier + " at " + pos.subtract(door) + " expected " + name + " found " + actual);
            }
        } catch (java.io.IOException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
