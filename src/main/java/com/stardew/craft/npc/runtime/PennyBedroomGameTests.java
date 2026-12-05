package com.stardew.craft.npc.runtime;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.farm.PennyBedroomPacking.Delivery;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.CutsceneSystem;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.network.CutsceneAnchorPayload;
import com.stardew.craft.cutscene.network.CutsceneServerActionPayload;
import com.stardew.craft.cutscene.network.MarkEventSeenPayload;
import com.stardew.craft.cutscene.network.TriggerEventPayload;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.FarmArrivalScene;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.farm.FarmhouseExteriorGameTests;
import com.stardew.craft.farm.FarmhouseInterior;
import com.stardew.craft.farm.FarmhouseRenovation;
import com.stardew.craft.farm.FarmhouseUpgrades;
import com.stardew.craft.mining.StructureLoader;
import com.stardew.craft.item.ModItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class PennyBedroomGameTests {
    private static final String OFFER = PennyBedroom.OFFER;
    private static final List<String> FLAGS = List.of("pennyQuilt0", "pennyQuilt1", "pennyQuilt2", "noQuilt");

    @GameTest(batch = "penny_offers_bedroom_at_residents_oven", templateNamespace = "stardewcraft_farmhouse_exterior", template = "empty", timeoutTicks = 1600)
    public static void pennyOffersBedroomAtResidentsOven(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clock = StardewTimeManager.get();
        int oldTime = clock.getCurrentTime();
        var packets = new ArrayList<CustomPacketPayload>();
        var resident = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "Quilter", packets::add);
        var hostPackets = new ArrayList<CustomPacketPayload>();
        var host = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "Host", hostPackets::add);
        var farms = FarmInstanceRegistry.get(level.getServer());
        var farm = farms.createFarm(host.getUUID(), "Host", "Juniper", FarmType.STANDARD);
        var id = resident.getUUID();
        var friends = NpcFriendshipDataManager.get(level);
        var seen = EventSeenData.get(level);
        var topics = NpcDialogueEventData.get(resident.server);
        var data = PlayerDataManager.getPlayerData(resident);
        try {
            FarmhouseExteriorGameTests.furnishedLegacyCabin(h, level, farm, id);
            var bond = friends.getOrCreate(id, "penny");
            bond.addPoints(3499, 3749);
            h.assertTrue(friends.engage(id,"penny",clock.getAbsoluteDay()) && friends.finishWedding(id,clock.getAbsoluteDay()), "Married fixture");
            EventRegistry.all().stream().filter(e -> !OFFER.equals(e.id()) && !"penny_bedroom_reveal".equals(e.id()) && e.trigger().type().contains(":"))
                    .forEach(e -> seen.markSeen(id, e.id()));
            var home = SpouseResidence.of(level, "penny");
            var door = home.cabin().door();
            clock.setCurrentTime(900);
            h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,"penny"), "Penny present");
            var penny = NpcSpawnManager.getTrackedNpc(level, "penny");
            penny.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(4,1,2)));
            h.assertTrue(enter(resident,door,packets)==0, "3499 points");
            bond.addPoints(1,3749);
            clock.setCurrentTime(890);
            h.assertTrue(enter(resident,door,packets)==0, "Before 15:00");
            clock.setCurrentTime(1150);
            h.assertTrue(enter(resident,door,packets)==0, "After 19:00");
            clock.setCurrentTime(900);
            penny.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.porch()));
            h.assertTrue(enter(resident,door,packets)==0, "Penny out of the house");
            penny.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(4,1,2)));
            h.assertTrue(enter(host,door,hostPackets)==0, "Visitor entering the assistant's home");
            var kitchenChest = home.position(11,1,7);
            level.setBlockAndUpdate(kitchenChest, Blocks.CHEST.defaultBlockState());
            var chest = (net.minecraft.world.level.block.entity.ChestBlockEntity)level.getBlockEntity(kitchenChest);
            chest.setItem(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND,5));
            for(int route=0; route<FLAGS.size(); route++) {
                String flag=FLAGS.get(route);
                var wall = home.position(24,2,0);
                var floor = home.position(24,0,3);
                var livingWall = home.position(4,2,0);
                var livingFloor = home.position(4,0,3);
                var beforeWall = level.getBlockState(wall);
                String beforeFloor = floorStyle(level,floor);
                var beforeLivingWall = level.getBlockState(livingWall);
                String beforeLivingFloor = floorStyle(level,livingFloor);
                clock.setCurrentTime(route%2==0?900:1140);
                long session=enter(resident,door,packets);
                h.assertTrue(session>0, "Enter resident's house at inclusive boundary for " + flag);
                h.assertTrue(packets.stream().anyMatch(msg -> msg instanceof CutsceneAnchorPayload anchor
                        && "penny_oven".equals(anchor.name()) && BlockPos.containing(anchor.x(),anchor.y(),anchor.z()).equals(home.position(4,2,1))),
                        "Oven anchor in this cabin");
                h.assertTrue(level.getBlockState(home.position(4,1,1)).is(com.stardew.craft.block.ModBlocks.COOKING_POT.get())
                        && level.getBlockState(home.position(2,2,1)).is(com.stardew.craft.block.ModBlocks.WALL_KITCHEN_CABINET.get()),"Actual cooking pot and upper cupboard");
                if (route==0) {
                    MarkEventSeenPayload.handle(new MarkEventSeenPayload(OFFER,session), MarriageRecoveryGameTests.context(resident));
                    h.assertFalse(seen.hasSeen(id,OFFER),"Cannot finish without choosing");
                    session=enter(resident,door,packets);
                }
                send(resident,session,"question","choose_penny_bedroom",flag);
                send(resident,session,"question","choose_penny_bedroom",FLAGS.get((route+1)%4));
                h.assertTrue(data.hasMailFlag(flag) && FLAGS.stream().filter(data::hasMailFlag).count()==1,"Exactly one answer");
                PlayerStardewDataAPI.consumeEnergy(resident,100);
                var before=PlayerStardewDataAPI.getEnergy(resident);
                send(resident,session,"eat_item","consume_served_item","stardewcraft:strange_bun");
                var after=PlayerStardewDataAPI.getEnergy(resident);
                h.assertTrue(after>before,"Original Strange Bun gives energy");
                if(route==0) {
                    h.assertTrue(ServerCutsceneTracker.abortSession(resident,session,OFFER),"Interrupt after the food");
                    session=enter(resident,door,packets);
                    send(resident,session,"question","choose_penny_bedroom","noQuilt");
                    send(resident,session,"eat_item","consume_served_item","stardewcraft:strange_bun");
                    h.assertTrue(data.hasMailFlag(flag) && !data.hasMailFlag("noQuilt")
                            && PlayerStardewDataAPI.getEnergy(resident)==after,"Restored selection and one serving");
                }
                send(resident,session,"queue_npc_dialogue","queue_npc_dialogue","penny:event.penny.bedroom.after");
                MarkEventSeenPayload.handle(new MarkEventSeenPayload(OFFER,session), MarriageRecoveryGameTests.context(resident));
                h.assertTrue(seen.hasSeen(id,"4325434") && !seen.hasSeen(host.getUUID(),"4325434")
                        && !PlayerDataManager.getPlayerData(host).hasMailFlag(flag),"Personal seen state and flag");
                h.assertTrue("event.penny.bedroom.after".equals(topics.peekQueuedDialogue(id,"penny")),"After-dialogue");
                h.assertTrue(enter(resident,door,packets)==0,"Already seen");
                if (route==3) h.assertFalse(topics.isActive(id,PennyBedroom.TOPIC),"Refusal never starts work");
                else {
                    topics.onNewDay();
                    topics.onNewDay();
                    h.assertTrue(topics.isActive(id,PennyBedroom.TOPIC),"Still working on mornings one and two");
                    enter(resident,door,packets);
                    h.assertTrue(level.getBlockState(wall)==beforeWall && beforeFloor.equals(floorStyle(level,floor)),
                            "No early changes to the bedroom");
                    if(route==1) {
                        var bed=FarmhouseInterior.bedAt(level,home);
                        h.assertTrue(bed!=null,"Existing bed");
                        var foot=bed.block();
                        var state=level.getBlockState(foot);
                        level.removeBlock(foot,false);
                        topics.onNewDay();
                        h.assertTrue(topics.isActive(id,PennyBedroom.TOPIC),"No bed on the third morning");
                        var loaded=NpcDialogueEventData.load(topics.save(new net.minecraft.nbt.CompoundTag()),level.registryAccess());
                        h.assertTrue(loaded.isActive(id,PennyBedroom.TOPIC),"Zero-day pending state survives save");
                        var moved = FarmhouseInterior.furnishedFloorLocations(level,home)
                                .filter(pos -> pos.distManhattan(foot) >= 4 && pos.distManhattan(home.position(4,1,2)) >= 6)
                                .filter(pos -> BlockPos.betweenClosedStream(pos.offset(-1,0,-1),pos.offset(1,0,1))
                                        .allMatch(cell -> level.isEmptyBlock(cell) && !level.isEmptyBlock(cell.below())))
                                .findFirst().orElseThrow();
                        level.setBlock(moved,state,2|16);
                        h.assertTrue(((com.stardew.craft.block.decor.MapDecorStaticBlock)state.getBlock()).placeExtensions(level,moved,state)
                                && FarmhouseInterior.bedAt(level,home).block().equals(moved), "Restored double bed at a different location");
                    }
                    if (route==2) {
                        var bed = FarmhouseInterior.bedAt(level,home);
                        var foot = bed.block();
                        level.destroyBlock(foot,false);
                        var single = com.stardew.craft.block.ModBlocks.BLUE_PINSTRIPE_BED.get();
                        level.setBlockAndUpdate(foot,single.defaultBlockState());
                        topics.onNewDay();
                        h.assertTrue(topics.isActive(id,PennyBedroom.TOPIC),"Single adult bed does not complete a married couple's wait");
                        level.destroyBlock(foot,false);
                        var wide = com.stardew.craft.block.ModBlocks.BLUE_PINSTRIPE_DOUBLE_BED.get();
                        var state = wide.defaultBlockState();
                        var space = FarmhouseInterior.furnishedFloorLocations(level,home)
                                .filter(pos -> wide.placementPositions(pos,state.getValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING))
                                        .stream().allMatch(cell -> cell.getX() >= home.position(19,1,0).getX()
                                                && level.isEmptyBlock(cell))).findFirst().orElseThrow();
                        level.setBlock(space,state,2|16);
                        h.assertTrue(wide.placeExtensions(level,space,state), "Placed full blue pinstripe double bed");
                    }
                    topics.onNewDay();
                    h.assertFalse(topics.isActive(id,PennyBedroom.TOPIC),"Released when bed present");
                }
                h.assertTrue(level.getBlockEntity(kitchenChest)==chest && chest.getItem(0).getCount()==5,"Inventory in the occupied room unchanged");
                enter(host,door,hostPackets);
                h.assertTrue(level.getBlockState(wall)==beforeWall && beforeFloor.equals(floorStyle(level,floor)),
                        "Guest cannot deliver the resident's waiting remodel");
                enter(resident,door,packets);
                if (route==3) {
                    h.assertTrue(level.getBlockState(wall)==beforeWall && beforeFloor.equals(floorStyle(level,floor)),
                            "Decline preserves bedroom finishes");
                } else {
                    var installedBed=FarmhouseInterior.bedAt(level,home);
                    var expectedBed=List.of(com.stardew.craft.block.ModBlocks.STARRY_DOUBLE_BED,
                            com.stardew.craft.block.ModBlocks.STRAWBERRY_DOUBLE_BED,com.stardew.craft.block.ModBlocks.PIRATE_DOUBLE_BED).get(route).get();
                    h.assertTrue(installedBed!=null && level.getBlockState(installedBed.block()).is(expectedBed),"Theme "+flag+", quilt receipt="+data.hasMailFlag(PennyBedroom.QUILT)+", current bed="+(installedBed==null ? null : level.getBlockState(installedBed.block())));
                    var reveal=packets.stream().filter(TriggerEventPayload.class::isInstance).map(TriggerEventPayload.class::cast)
                            .filter(msg -> "penny_bedroom_reveal".equals(msg.eventId())).findFirst().orElseThrow();
                    h.assertTrue(packets.stream().anyMatch(msg -> msg instanceof CutsceneAnchorPayload a
                            && "quilt_focus".equals(a.name()) && installedBed.block().closerToCenterThan(new net.minecraft.world.phys.Vec3(a.x(),a.y(),a.z()),3)),
                            "Quilt close-up tracks the actual bed");
                    MarkEventSeenPayload.handle(new MarkEventSeenPayload(reveal.eventId(),reveal.sessionId()),MarriageRecoveryGameTests.context(resident));
                    h.assertTrue(seen.hasSeen(id,reveal.eventId()),"Reveal completes for this resident");
                    enter(resident,door,packets);
                    h.assertTrue(packets.stream().noneMatch(msg -> msg instanceof TriggerEventPayload t && reveal.eventId().equals(t.eventId())),
                            "Finished reveal never repeats");
                    String paper=List.of("107","84","95").get(route), flooring=List.of("2","35","1").get(route);
                    var expected=com.stardew.craft.block.ModBlocks.getWallpaperStyleBlock(paper).get();
                    var segment=com.stardew.craft.block.utility.WallpaperBlock.SEGMENT;
                    h.assertTrue(level.getBlockState(wall).is(expected) && level.getBlockState(wall).getValue(segment)
                            .equals(beforeWall.getValue(segment)) && flooring.equals(floorStyle(level,floor)),
                            "Actual bedroom wall and floor use the selected theme");
                    var buildings=com.stardew.craft.building.runtime.BuildingWorldData.get(level.getServer());
                    h.assertTrue(paper.equals(buildings.cabinDecoration(home.cabin(),"Wall_BEDROOM"))
                            && flooring.equals(buildings.cabinDecoration(home.cabin(),"Floor_BEDROOM")), "Stored bedroom finishes");
                    h.assertTrue(com.stardew.craft.farm.FarmhouseWalls.redecorate(resident,wall,"11")>0,"Resident replaces the new wallpaper");
                    enter(resident,door,packets);
                    h.assertTrue(level.getBlockState(wall).is(com.stardew.craft.block.ModBlocks.getWallpaperStyleBlock("11").get()),
                            "Another visit keeps the resident's later choice");
                }
                h.assertTrue(level.getBlockState(livingWall)==beforeLivingWall && beforeLivingFloor.equals(floorStyle(level,livingFloor)),
                        "Living room untouched");
                // Replay a different first-time choice on this fixture. A completed original
                // remodel without its quilt receipt is deliberately preserved by the save migration.
                data.removeMailFlag("pennyRefurbished");
                for (var part : Delivery.values()) data.removeMailFlag(part.receipt);
                seen.clearSeen(id,"penny_bedroom_reveal");
                data.removeMailFlag("stardewcraft_penny_bedroom_surfaces");
                data.removeMailFlag(flag);
                topics.removeRelationshipTopic(id,PennyBedroom.TOPIC);
                seen.clearSeen(id,OFFER);
            }
            StardewCraft.LOGGER.info("[PENNY-BEDROOM] Passed four private choices at the resident kitchen, admission boundaries, absent spouse, host isolation, one serving across retry, three nights, missing bed/restored bed, pending-state reload and initial chest contents. Verified three bedroom wall/floor themes, custom wallpaper after delivery, three themed double beds, reveal camera at the resident bed, completion and repeat-entry isolation.");
        } finally {
            ServerCutsceneTracker.clear(resident);
            ServerCutsceneTracker.clear(host);
            friends.clearPlayer(id);
            farms.deleteFarm(host.getUUID());
            clock.setCurrentTime(oldTime);
        }
        h.succeed();
    }

    @GameTest(batch = "penny_room_survives_robins_nursery_upgrade", templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=1600)
    public static void pennyRoomSurvivesRobinsNurseryUpgrade(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var owner = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"June",ignored -> {});
        var farms = FarmInstanceRegistry.get(owner.server);
        var farm = farms.createFarm(owner.getUUID(),"June","Juniper House",FarmType.STANDARD);
        var home = SpouseResidence.main(farm);
        var chunks = new java.util.HashSet<ChunkPos>();
        for (var center : List.of(farm.getOrigin().offset(199,26,88),home.position(16,1,8))) {
            ChunkPos.rangeClosed(new ChunkPos(center.offset(-35,0,-30)),new ChunkPos(center.offset(46,0,27))).forEach(chunks::add);
        }
        var clock = StardewTimeManager.get();
        int oldDay=clock.getCurrentDay(), oldSeason=clock.getCurrentSeason();
        h.startSequence().thenWaitUntil(() -> FarmhouseExteriorGameTests.awaitChunkWork(h, FarmhouseRenovation.prepareSite(level,chunks), "Load house site"))
                .thenExecute(() -> {
            try {
                h.assertTrue(StructureLoader.loadAndPlaceFarmSchematicWithResult(level,farm.getFarmLayout().schematic(),farm.getOrigin()),
                        "Generate the standard farm");
                farm.markInitialized();
                clock.setCurrentSeason(1);
                clock.setCurrentDay(1);
                h.assertTrue(FarmhouseInterior.prepare(level,farm),"Prepare main farmhouse");
                var upgrades=FarmhouseUpgrades.get(owner.server);
                PlayerStardewDataAPI.setMoney(owner,75000);
                for (int i=0; i<8; i++) owner.getInventory().setItem(i,new ItemStack(ModItems.WOOD_NORMAL.get(),64));
                h.assertTrue(upgrades.purchase(owner,FarmhouseUpgrades.Offer.KITCHEN)==FarmhouseUpgrades.PurchaseResult.ACCEPTED,"Buy kitchen");
                clock.setCurrentDay(4);
                FarmhouseUpgrades.finishDueOrders(level);
                h.assertTrue(upgrades.tier(home.id())==1,"First upgrade delivered");
                var wall=home.position(27,2,8);
                var floor=home.position(24,0,3);
                var paper=com.stardew.craft.block.ModBlocks.getWallpaperStyleBlock("84").get();
                var topics=NpcDialogueEventData.get(owner.server);
                var fence=home.position(25,1,6);
                var post=com.stardew.craft.block.ModBlocks.HARDWOOD_FENCE.get();
                var wornPost=post.defaultBlockState().setValue(com.stardew.craft.block.decor.RuralFenceBlock.CONDITION,1);
                level.setBlockAndUpdate(fence,wornPost);
                h.assertTrue(post.placeExtensions(level,fence,wornPost),"Both halves of the worn fence in the main bedroom");
                PennyBedroom.choose(owner,"pennyQuilt1");
                owner.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(21,1,5)));
                FarmArrivalScene.sample(owner);
                h.assertFalse(level.getBlockState(wall).is(paper),"Wait before delivery");
                for(int day=5;day<=7;day++) {
                    clock.setCurrentDay(day);
                    topics.onNewDay();
                    FarmArrivalScene.sample(owner);
                    h.assertTrue(level.getBlockState(wall).is(paper)==(day==7),"Delivery only on third morning inside");
                }
                h.assertTrue("35".equals(floorStyle(level,floor)),"Strawberry floor in main house");
                var returns=home.position(20,1,7);
                var chest=(com.stardew.craft.blockentity.WoodenChestBlockEntity)level.getBlockEntity(returns);
                h.assertTrue(level.isEmptyBlock(fence) && chest!=null && chest.getColorSelection()==10
                                && chest.getItem(0).is(ModItems.HARDWOOD_FENCE.get()),"Red chest returns a hardwood fence as its original item");
                owner.getInventory().setItem(0,new ItemStack(ModItems.WOOD_HARD.get(),64));
                owner.getInventory().setItem(1,new ItemStack(ModItems.WOOD_HARD.get(),36));
                owner.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(farm.getSpawnPoint()));
                h.assertTrue(upgrades.purchase(owner,FarmhouseUpgrades.Offer.ROOMS)==FarmhouseUpgrades.PurchaseResult.ACCEPTED,"Buy nursery");
                clock.setCurrentDay(10);
                FarmhouseUpgrades.finishDueOrders(level);
                h.assertTrue(upgrades.tier(home.id())==2,"Second upgrade delivered");
                h.assertTrue(level.getBlockState(wall).is(paper) && "35".equals(floorStyle(level,floor)),
                        "Main bedroom finish survives nursery construction");
                h.assertTrue(level.isEmptyBlock(home.position(24,2,0)), "Wallpaper leaves the new nursery passage open");
                h.assertTrue(level.getBlockEntity(returns)==chest && chest.getItem(0).getCount()==1,
                        "The unopened return chest and its contents survive the upgrade");
                var nursery=home.position(29,3,-6);
                h.assertTrue(level.getBlockEntity(nursery) instanceof com.stardew.craft.blockentity.DecorBlockEntity
                                && !"35".equals(floorStyle(level,nursery)),"Nursery keeps its own floor");
                StardewCraft.LOGGER.info("[PENNY-HOUSE] Passed standard farm generation, Robin kitchen and nursery orders, three mornings in the main bedroom, retained strawberry finishes, unopened red chest with hardwood fence and untouched nursery.");
            } finally {
                farms.deleteFarm(owner.getUUID());
                clock.setCurrentSeason(oldSeason);
                clock.setCurrentDay(oldDay);
            }
        }).thenSucceed();
    }

    @GameTest(batch = "penny_returns_the_residents_furniture", templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=1600)
    public static void pennyReturnsTheResidentsFurniture(GameTestHelper h) {
        var level=h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var host=MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Host",ignored -> {});
        var resident=MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Quilter",ignored -> {});
        var farms=FarmInstanceRegistry.get(host.server);
        var farm=farms.createFarm(host.getUUID(),"Host","Penny Packing",FarmType.STANDARD);
        try {
            FarmhouseExteriorGameTests.furnishedLegacyCabin(h,level,farm,resident.getUUID());
            var home=SpouseResidence.ofResident(level,farm,resident.getUUID());
            var chestBlock=com.stardew.craft.block.ModBlocks.WOODEN_CHEST.get();
            var originalChest=home.position(20,1,7);
            level.setBlockAndUpdate(originalChest,chestBlock.defaultBlockState());
            var oldChest=(com.stardew.craft.blockentity.WoodenChestBlockEntity)level.getBlockEntity(originalChest);
            oldChest.setItem(0,new ItemStack(net.minecraft.world.item.Items.EMERALD,5));
            var pot=home.position(21,1,7);
            level.setBlockAndUpdate(pot,com.stardew.craft.block.ModBlocks.GARDEN_POT.get().defaultBlockState());
            var oldPot=level.getBlockEntity(pot);
            var dresserPos=home.position(23,1,7);
            var dresser=com.stardew.craft.block.ModBlocks.DRESSER_1.get();
            level.setBlockAndUpdate(dresserPos,dresser.defaultBlockState());
            var drawer=(net.minecraft.world.Container)level.getBlockEntity(dresserPos);
            drawer.setItem(0,new ItemStack(net.minecraft.world.item.Items.IRON_INGOT,7));
            var painting=(com.stardew.craft.block.decor.WallDecalBlock)com.stardew.craft.block.ModBlocks.FIRST_PAINTING.get();
            var painted=home.position(24,3,1);
            var picture=painting.defaultBlockState().setValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING,net.minecraft.core.Direction.SOUTH);
            level.setBlock(painted,picture,2);
            h.assertTrue(painting.placeExtensions(level,painted,picture),"Hang the original first painting on the north bedroom wall");
            var bed=FarmhouseInterior.bedAt(level,home).block();
            var desk=(com.stardew.craft.block.decor.DesertPrizeFurniture)com.stardew.craft.block.ModBlocks.HALEY_COMPUTER_DESK.get();
            var root=home.position(24,1,5);
            var deskState=desk.defaultBlockState();
            level.setBlock(root,deskState,2);
            h.assertTrue(desk.placeExtensions(level,root,deskState),"Install a genuine four-cell desk");
            var parts=desk.placementPositions(root,deskState.getValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING));
            var table=com.stardew.craft.block.ModBlocks.OAK_TABLE.get();
            var living=home.position(12,1,4);
            level.setBlockAndUpdate(living,table.defaultBlockState());
            var tables=new ArrayList<BlockPos>();
            var expectedNames=new java.util.HashSet<String>();
            for(int x=19;x<=27 && tables.size()<38;x++) for(int z=1;z<=7 && tables.size()<38;z++) {
                var pos=home.position(x,1,z);
                if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())) continue;
                var state=table.defaultBlockState();
                if (tables.isEmpty()) state=state.setValue(com.stardew.craft.block.utility.OakTableBlock.HAS_CLOTH,true)
                        .setValue(com.stardew.craft.block.utility.OakTableBlock.CLOTH_STYLE,2);
                level.setBlockAndUpdate(pos,state);
                var display=(com.stardew.craft.blockentity.TableDisplayBlockEntity)level.getBlockEntity(pos);
                var gem=new ItemStack(net.minecraft.world.item.Items.DIAMOND);
                String name="Cut "+tables.size();
                PortItemData.set(gem, com.stardew.craft.port.net.minecraft.core.component.DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal(name));
                display.setDisplayItem(gem);
                if (tables.isEmpty()) display.setClothColor(4);
                expectedNames.add(name);
                tables.add(pos);
            }
            h.assertTrue(tables.size()==38,"Two chest loads of distinct items");
            long expectedDressed=tables.stream().filter(pos -> level.getBlockState(pos)
                    .getValue(com.stardew.craft.block.utility.OakTableBlock.HAS_CLOTH)).count();
            var obstructions=new ArrayList<BlockPos>();
            for(int x=19;x<=27;x++) for(int z=1;z<=7;z++) {
                var lid=home.position(x,2,z);
                if (level.isEmptyBlock(lid)) {
                    level.setBlockAndUpdate(lid,Blocks.GLASS.defaultBlockState());
                    obstructions.add(lid);
                }
            }
            // The desk's upper cells will be vacated too. Occupy the two floor cells that could still take boxes.
            var blockers=new ArrayList<net.minecraft.world.entity.decoration.ArmorStand>();
            for (var cell : parts) {
                if (cell.getY()!=root.getY()) continue;
                var stand=new net.minecraft.world.entity.decoration.ArmorStand(level,cell.getX()+.5,cell.getY(),cell.getZ()+.5);
                level.addFreshEntity(stand);
                blockers.add(stand);
            }
            PennyBedroom.choose(resident,"pennyQuilt0");
            var topics=NpcDialogueEventData.get(resident.server);
            for (int i=0;i<3;i++) topics.onNewDay();
            h.assertFalse(topics.isActive(resident.getUUID(),PennyBedroom.TOPIC),"Theme due");
            resident.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.cabin().door()));
            FarmArrivalScene.crossedFarmhouseEntry(resident,home.cabin().door());
            FarmArrivalScene.sample(resident);
            h.assertTrue(tables.stream().allMatch(pos -> level.getBlockState(pos).is(table))
                    && parts.stream().allMatch(pos -> level.getBlockState(pos).is(desk)), "No chest space leaves everything intact");
            for (var stand : blockers) stand.discard();
            for (var cell : obstructions) level.removeBlock(cell,false);
            host.setPos(resident.position());
            FarmArrivalScene.crossedFarmhouseEntry(host,home.cabin().door());
            FarmArrivalScene.sample(host);
            h.assertTrue(level.getBlockState(root).is(desk),"Visiting host cannot pack another player's belongings");
            FarmArrivalScene.crossedFarmhouseEntry(resident,home.cabin().door());
            FarmArrivalScene.sample(resident);
            var names=new java.util.HashSet<String>();
            int returnedBeds=0;
            int boxes=0,returnedTables=0,returnedDesks=0,returnedArt=0,dressed=0,tinted=0,diamonds=0;
            ItemStack tintedTable=ItemStack.EMPTY;
            for(int x=19;x<=27;x++) for(int z=1;z<=7;z++) {
                var pos=home.position(x,1,z);
                if (pos.equals(originalChest) || !(level.getBlockEntity(pos) instanceof com.stardew.craft.blockentity.WoodenChestBlockEntity box)) continue;
                boxes++;
                var restoredBox=(com.stardew.craft.blockentity.WoodenChestBlockEntity)net.minecraft.world.level.block.entity.BlockEntity
                        .loadStatic(pos,level.getBlockState(pos),box.saveWithFullMetadata());
                h.assertTrue(restoredBox!=null && restoredBox.getColorSelection()==1,"Chest color saved and reloaded");
                for (int slot=0;slot<box.getContainerSize();slot++)
                    h.assertTrue(ItemStack.matches(box.getItem(slot),restoredBox.getItem(slot)),"Stored components and count survive reload");
                h.assertTrue(box.getColorSelection()==1,"Forest theme blue chest");
                for(int i=0;i<box.getContainerSize();i++) {
                    var item=box.getItem(i);
                    if (item.is(table.asItem())) {
                        returnedTables+=item.getCount();
                        var props=PortItemData.get(item, com.stardew.craft.port.net.minecraft.core.component.DataComponents.BLOCK_STATE);
                        if (props!=null && Boolean.TRUE.equals(props.get(com.stardew.craft.block.utility.OakTableBlock.HAS_CLOTH))) {
                            dressed+=item.getCount();
                            var cloth=PortItemData.get(item, com.stardew.craft.port.net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA).copyTag();
                            h.assertFalse(cloth.contains("DisplayItem"),"Display item is packed separately");
                            if (cloth.getInt("ClothColor")==4) {
                                tinted+=item.getCount();
                                tintedTable=item;
                            }
                        }
                    } else if(item.is(desk.asItem())) returnedDesks+=item.getCount();
                    else if(item.is(painting.asItem())) returnedArt+=item.getCount();
                    else if(item.is(net.minecraft.world.item.Items.DIAMOND)) {
                        diamonds+=item.getCount();
                        names.add(item.getHoverName().getString());
                    } else if(item.is(com.stardew.craft.block.ModBlocks.BED_2.get().asItem())) returnedBeds+=item.getCount();
                    else h.assertTrue(item.isEmpty() || item.is(com.stardew.craft.block.ModBlocks.TABLE_PLANT.get().asItem()) || item.is(com.stardew.craft.block.ModBlocks.BIRCH_END_TABLE.get().asItem()) || item.is(com.stardew.craft.block.ModBlocks.SMALL_PINE.get().asItem()) || item.is(com.stardew.craft.block.ModBlocks.MANICURED_PINE.get().asItem()) || item.is(com.stardew.craft.block.ModBlocks.BIRCH_TABLE.get().asItem()) || item.is(com.stardew.craft.block.ModBlocks.SMALL_CRYSTAL.get().asItem()) || item.is(com.stardew.craft.block.ModBlocks.CHAIR_3.get().asItem()) || item.is(com.stardew.craft.block.ModBlocks.NIGHT_SKY_DECAL_1.get().asItem()) || item.is(com.stardew.craft.block.ModBlocks.NIGHT_SKY_DECAL_2.get().asItem()) || item.is(com.stardew.craft.block.ModBlocks.NIGHT_SKY_DECAL_3.get().asItem()),"Only recovered belongings or obstructed bedroom gifts in new chests");
                }
            }
            h.assertTrue(boxes==2 && returnedBeds==1 && returnedTables==38 && returnedDesks==1 && returnedArt==1 && dressed==expectedDressed && tinted==1 && diamonds==38
                    && names.equals(expectedNames), "All 38 distinct gems, 38 tables and one desk recovered exactly once");
            h.assertTrue(parts.stream().noneMatch(pos -> level.getBlockState(pos).is(desk))
                    && level.getBlockEntity(originalChest)==oldChest && oldChest.getItem(0).getCount()==5
                    && !level.getBlockState(painted).is(painting) && level.getBlockEntity(dresserPos)==drawer && drawer.getItem(0).getCount()==7
                    && level.getBlockEntity(pot)==oldPot && level.getBlockState(bed).is(com.stardew.craft.block.ModBlocks.STARRY_DOUBLE_BED.get())
                    && level.getBlockState(living).is(table),"No residual furniture halves, existing storage, pot, bed and living room untouched");
            var returnedToRoom=tables.stream().filter(level::isEmptyBlock).findFirst().orElseThrow();
            resident.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,tintedTable.copy());
            var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atBottomCenterOf(returnedToRoom),net.minecraft.core.Direction.UP,returnedToRoom.below(),false);
            var placement=new net.minecraft.world.item.context.UseOnContext(resident,net.minecraft.world.InteractionHand.MAIN_HAND,hit);
            h.assertTrue(tintedTable.getItem().useOn(placement).consumesAction(),"Place the returned table using its item");
            var restoredTable=(com.stardew.craft.blockentity.TableDisplayBlockEntity)level.getBlockEntity(returnedToRoom);
            h.assertTrue(!restoredTable.hasDisplayItem() && restoredTable.getClothColor()==4
                    && level.getBlockState(returnedToRoom).getValue(com.stardew.craft.block.utility.OakTableBlock.CLOTH_STYLE)==2,
                    "Replaced table keeps its cloth and tint, with an empty top");
            FarmArrivalScene.crossedFarmhouseEntry(resident,home.cabin().door());
            FarmArrivalScene.sample(resident);
            h.assertTrue(level.getBlockState(returnedToRoom).is(table),"Later visits keep furniture placed after delivery");
            StardewCraft.LOGGER.info("[PENNY-PACK] Passed occupied return sites and retry, guest isolation, 38 differently named tabletop diamonds, 38 tables, tinted cloth, one complete desk, original first painting, two saved and reloaded blue chests, protected previous chest, stocked dresser, garden pot, adult bed, living room and later edits.");
        } finally {
            farms.deleteFarm(host.getUUID());
        }
        h.succeed();
    }

    private static String floorStyle(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        return ((com.stardew.craft.blockentity.DecorBlockEntity)level.getBlockEntity(pos)).getStyleId();
    }

    private static long enter(ServerPlayer who, BlockPos door, List<CustomPacketPayload> packets) {
        packets.clear();
        who.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(door));
        who.tickCount=0;
        FarmArrivalScene.crossedFarmhouseEntry(who,door);
        CutsceneSystem.onPlayerTick(new PlayerTickEvent.Post(who));
        return packets.stream().filter(TriggerEventPayload.class::isInstance).map(TriggerEventPayload.class::cast)
                .filter(p -> OFFER.equals(p.eventId())).mapToLong(TriggerEventPayload::sessionId).findFirst().orElse(0);
    }

    private static void send(ServerPlayer player,long session,String cmd,String action,String value) {
        var list=EventRegistry.getById(OFFER).rawCommands();
        for(int i=0;i<list.size();i++) {
            var step=list.get(i);
            if (!cmd.equals(step.get("cmd").getAsString()) || ("question".equals(cmd) && !step.has("unless_mail"))) continue;
            CutsceneServerActionPayload.handle(new CutsceneServerActionPayload(OFFER,session,i,action,value),MarriageRecoveryGameTests.context(player));
            return;
        }
        throw new AssertionError(cmd);
    }
}
