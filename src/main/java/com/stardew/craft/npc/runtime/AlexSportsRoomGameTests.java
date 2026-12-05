package com.stardew.craft.npc.runtime;

import com.stardew.craft.farm.FarmhouseExteriorGameTests;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.CutsceneSystem;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.network.*;
import com.stardew.craft.cutscene.server.*;
import com.stardew.craft.farm.*;
import com.stardew.craft.mining.StructureLoader;
import com.stardew.craft.money.SharedMoneyData;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.shop.SaloonService;
import com.stardew.craft.shop.SaloonSportsRoom;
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
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class AlexSportsRoomGameTests {
    private static final String OFFER = "alex_secret_project", TOWN = "alex_sunday_reminder", GAME = "alex_saloon_game";

    @GameTest(batch = "alex_funds_sunday_sports_room", templateNamespace="stardewcraft_farmhouse_exterior", template="empty", timeoutTicks=1500)
    public static void alexFundsSundaySportsRoom(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clock = StardewTimeManager.get();
        int year=clock.getCurrentYear(), season=clock.getCurrentSeason(), day=clock.getCurrentDay(), time=clock.getCurrentTime();
        var packets = new ArrayList<CustomPacketPayload>();
        var spouse = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Farmer",packets::add);
        var guest = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Neighbor",ignored -> {});
        var registry = FarmInstanceRegistry.get(spouse.server);
        var farm = registry.createFarm(spouse.getUUID(),"Farmer","Sunday",FarmType.STANDARD);
        var home = SpouseResidence.main(farm);
        var friends = NpcFriendshipDataManager.get(level);
        var seen = EventSeenData.get(level);
        var data = PlayerDataManager.getPlayerData(spouse);
        var tv = SaloonSportsRoom.TELEVISION;
        var chunks = new java.util.HashSet<net.minecraft.world.level.ChunkPos>();
        for (var center : List.of(home.position(16,1,8),farm.getOrigin().offset(199,26,88)))
            net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(center.offset(-35,0,-30)),
                    new net.minecraft.world.level.ChunkPos(center.offset(46,0,27))).forEach(chunks::add);
        h.startSequence().thenWaitUntil(() -> FarmhouseExteriorGameTests.awaitChunkWork(h, FarmhouseRenovation.prepareSite(level,chunks),"Wait for farm chunks"))
                .thenExecute(() -> {
            try {
                h.assertTrue(StructureLoader.loadAndPlaceFarmSchematicWithResult(level,farm.getFarmLayout().schematic(),farm.getOrigin()),"Generate standard farm");
                farm.markInitialized();
                clock.setCurrentYear(1); clock.setCurrentSeason(1); clock.setCurrentDay(1);
                h.assertTrue(FarmhouseInterior.prepare(level,farm),"Build farmhouse interior");
                PlayerStardewDataAPI.setMoney(spouse,10000);
                for (int slot=0;slot<8;slot++) spouse.getInventory().setItem(slot,new net.minecraft.world.item.ItemStack(com.stardew.craft.item.ModItems.WOOD_NORMAL.get(),64));
                var upgrades = FarmhouseUpgrades.get(spouse.server);
                h.assertTrue(upgrades.purchase(spouse,FarmhouseUpgrades.Offer.KITCHEN)==FarmhouseUpgrades.PurchaseResult.ACCEPTED,"Order kitchen");
                clock.setCurrentDay(4);
                FarmhouseUpgrades.finishDueOrders(level);
                h.assertTrue(upgrades.tier(farm.getInstanceId())==1,"Wedding-ready farmhouse");
                clock.setCurrentDay(6); clock.setCurrentTime(500);
                var id = spouse.getUUID();
                var bond = friends.getOrCreate(id,"alex");
                bond.addPoints(3499,3749);
                h.assertTrue(friends.engage(id,"alex",clock.getAbsoluteDay()) && friends.finishWedding(id,clock.getAbsoluteDay()),"Set up marriage");
                PlayerStardewDataAPI.setMoney(guest,2000);
                PlayerStardewDataAPI.setMoney(spouse,3000);
                SharedMoneyData.get().merge(spouse,guest);
                var required = EventRegistry.getById(OFFER).preconditions();
                clock.setCurrentYear(2);
                h.assertFalse(ServerPreconditionEvaluator.evaluate(spouse,level,required),"3499 points");
                bond.addPoints(1,3749);
                clock.setCurrentYear(1);
                h.assertFalse(ServerPreconditionEvaluator.evaluate(spouse,level,required),"No offer in year one");
                clock.setCurrentYear(2); clock.setCurrentDay(7);
                h.assertFalse(ServerPreconditionEvaluator.evaluate(spouse,level,required),"No offer on Sunday");
                spouse.setPos(29.5,64,18.5);
                h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,TOWN),"Sunday alone cannot unlock the room");
                clock.setCurrentDay(6); clock.setCurrentTime(510);
                h.assertFalse(ServerPreconditionEvaluator.evaluate(spouse,level,required),"08:30 too late");
                clock.setCurrentTime(500);
                var start = exitHouse(h,spouse,home,packets);
                action(spouse,start,"question","queue_npc_dialogue","alex:event.alex.sports.after_refusal");
                finish(spouse,start);
                h.assertTrue(seen.hasSeen(id,"3917587") && !data.hasMailFlag("gaveAlexMoney") &&
                        PlayerStardewDataAPI.getMoney(guest)==5000 &&
                        "event.alex.sports.after_refusal".equals(NpcDialogueEventData.get(spouse.server).peekQueuedDialogue(id,"alex")), "Refusal keeps the wallet and leaves the personal response");

                seen.clearSeen(id,OFFER); // Second playthrough, same generated site and wallet.
                start = exitHouse(h,spouse,home,packets);
                PlayerStardewDataAPI.removeMoney(guest,1);
                action(spouse,start,"question","fund_alex_project","");
                h.assertTrue(!data.hasMailFlag("gaveAlexMoney") && !seen.hasSeen(id,OFFER) && PlayerStardewDataAPI.getMoney(spouse)==4999
                        && packets.stream().anyMatch(AbortCutscenePayload.class::isInstance),"Debit lost race, client released and offer retryable");
                h.assertFalse(ServerPreconditionEvaluator.evaluate(spouse,level,required),"4999 cannot open offer");
                PlayerStardewDataAPI.addMoney(guest,1);
                start = exitHouse(h,spouse,home,packets);
                action(spouse,start,"question","fund_alex_project","");
                action(spouse,start,"question","fund_alex_project","");
                finish(spouse,start);
                h.assertTrue(data.hasMailFlag("gaveAlexMoney") && PlayerStardewDataAPI.getMoney(guest)==0 && seen.hasSeen(id,OFFER),"Exactly one shared debit");
                spouse.setPos(29.5,64,18.5);
                h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(spouse,TOWN),"Saturday payment waits for Sunday");
                clock.setCurrentDay(7);
                guest.setPos(spouse.position());
                h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(guest,TOWN),"Shared wallet does not share the personal event");
                h.assertTrue(level.getBlockState(tv.below()).is(ModBlocks.BARREL.get()),"Original bundled storeroom");
                var preserved = new BlockPos(52,36,-1);
                h.assertTrue(level.getBlockState(preserved).is(ModBlocks.BARREL.get()),"Fixture starts with bundled barrel");
                level.setBlockAndUpdate(preserved,Blocks.CHEST.defaultBlockState());
                var chest = (net.minecraft.world.Container)level.getBlockEntity(preserved);
                chest.setItem(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND,3));
                var chairPos = SaloonSportsRoom.EAST_CHAIR;
                var wallBall = SaloonSportsRoom.WALL_BALL;
                var frames = SaloonSportsRoom.TEAM_FRAMES;
                var lamp = SaloonSportsRoom.WALL_LAMP;
                var keptLamp = new BlockPos(52,38,-2);
                var keptWall = new BlockPos(53,37,-3);
                level.setBlockAndUpdate(keptWall, Blocks.BLUE_TERRACOTTA.defaultBlockState());
                var lit = net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;
                level.setBlockAndUpdate(keptLamp, level.getBlockState(keptLamp).setValue(lit,false));
                level.setBlockAndUpdate(lamp, Blocks.BOOKSHELF.defaultBlockState());
                level.setBlockAndUpdate(frames.above(), Blocks.CHEST.defaultBlockState());
                var mementoChest = (net.minecraft.world.Container) level.getBlockEntity(frames.above());
                mementoChest.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD));
                level.setBlockAndUpdate(chairPos.above(), Blocks.CHEST.defaultBlockState());
                start = enter(h,spouse,TOWN,packets);
                action(spouse,start,"set_flag","set_flag",SaloonService.SPORTS_ROOM_FLAG);
                finish(spouse,start);
                h.assertTrue(seen.hasSeen(id,"3917589") && data.hasMailFlag(SaloonService.SPORTS_ROOM_FLAG)
                        && level.getBlockState(tv).is(ModBlocks.TV_1.get()) && level.getBlockState(tv).getValue(com.stardew.craft.block.tv.TVBlock.SPORTS_BROADCAST) && level.getBlockState(tv.below()).is(ModBlocks.OAK_BEDSIDE_CABINET.get()),"Install television on its cabinet");
                for (var entry : java.util.Map.of(new BlockPos(51,37,-2),ModBlocks.RADIO.get(),new BlockPos(53,36,-1),ModBlocks.POTTED_PLANT_1.get(),
                        new BlockPos(49,36,1),ModBlocks.CARPET_2.get(),new BlockPos(47,36,3),ModBlocks.STOOL.get(),new BlockPos(52,36,3),ModBlocks.STOOL.get(),
                        new BlockPos(45,36,0),ModBlocks.BARREL.get()).entrySet())
                    h.assertTrue(level.getBlockState(entry.getKey()).is(entry.getValue()),"Room furnishing "+entry.getKey()+" = "+level.getBlockState(entry.getKey()));
                h.assertTrue(level.getBlockState(chairPos.above()).is(Blocks.CHEST) && level.isEmptyBlock(chairPos),
                        "Leave a player obstruction untouched without placing half a chair");
                h.assertTrue(level.getBlockState(wallBall).is(ModBlocks.SALOON_WALL_GRIDBALL.get())
                        && level.isEmptyBlock(frames) && level.getBlockEntity(frames.above()) == mementoChest,
                        "One blocked wall display does not prevent the other from mounting");
                h.assertTrue(level.getBlockState(SaloonSportsRoom.TEAM_HELMET).is(ModBlocks.SALOON_TEAM_HELMET.get())
                        && level.getBlockState(lamp).is(Blocks.BOOKSHELF) && level.getBlockState(new BlockPos(47,38,-2)).is(ModBlocks.LIGHT_1.get()),
                        "Protected helmet and pending central lamp leave the old lights in place");
                for (int row=0; row<4; row++)
                    h.assertTrue(level.getBlockState(new BlockPos(49,36+row,-3)) == ModBlocks.SALOON_SPORTS_PANELLING.get().panel(row),
                            "Original timber courses above and below the television: "+row);
                h.assertTrue(level.getBlockState(keptWall).is(Blocks.BLUE_TERRACOTTA)
                        && !level.getBlockState(new BlockPos(45,37,-3)).is(ModBlocks.SALOON_SPORTS_PANELLING.get()),
                        "Preserve a player wall and the masonry return");
                level.removeBlock(lamp, false);
                h.assertTrue(mementoChest.getItem(0).is(net.minecraft.world.item.Items.EMERALD),
                        "Keep the stored item above the radio during the public remodel");
                level.removeBlock(wallBall,false); // Restore the previous release's empty wall.
                SaloonService.onEnter(guest);
                h.assertTrue(level.getBlockState(SaloonSportsRoom.TEAM_PENNANT).is(ModBlocks.SALOON_TEAM_PENNANT.get()),
                        "Relocating the original west light frees the pennant on this visit");
                var legacy = new net.minecraft.nbt.CompoundTag();
                legacy.putBoolean("Installed", true);
                var oldStool = new BlockPos(47,36,3);
                level.destroyBlock(oldStool, false);
                level.getDataStorage().set(SaloonSportsRoom.DATA_KEY, SaloonSportsRoom.load(legacy, level.registryAccess()));
                level.removeBlock(chairPos.above(), false);
                SaloonService.onEnter(guest);
                h.assertTrue(level.isEmptyBlock(oldStool),"Migrating the previous room preserves its missing stool");
                h.assertTrue(level.getBlockState(wallBall).is(ModBlocks.SALOON_WALL_GRIDBALL.get())
                        && level.isEmptyBlock(frames), "Old rooms acquire the ball while the frames stay pending");
                h.assertTrue(level.getBlockState(lamp).is(ModBlocks.LIGHT_1.get()) && level.getBlockState(lamp).getValue(lit)
                        && level.getBlockState(SaloonSportsRoom.TEAM_PENNANT).is(ModBlocks.SALOON_TEAM_PENNANT.get()) && level.getBlockState(keptLamp).is(ModBlocks.LIGHT_1.get())
                        && !level.getBlockState(keptLamp).getValue(lit), "Install the central light and preserve the customized side lamp");
                PortBlockInteraction.stateUseWithoutItem(level.getBlockState(lamp), level,guest,new net.minecraft.world.phys.BlockHitResult(
                        lamp.getCenter(),net.minecraft.core.Direction.SOUTH,lamp,false));
                level.removeBlock(SaloonSportsRoom.TEAM_PENNANT, false);
                level.removeBlock(wallBall, false);
                level.removeBlock(frames.above(), false);
                var support = frames.above().north();
                var originalWall = level.getBlockState(support);
                level.removeBlock(support, false);
                SaloonService.onEnter(guest);
                h.assertTrue(level.isEmptyBlock(frames) && level.isEmptyBlock(frames.above()),
                        "Both wall cells need backing before any frame is mounted");
                level.setBlockAndUpdate(support, originalWall);
                SaloonService.onEnter(guest);
                h.assertTrue(level.getBlockState(frames).is(ModBlocks.SALOON_TEAM_FRAMES.get())
                        && level.getBlockState(frames.above()).is(ModBlocks.SALOON_TEAM_FRAMES.get())
                        && level.isEmptyBlock(wallBall) && level.isEmptyBlock(SaloonSportsRoom.TEAM_PENNANT) && !level.getBlockState(lamp).getValue(lit),
                        "Recover existing pennant ownership and restore only the missing display");
                var back = chairPos.above();
                var hit = new net.minecraft.world.phys.BlockHitResult(back.getCenter(),net.minecraft.core.Direction.WEST,back,false);
                for (var cell : List.of(chairPos, back)) {
                    var state = level.getBlockState(cell);
                    h.assertTrue(state.is(ModBlocks.DINING_CHAIR_WOOD.get())
                            && state.getValue(com.stardew.craft.block.utility.DyeableChairBlock.COLOR)==4,
                            "Mint cushion on both chair cells after visitor entry: "+cell+" "+state);
                }
                PortBlockInteraction.stateUseWithoutItem(level.getBlockState(back), level,guest,hit);
                h.assertTrue(guest.isPassenger() && guest.getDirection()==net.minecraft.core.Direction.WEST
                        && Math.abs(guest.getY()+com.stardew.craft.entity.seat.AnimatedDecorSeat.HIPS_FROM_FEET-chairPos.getY()-9.0/16.0)<.001,
                        "Visitor sits facing west at the cushion height");
                PortBlockInteraction.stateUseWithoutItem(level.getBlockState(back), level,spouse,hit);
                h.assertFalse(spouse.isPassenger(),"Occupied seat stays with its rider");
                guest.stopRiding();
                PortBlockInteraction.stateUseWithoutItem(level.getBlockState(back), level,spouse,hit);
                h.assertTrue(spouse.isPassenger(),"Second player takes the vacated seat");
                level.destroyBlock(chairPos,false);
                SaloonService.onEnter(guest);
                h.assertTrue(!spouse.isPassenger() && level.isEmptyBlock(chairPos) && level.isEmptyBlock(back),
                        "Removed furniture stays removed on revisit");
                SaloonSportsRoom.install(level);
                h.assertTrue(level.getBlockEntity(preserved)==chest && chest.getItem(0).getCount()==3,"Keep player storage on unlock and revisit");
                for (var spot : java.util.Map.of("alex","alex_saloon_sports","shane","shane_saloon_sports",
                        "gus","gus_schedule_07","kent","kent_saloon_sports","george","george_schedule_10").entrySet()) {
                    String schedule = switch (spot.getKey()) {
                        case "alex" -> "marriage_Sun";
                        case "shane" -> "Sun";
                        default -> "sunday";
                    };
                    var route = NpcScheduleRuntimeService.auditDayPlan(level,spot.getKey(),schedule);
                    h.assertTrue(route.stream().anyMatch(node -> spot.getValue().equals(node.point())),"Sunday seat for "+spot.getKey());
                }
                clock.setCurrentDay(8); clock.setCurrentTime(1080);
                spouse.setPos(26.5,36,17.5); guest.setPos(spouse.position());
                h.assertFalse(ServerCutsceneTracker.requestEnterAreaEvent(guest,GAME),"Public television, personal reveal");
                start = enter(h,spouse,GAME,packets);
                action(spouse,start,"queue_npc_dialogue","queue_npc_dialogue","alex:event.alex.sports.after_game");
                finish(spouse,start);
                h.assertTrue(seen.hasSeen(id,"3917590") && "event.alex.sports.after_game".equals(NpcDialogueEventData.get(spouse.server).peekQueuedDialogue(id,"alex"))
                        && !ServerCutsceneTracker.requestEnterAreaEvent(spouse,GAME),"Reveal on later Monday, follow-up and no replay");
                StardewCraft.LOGGER.info("[ALEX-SPORTS] Generated farmhouse, refusal, competing shared debit and retry, Sunday public renovation, legacy room migration, obstructed chair, two riders, wall mounts with delayed support, preserved chest and Monday spouse reveal passed");
            } finally {
                data.removeMailFlag(SaloonService.SPORTS_ROOM_FLAG);
                friends.clearPlayer(spouse.getUUID()); registry.deleteFarm(spouse.getUUID());
                clock.setCurrentYear(year); clock.setCurrentSeason(season); clock.setCurrentDay(day); clock.setCurrentTime(time);
            }
        }).thenSucceed();
    }

    private static TriggerEventPayload exitHouse(GameTestHelper h, ServerPlayer spouse, SpouseResidence home, List<CustomPacketPayload> packets) {
        var priorVisits = new java.util.HashSet<String>();
        while (true) {
            spouse.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.porch()));
            FarmArrivalScene.crossedFarmhouseExit(spouse,home.farm().farmhouseFrontDoor());
            packets.clear(); spouse.tickCount=0;
            CutsceneSystem.onPlayerTick(new PlayerTickEvent.Post(spouse));
            var start = packets.stream().filter(TriggerEventPayload.class::isInstance)
                    .map(TriggerEventPayload.class::cast).findFirst().orElse(null);
            if (start == null) {
                var broadcast = packets.stream().filter(FarmVisitPayload.class::isInstance)
                        .map(FarmVisitPayload.class::cast).findFirst().orElse(null);
                h.assertTrue(broadcast != null, "Expected a farm visit at 08:20 after "+priorVisits);
                h.assertTrue(priorVisits.add(broadcast.eventId()), "Unfinished household visit "+broadcast.eventId());
                MarkEventSeenPayload.handle(new MarkEventSeenPayload(broadcast.eventId(),broadcast.sessionId()),
                        MarriageRecoveryGameTests.context(spouse));
                continue;
            }
            if (OFFER.equals(start.eventId())) {
                action(spouse,start,"scene_spouse_porch","scene_spouse_porch","");
                h.assertTrue(spouse.position().distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.porch()))<4,"Story takes place at the resident's own door");
                return start;
            }
            // A new year-two test farmer can have earlier porch visits queued ahead of Alex.
            h.assertTrue(priorVisits.add(start.eventId()),"Unfinished earlier farm visit "+start.eventId());
            finish(spouse,start);
        }
    }

    private static TriggerEventPayload enter(GameTestHelper h, ServerPlayer player, String id, List<CustomPacketPayload> packets) {
        packets.clear();
        h.assertTrue(ServerCutsceneTracker.requestEnterAreaEvent(player,id),"Entry "+id);
        return opening(packets,id);
    }

    private static TriggerEventPayload opening(List<CustomPacketPayload> packets, String id) {
        return packets.stream().filter(TriggerEventPayload.class::isInstance).map(TriggerEventPayload.class::cast)
                .filter(p -> p.eventId().equals(id)).findFirst().orElseThrow(() -> new IllegalStateException("No opening packet for "+id));
    }

    private static void action(ServerPlayer player, TriggerEventPayload start, String command, String action, String value) {
        var steps = EventRegistry.getById(start.eventId()).rawCommands();
        for (int i=0;i<steps.size();i++) if (command.equals(steps.get(i).get("cmd").getAsString())) {
            CutsceneServerActionPayload.handle(new CutsceneServerActionPayload(start.eventId(),start.sessionId(),i,action,value),MarriageRecoveryGameTests.context(player));
            return;
        }
        throw new IllegalStateException("Missing "+command);
    }

    private static void finish(ServerPlayer player, TriggerEventPayload start) {
        MarkEventSeenPayload.handle(new MarkEventSeenPayload(start.eventId(),start.sessionId()),MarriageRecoveryGameTests.context(player));
    }
}
