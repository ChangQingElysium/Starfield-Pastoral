package com.stardew.craft.npc.runtime;

import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.event.DimensionEventHandler;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.festival.*;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.network.payload.OpenFestivalConfirmPayload;
import com.stardew.craft.time.StardewTimeManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.AABB;

public final class FestivalHouseholdGameTests {
    private FestivalHouseholdGameTests() {}

    private record Scenario(String id, String firstSpouse, String secondSpouse, ActiveFestivalConfirmState.ReplyHandler enter) {}

    @SuppressWarnings("unchecked")
    public static void seasonalVisits(GameTestHelper h) {
        var level=h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        h.assertTrue(level!=null,"Run in an isolated dedicated server with the real festival maps");
        var server=level.getServer();
        // The valley clock and venue simulation pause when no farmer is connected.
        List<ServerPlayer> online;
        java.util.Map<UUID,ServerPlayer> byId;
        try {
            var players = PlayerList.class.getDeclaredField("players");
            var index = PlayerList.class.getDeclaredField("playersByUUID");
            players.setAccessible(true);
            index.setAccessible(true);
            online = (List<ServerPlayer>) players.get(server.getPlayerList());
            byId = (java.util.Map<UUID,ServerPlayer>) index.get(server.getPlayerList());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Could not prepare the festival player list", e);
        }
        var clock=StardewTimeManager.get();
        int year=clock.getCurrentYear(), season=clock.getCurrentSeason(), date=clock.getCurrentDay(), time=clock.getCurrentTime();
        var registry=FarmInstanceRegistry.get(server);
        var family=HouseholdChildren.get(server);
        var friends=NpcFriendshipDataManager.get(level);
        Runnable restoreClock = () -> {
            clock.setCurrentYear(year); clock.setCurrentSeason(season); clock.setCurrentDay(date); clock.setCurrentTime(time);
            DimensionEventHandler.updateMCTime(clock);
        };
        var pending = new java.util.ArrayList<Runnable>();
        var currentVisit = new java.util.concurrent.atomic.AtomicReference<String>();
        MarriageHouseholdGameTests.restoreAfterFailure(h, () -> {
            String festival = currentVisit.get();
            if (festival != null) FestivalService.endFestival(level, festival);
            restoreClock.run();
            pending.forEach(Runnable::run);
            if (festival != null) {
                // The empty GameTest server will pause after its last mock visitor disconnects.
                var definition = FestivalRegistry.get(festival).orElseThrow();
                var overlay = FestivalWorldData.get(level).getOverlayState(definition.mapOverlayId()).orElse(null);
                if (overlay != null) {
                    int previousCursor;
                    do {
                        previousCursor = overlay.cursor();
                        if (overlay.phase() != FestivalMapOverlayPhase.RESTORING) break;
                        FestivalMapOverlayManager.tick(level);
                    } while (overlay.cursor() != previousCursor);
                }
                FestivalService.advancePreparingSessions(level);
                var handler = ActiveFestivalHandlers.get(festival).orElseThrow();
                handler.tick(level);
                handler.tickNpcActors(level);
            }
        });
        var sequence=h.startSequence();
        var scenarios=List.of(new Scenario("spring13","maru","alex",EggFestivalService::onPlayerConfirmed),
                new Scenario("spring24","harvey","haley",FlowerDanceService::onPlayerConfirmed),
                new Scenario("summer11","emily","penny",LuauFestivalService::onPlayerConfirmed),
                new Scenario("summer28","shane","elliott",MoonlightJelliesFestivalService::onPlayerConfirmed),
                new Scenario("fall16","sam","elliott",FairFestivalService::onPlayerConfirmed),
                new Scenario("fall27","abigail","maru",SpiritEveFestivalService::onPlayerConfirmed),
                new Scenario("winter8","leah","abigail",FestivalOfIceService::onPlayerConfirmed),
                new Scenario("winter25","sebastian","harvey",WinterStarFestivalService::onPlayerConfirmed));
        var venue=new AABB(-330,35,-135,160,110,210);
        for (int festivalYear : List.of(1,2)) for (var visit : scenarios) {
            var spouseId = festivalYear==1 ? visit.firstSpouse : visit.secondSpouse;
            var definition=FestivalRegistry.get(visit.id).orElseThrow();
            var farmer=MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"FestivalParent",packet -> {});
            var farm=registry.createFarm(UUID.randomUUID(),"Host","Festival family",FarmType.STANDARD);
            var cabin=MarriageHouseholdGameTests.deliveryCabin(h,level,farm,farmer.getUUID(),farm.getOrigin().above(64),0);
            boolean crowdedTable = festivalYear==1 && "fall16".equals(visit.id);
            var tableFarmer = UUID.randomUUID();
            var tableFarm = crowdedTable ? registry.createFarm(UUID.randomUUID(),"Host","Dining family",FarmType.STANDARD) : null;
            var tableCabin = crowdedTable ? MarriageHouseholdGameTests.deliveryCabin(h,level,tableFarm,tableFarmer,
                    tableFarm.getOrigin().above(64),0) : null;
            Runnable leaveHome = () -> {
                if (online.remove(farmer)) {
                    byId.remove(farmer.getUUID());
                    level.removePlayerImmediately(farmer, net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
                }
                family.removeChildren(family.children(cabin));
                friends.clearPlayer(farmer.getUUID());
                BuildingWorldData.get(server).demolish(cabin);
                registry.deleteFarm(farm.getOwnerUUID());
            };
            pending.add(leaveHome);
            Runnable leaveTable = () -> {
                family.removeChildren(family.children(tableCabin));
                friends.clearPlayer(tableFarmer);
                BuildingWorldData.get(server).demolish(tableCabin);
                registry.deleteFarm(tableFarm.getOwnerUUID());
            };
            if (crowdedTable) pending.add(leaveTable);
            java.util.function.Supplier<List<CribInfant>> children=()->level.getEntitiesOfClass(CribInfant.class,venue,
                    actor->actor.festivalVisit!=null && family.children(cabin).stream().anyMatch(c->actor.festivalVisit.child.equals(c.id())));
            sequence.thenExecute(()->{
                currentVisit.set(visit.id);
                farmer.setPos(0.5, 68, 0.5);
                online.add(farmer);
                byId.put(farmer.getUUID(),farmer);
                level.addNewPlayer(farmer);
                clock.setCurrentYear(festivalYear); clock.setCurrentSeason(definition.season()); clock.setCurrentDay(definition.startDay());
                clock.setCurrentTime(definition.startTime()/100*60+definition.startTime()%100+10);
                DimensionEventHandler.updateMCTime(clock);
                var state=friends.getOrCreate(farmer.getUUID(),spouseId);
                state.addPoints(3500,3500);
                h.assertTrue(friends.engage(farmer.getUUID(),spouseId,1,farm.getInstanceId()) && friends.finishWedding(farmer.getUUID(),1),
                        "Married cabin resident for "+spouseId);
                var id=UUID.randomUUID();
                family.put(new HouseholdChildren.Birth(id,farmer.getUUID(),null,spouseId,cabin,farmer.getUUID(),
                        clock.getAbsoluteDay()-55,HouseholdChildren.Stage.NAMING,false,true));
                family.name(id,farmer.getUUID(),"Pip");
                family.setHat(id,ModItems.STRAW_HAT.get().getDefaultInstance());
                if (crowdedTable) {
                    var tableMarriage = friends.getOrCreate(tableFarmer,"elliott");
                    tableMarriage.addPoints(3500,3500);
                    h.assertTrue(friends.engage(tableFarmer,"elliott",1,tableFarm.getInstanceId()) && friends.finishWedding(tableFarmer,1),
                            "A second family attends the same fair");
                    MarriageHouseholdGameTests.socialChild(family,tableFarmer,null,tableCabin,clock.getAbsoluteDay()-60,"Robin");
                }
            }).thenWaitUntil(()-> h.assertTrue(FestivalService.isActiveFestivalEntryOpen(level,visit.id),"Waiting for the "+visit.id+" overlay"))
              .thenExecute(()->{
                  visit.enter.accept(farmer,OpenFestivalConfirmPayload.Action.ENTER,true);
                  h.assertTrue(ActiveFestivalHandlers.get(visit.id).orElseThrow().isParticipant(farmer),"Enter "+visit.id+" through its confirmation");
              }).thenWaitUntil(()->h.assertTrue(children.get().size()==1,"Waiting for "+spouseId+" and child at "+visit.id))
              .thenExecute(()->{
                  var copy=com.stardew.craft.port.PortJava.getFirst(children.get());
                  var spouse=NpcSpawnManager.getTrackedNpc(level,spouseId);
                  h.assertTrue(spouse!=null && copy.position().distanceToSqr(spouse.position())<64 && copy.hat().is(ModItems.STRAW_HAT.get())
                          && copy.dark()==family.child(copy.festivalVisit.child).dark()
                          && copy.girl()!=family.child(copy.festivalVisit.child).boy(),
                          "Find the dressed child near "+spouseId);
                  farmer.setPos(copy.position().add(1,0,0));
                  var hand=InteractionHand.MAIN_HAND;
                  var specific=net.minecraftforge.common.ForgeHooks.onInteractEntityAt(farmer,copy,new net.minecraft.world.phys.Vec3(0,.6,0),hand);
                  h.assertTrue(specific==null || specific==net.minecraft.world.InteractionResult.PASS,"The festival allows pointing at its child");
                  farmer.interactOn(copy,hand);
                  var bond=family.childFriendship(copy.festivalVisit.child,farmer.getUUID());
                  h.assertTrue(bond!=null && bond.points()==270,"Normal player interaction reaches the child after all festival hooks");
                  com.stardew.craft.StardewCraft.LOGGER.info("[FAMILY-FESTIVAL] Year {} {} admission and greeting; {} at {}, child at {}",festivalYear,visit.id,spouseId,spouse.blockPosition(),copy.blockPosition());
              });
            if (crowdedTable) sequence.thenWaitUntil(()->h.assertTrue(NpcSpawnManager.getTrackedNpc(level,"elliott")!=null,"Elliott arrives"))
                    .thenIdle(42).thenExecute(()->{
                        var elder=com.stardew.craft.port.PortJava.getFirst(family.children(tableCabin));
                        var seated=NpcSpawnManager.getTrackedNpc(level,"elliott");
                        h.assertTrue(seated!=null && seated.getTags().contains("stardewcraft_fair_actor")
                                && level.getEntitiesOfClass(CribInfant.class,venue,
                                    c->c.festivalVisit!=null && elder.id().equals(c.festivalVisit.child)).isEmpty(),
                                "The first-year fair's dining area has no clear spawn within five tiles of Elliott");
                        leaveTable.run();
                        pending.remove(leaveTable);
                    });
            if ("spring13".equals(visit.id)) sequence.thenExecute(()->EggFestivalNpcService.startMainEventStage(level))
                    .thenWaitUntil(()->h.assertTrue(children.get().isEmpty(),"The hunt replaces the setup actors"));
            sequence.thenExecute(()->FestivalService.endFestival(level,visit.id))
                    .thenWaitUntil(()->h.assertTrue(FestivalMapOverlayManager.isRestored(level,definition.mapOverlayId()),"Restore "+visit.id))
                    .thenExecute(()->{
                        var kids=family.children(cabin);
                        h.assertTrue(children.get().isEmpty() && kids.size()==1 && family.hat(com.stardew.craft.port.PortJava.getFirst(kids).id()).is(ModItems.STRAW_HAT.get()),
                                "Only the festival copy leaves");
                        leaveHome.run();
                        pending.remove(leaveHome);
                        currentVisit.set(null);
                    });
        }
        sequence.thenExecute(()->{
            restoreClock.run();
            com.stardew.craft.StardewCraft.LOGGER.info("[FAMILY-FESTIVAL] Both years and all eight maps restored; households retained their children");
        }).thenSucceed();
    }
}
