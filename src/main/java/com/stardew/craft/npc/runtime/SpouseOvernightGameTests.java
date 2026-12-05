package com.stardew.craft.npc.runtime;

import com.stardew.craft.farm.FarmhouseExteriorGameTests;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.BedDecorBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.farm.*;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.mining.StructureLoader;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.util.HashSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class SpouseOvernightGameTests {
    @GameTest(batch = "spouse_walks_from_saloon_to_moved_bed_and_wakes", templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=12000)
    public static void spouseWalksFromSaloonToMovedBedAndWakes(GameTestHelper h) {
        var level=h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var owner=MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"NightHost",ignored -> {});
        var registry=FarmInstanceRegistry.get(level.getServer());
        var farm=registry.createFarm(owner.getUUID(),"NightHost","Juniper",FarmType.STANDARD);
        var home=SpouseResidence.main(farm);
        var clock=StardewTimeManager.get();
        int year=clock.getCurrentYear(),season=clock.getCurrentSeason(),day=clock.getCurrentDay(),time=clock.getCurrentTime();
        String weather=WeatherManager.getCurrentWeather(level);
        var friends=NpcFriendshipDataManager.get(level);
        Runnable cleanup=() -> {
            friends.clearPlayer(owner.getUUID()); registry.deleteFarm(owner.getUUID());
            clock.setCurrentYear(year); clock.setCurrentSeason(season); clock.setCurrentDay(day); clock.setCurrentTime(time);
            WeatherManager.setWeather(level,weather);
        };
        var chunks=new HashSet<ChunkPos>();
        for(var center:new BlockPos[]{home.position(16,1,8),farm.getOrigin().offset(199,26,88)})
            ChunkPos.rangeClosed(new ChunkPos(center.offset(-35,0,-30)),new ChunkPos(center.offset(46,0,27))).forEach(chunks::add);
        h.startSequence().thenWaitUntil(()->FarmhouseExteriorGameTests.awaitChunkWork(h, FarmhouseRenovation.prepareSite(level,chunks),"Load farmhouse"))
                .thenExecute(()->{
            try {
                clock.setCurrentYear(2); clock.setCurrentSeason(1); clock.setCurrentDay(1);
                WeatherManager.setWeather(level,"Sun");
                h.assertTrue(StructureLoader.loadAndPlaceFarmSchematicWithResult(level,farm.getFarmLayout().schematic(),farm.getOrigin()),"Generate farm");
                farm.markInitialized();
                h.assertTrue(FarmhouseInterior.prepare(level,farm),"Starter house");
                PlayerStardewDataAPI.setMoney(owner,10000);
                for(int i=0;i<8;i++) owner.getInventory().setItem(i,new ItemStack(ModItems.WOOD_NORMAL.get(),64));
                h.assertTrue(FarmhouseUpgrades.get(level.getServer()).purchase(owner,FarmhouseUpgrades.Offer.KITCHEN)==FarmhouseUpgrades.PurchaseResult.ACCEPTED,"Order kitchen");
                clock.setCurrentDay(4); FarmhouseUpgrades.finishDueOrders(level);
                friends.getOrCreate(owner.getUUID(),"emily").addPoints(3500,3749);
                h.assertTrue(friends.engage(owner.getUUID(),"emily",clock.getAbsoluteDay(),farm.getInstanceId())
                        && friends.finishWedding(owner.getUUID(),clock.getAbsoluteDay()),"Marriage");
                h.assertTrue(FarmhouseInterior.prepare(level,farm),"Spouse residence");
                var stock=FarmhouseInterior.bedAt(level,home);
                h.assertTrue(stock!=null && level.destroyBlock(stock.block(),false),"Remove original bed");
                var bed=ModBlocks.BLUE_PINSTRIPE_DOUBLE_BED.get();
                var moved=home.position(24,1,4);
                var state=bed.defaultBlockState().setValue(BedDecorBlock.FACING,Direction.NORTH);
                level.setBlock(moved,state,2);
                h.assertTrue(bed.placeExtensions(level,moved,state),"Moved bed");
                var approach = BlockPos.containing(FarmhouseInterior.bedAt(level,home).approach());
                h.assertTrue(level.isEmptyBlock(approach), "Clear bedside before furnishing");
                level.setBlockAndUpdate(approach,Blocks.BARREL.defaultBlockState());
                var barrel = (BarrelBlockEntity)level.getBlockEntity(approach);
                barrel.setItem(0, new ItemStack(Items.APPLE, 3));
                clock.setCurrentDay(8); clock.setCurrentTime(1310);
                h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,"emily"),"Begin at 21:50 shift");
                var actor=NpcSpawnManager.getTrackedNpc(level,"emily");
                var schedule=NpcRuntimeDataManager.get(level).getOrCreate("emily");
                h.assertTrue("saloon".equals(schedule.locationName()),"21:50 work location "+schedule.locationName());
                StardewCraft.LOGGER.info("[SPOUSE-NIGHT] 21:50 saloon {}. Private gate {}, porch {}, bed {}",actor.position(),farm.getWestEntryPos(),home.porch(),moved);
                clock.setCurrentTime(1320);
                NpcSpawnManager.prepareCurrentScheduleTargets(level);
                watch(h,level,home,moved,approach,actor,cleanup);
            } catch(RuntimeException|Error failure){cleanup.run();throw failure;}
        });
    }

    private static void watch(GameTestHelper h,ServerLevel level,SpouseResidence home,BlockPos bed,BlockPos approach,StardewNpcEntity actor,Runnable cleanup) {
        long start=level.getGameTime();
        class Journey implements Runnable {
            int previousActorTick=actor.tickCount;
            boolean crossedFarmGate, reachedPorch, enteredHouse, waking;
            long sleepStarted=-1, enteredAt=-1;
            boolean clearedBedside;
            long clearedAt = -1;
            final java.util.List<BlockPos> shelves = new java.util.ArrayList<>();
            Vec3 morningTarget;

            @Override public void run() {
                try { observe(); }
                catch(RuntimeException|Error failure) { cleanup.run(); throw failure; }
            }

            private void observe() {
                if(level.players().isEmpty() && !Boolean.getBoolean("stardewcraft.npcHeadlessScheduleTest")) {
                    if(previousActorTick==actor.tickCount)level.tickNonPassenger(actor);
                    previousActorTick=actor.tickCount;
                    NpcCentralMovementService.tick(level);
                }
                long t=level.getGameTime()-start;
                var p=actor.position();
                var state=NpcRuntimeDataManager.get(level).getOrCreate("emily");
                var debug=NpcCentralMovementService.getDebugSnapshot("emily");
                if(t%400==0) StardewCraft.LOGGER.info("[SPOUSE-NIGHT] tick {} {} {} stage {}",t,p,state.namedPointId(),
                        debug==null?"":debug.stage+"/"+debug.pointId+"/"+debug.repathReason);
                if (!crossedFarmGate && p.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.farm().getWestEntryPos()))<16) {
                    crossedFarmGate=true; StardewCraft.LOGGER.info("[SPOUSE-NIGHT] {} ticks: private farm gate {}",t,p);
                }
                if(crossedFarmGate && !reachedPorch && p.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.porch()))<9) {
                    reachedPorch=true; StardewCraft.LOGGER.info("[SPOUSE-NIGHT] {} ticks: front porch {}",t,p);
                }
                if(reachedPorch && !enteredHouse && home.contains(actor.blockPosition())) {
                    enteredAt=t; enteredHouse=true; StardewCraft.LOGGER.info("[SPOUSE-NIGHT] {} ticks: entered farmhouse {}",t,p);
                }
                var event=actor.getScheduleActivityEvent();
                if (!clearedBedside) {
                    h.assertTrue(!"bed".equals(event.getString("support")), "Cannot sleep through the barrel");
                    h.assertTrue(!actor.getBoundingBox().deflate(.001).intersects(new net.minecraft.world.phys.AABB(approach)),
                            "Spouse must not enter bedside furniture at "+p);
                    if (enteredHouse && t-enteredAt>=650) {
                        h.assertTrue(level.getBlockEntity(approach) instanceof BarrelBlockEntity barrel
                                && barrel.getItem(0).is(Items.APPLE) && barrel.getItem(0).getCount()==3, "Barrel and contents survive bedtime");
                        StardewCraft.LOGGER.info("[SPOUSE-NIGHT] Bedside remained blocked for {} ticks after entry, actor {}, intact barrel at {}",t-enteredAt,p,approach);
                        var clock = StardewTimeManager.get();
                        clock.setCurrentTime(1340); // 22:20, still the same bedtime check as 22:00.
                        h.assertTrue(state.bedRouteDeferred(),"A blocked route must wait for the next half hour");
                        level.removeBlock(approach,false);
                        clearedAt=t;
                        clearedBedside=true;
                    }
                }
                if (clearedBedside && t-clearedAt<=100) {
                    h.assertTrue(!"bed".equals(event.getString("support")) && state.bedRouteDeferred(),
                            "Opening the path mid-period does not start a new bedtime route");
                    if (t-clearedAt==100) {
                        for (var side : Direction.Plane.HORIZONTAL) {
                            for (int height=0;height<2;height++) {
                                var cell = approach.relative(side).above(height);
                                if (level.isEmptyBlock(cell)) {
                                    level.setBlockAndUpdate(cell,Blocks.BOOKSHELF.defaultBlockState());
                                    shelves.add(cell);
                                }
                            }
                        }
                        h.assertTrue(!shelves.isEmpty() && level.isEmptyBlock(approach), "Open bedside beyond the shelves");
                        StardewTimeManager.get().setCurrentTime(1350);
                        StardewCraft.LOGGER.info("[SPOUSE-NIGHT] Cleared at 22:20, no early retry; advanced to 22:30 with actor at {}",p);
                    }
                }
                if (clearedBedside && t-clearedAt==190) {
                    h.assertTrue(state.bedRouteDeferred() && !"bed".equals(event.getString("support")),
                            "A clear bedside enclosed by shelves still has no reachable path at 22:30");
                    h.assertTrue(shelves.stream().allMatch(cell -> level.getBlockState(cell).is(Blocks.BOOKSHELF)),
                            "Walking does not destroy the blocking furniture");
                    shelves.forEach(cell -> level.removeBlock(cell,false));
                    StardewTimeManager.get().setCurrentTime(1380);
                    StardewCraft.LOGGER.info("[SPOUSE-NIGHT] 22:30 route blocked by surrounding shelves with the bedside clear; opened at 23:00");
                }
                if(morningTarget==null && "bed".equals(event.getString("support"))) {
                    h.assertTrue(enteredHouse && event.getLong("block")==bed.asLong(),"Reached moved bed through the farm and front door");
                    if(sleepStarted<0) {sleepStarted=t;StardewCraft.LOGGER.info("[SPOUSE-NIGHT] {} ticks: started sleep {}",t,p);}
                    if(t-sleepStarted>event.getInt("enterTicks")+30) {
                        var clock=StardewTimeManager.get();
                        int day=clock.getAbsoluteDay();
                        clock.advanceDayWithSleepTime(1320);
                        h.assertTrue(clock.getAbsoluteDay()==day+1 && clock.getCurrentTime()==360,"Overnight settlement advances to 06:00");
                        var target=NpcScheduleRuntimeService.resolveWorldTarget(level,state,null);
                        h.assertTrue(target!=null && !FarmhouseInterior.BED.equals(state.namedPointId()),"New morning schedule");
                        morningTarget=target.position();
                        h.assertTrue(actor.position().distanceToSqr(p)<.01,"Settlement leaves sleeping actor at bedside");
                        StardewCraft.LOGGER.info("[SPOUSE-NIGHT] {} ticks: 06:00 next stop {} {}",t,state.namedPointId(),morningTarget);
                    }
                } else if(morningTarget!=null) {
                    if(!waking && event.contains("exit")) {
                        waking=true;
                        StardewCraft.LOGGER.info("[SPOUSE-NIGHT] {} ticks: exit clip {} at {}",t,event.getString("exitClip"),p);
                    }
                    if(waking && event.isEmpty() && actor.blockPosition().equals(BlockPos.containing(morningTarget))
                            && NpcCentralMovementService.hasReachedScheduleTarget(level,actor,state)) {
                        StardewCraft.LOGGER.info("[SPOUSE-NIGHT] Passed: {} ticks, exit animation then arrived at morning stop {}",t,p);
                        cleanup.run();h.succeed();return;
                    }
                }
                h.assertTrue(t<11000,"Spouse route stalled "+p+" target "+state.namedPointId()+" stage "+(debug==null?"":debug.stage+"/"+debug.pointId));
            }
        }
        h.onEachTick(new Journey());
    }
}
