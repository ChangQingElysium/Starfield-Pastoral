package com.stardew.craft.npc.runtime;

import com.stardew.craft.farm.FarmhouseExteriorGameTests;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.farm.FarmhouseInterior;
import com.stardew.craft.farm.FarmhouseRenovation;
import com.stardew.craft.farm.FarmhouseUpgrades;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.festival.desert.DesertFestivalVendorService;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.mining.StructureLoader;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class SpouseArrivalsGameTests {
    private record Appointment(String npc, String point, int due) {}
    private static final List<Appointment> VISITS = List.of(
            new Appointment("emily","emily_sandy_birthday_greeting",720),
            new Appointment("emily","emily_sandy_birthday_farewell",1410),
            new Appointment("penny","desert_festival_visit_penny",600),
            new Appointment("maru","desert_festival_visit_maru",600));

    @GameTest(batch = "spouses_reach_desert_appointments", templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=24000)
    public static void spousesReachDesertAppointments(GameTestHelper h) {
        var level=h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clock=StardewTimeManager.get();
        int date=clock.getAbsoluteDay(), time=clock.getCurrentTime();
        var owner=MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Traveler",ignored -> {});
        var registry=FarmInstanceRegistry.get(level.getServer());
        var farm=registry.createFarm(owner.getUUID(),"Traveler","Desert journey",FarmType.STANDARD);
        var home=SpouseResidence.main(farm);
        var friends=NpcFriendshipDataManager.get(level);
        var chunks=new HashSet<ChunkPos>();
        for (var center : new BlockPos[]{home.position(16,1,8),farm.getOrigin().offset(199,26,88)})
            ChunkPos.rangeClosed(new ChunkPos(center.offset(-35,0,-30)),new ChunkPos(center.offset(46,0,27))).forEach(chunks::add);
        Runnable restore=() -> {
            PlayerDataManager.getPlayerData(owner).removeMailFlag("ccVault");
            friends.clearPlayer(owner.getUUID()); registry.deleteFarm(owner.getUUID());
            FamilySettlementGameTest.date(date); clock.setCurrentTime(time); NpcScheduleRuntimeService.invalidateCache();
        };

        class Journey implements Runnable {
            int index, departure, lastActorTick;
            long start, gate, requested;
            boolean waiting;
            StardewNpcEntity actor;
            NpcRuntimeState state;

            void depart() {
                var visit=VISITS.get(index);
                String npc=visit.npc();
                if (!npc.equals(friends.committedPartner(owner.getUUID()))) {
                    friends.clearPlayer(owner.getUUID());
                    friends.getOrCreate(owner.getUUID(),npc).addPoints(3500,3749);
                    h.assertTrue(friends.engage(owner.getUUID(),npc,1,farm.getInstanceId()) && friends.finishWedding(owner.getUUID(),1),"Create household");
                    h.assertTrue(FarmhouseInterior.prepare(level,farm),"Spouse room ready");
                }
                boolean festival=visit.due()==600;
                clock.setCurrentSeason(festival?0:2); clock.setCurrentDay(festival?16:15);
                if (festival) {
                    for (int year=2;year<50 && DesertFestivalVendorService.isSelectedVendor(npc);year++) clock.setCurrentYear(year+1);
                    h.assertTrue(!DesertFestivalVendorService.isSelectedVendor(npc),"Regular festival visitor");
                }
                var plan=NpcScheduleRuntimeService.marriedDay(level,npc,NpcDataRegistry.schedules().get(npc),clock,"Sun",festival);
                int checkpoint=610;
                for (var node : plan.nodes()) {
                    checkpoint=plan.departure(node,home,checkpoint);
                    if (visit.point().equals(node.point())) break;
                }
                departure=checkpoint/100*60+checkpoint%100;
                h.assertTrue(departure<visit.due(),"Starts walking before the appointment");
                clock.setCurrentTime(departure-1);
                level.getChunkAt(home.position(4,1,3));
                requested=level.getGameTime(); waiting=true;
            }

            boolean begin(Appointment visit) {
                String npc=visit.npc();
                state=NpcRuntimeDataManager.get(level).getOrCreate(npc);
                if (!NpcSpawnManager.forceNpcToCurrentSchedule(level,npc)) {
                    h.assertTrue(level.getGameTime()-requested<120,"Could not load "+npc+" at "+state.namedPointId()+" in "+state.activeScheduleKey());
                    return false;
                }
                actor=NpcSpawnManager.getTrackedNpc(level,npc);
                h.assertTrue((visit.due()==1410?"emily_sandy_birthday_evening":FarmhouseInterior.KITCHEN).equals(state.namedPointId()),"Origin: "+state.namedPointId());
                clock.setCurrentTime(departure); NpcSpawnManager.prepareCurrentScheduleTargets(level);
                h.assertTrue(visit.point().equals(state.namedPointId()),"Start "+visit.point()+" got "+state.namedPointId());
                start=level.getGameTime(); gate=-1; lastActorTick=actor.tickCount; waiting=false;
                return true;
            }

            @Override public void run() {
                try {
                    var visit=VISITS.get(index);
                    if (waiting && !begin(visit)) return;
                    long ticks=level.getGameTime()-start;
                    // No connected client advances the valley clock in a dedicated GameTest.
                    int now=departure+(int)(ticks*60/1000);
                    if (clock.getCurrentTime()!=now) {
                        clock.setCurrentTimeFromMC(now);
                        NpcScheduleRuntimeService.tick(level);
                    }
                    if (lastActorTick==actor.tickCount) level.tickNonPassenger(actor);
                    lastActorTick=actor.tickCount;
                    if (level.players().isEmpty() && !Boolean.getBoolean("stardewcraft.npcHeadlessScheduleTest")) NpcCentralMovementService.tick(level);
                    if (gate<0 && actor.position().distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(farm.getWestEntryPos()))<6) gate=ticks;
                    h.assertTrue(visit.point().equals(state.namedPointId()),"Route superseded before arrival: "+state.namedPointId());
                    if (NpcCentralMovementService.hasReachedScheduleTarget(level,actor,state)) {
                        h.assertTrue(visit.due()==1410 || gate>=0,"Walked through own farm gate");
                        StardewCraft.LOGGER.info("[SPOUSE-ARRIVAL] {} walked from {} to {} for {} at {}; ticks={} gateTicks={}",
                                visit.npc(),departure,now,visit.due(),actor.blockPosition(),ticks,gate);
                        h.assertTrue(Math.abs(now-visit.due())<10,"Missed the scheduled ten-minute window: "+visit+" arrived "+now);
                        if (++index==VISITS.size()) {
                            StardewCraft.LOGGER.info("[SPOUSE-ARRIVAL] Passed four walks on the generated farm and desert map");
                            restore.run();h.succeed();
                        } else depart();
                    } else h.assertTrue(ticks<4100,"Route stopped at "+actor.blockPosition()+" for "+visit.point());
                } catch (RuntimeException|Error ex) {restore.run();throw ex;}
            }
        }

        h.startSequence().thenWaitUntil(()->FarmhouseExteriorGameTests.awaitChunkWork(h, FarmhouseRenovation.prepareSite(level,chunks),"Load farm site"))
                .thenExecute(()->{
            try {
                clock.setCurrentSeason(0); clock.setCurrentYear(2); clock.setCurrentDay(1);
                h.assertTrue(StructureLoader.loadAndPlaceFarmSchematicWithResult(level,farm.getFarmLayout().schematic(),farm.getOrigin()),"Generate farm");
                farm.markInitialized();
                h.assertTrue(FarmhouseInterior.prepare(level,farm),"Starter house");
                PlayerStardewDataAPI.setMoney(owner,10000);
                for (int i=0;i<8;i++) owner.getInventory().setItem(i,new ItemStack(ModItems.WOOD_NORMAL.get(),64));
                h.assertTrue(FarmhouseUpgrades.get(level.getServer()).purchase(owner,FarmhouseUpgrades.Offer.KITCHEN)==FarmhouseUpgrades.PurchaseResult.ACCEPTED,"Buy kitchen");
                clock.setCurrentDay(4); FarmhouseUpgrades.finishDueOrders(level);
                PlayerDataManager.getPlayerData(owner).addMailFlag("ccVault");
                var journey=new Journey();
                journey.depart();
                h.onEachTick(journey);
            } catch (RuntimeException|Error ex) {restore.run();throw ex;}
        });
    }
}
