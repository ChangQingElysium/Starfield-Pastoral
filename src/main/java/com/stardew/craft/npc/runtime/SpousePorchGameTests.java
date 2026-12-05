package com.stardew.craft.npc.runtime;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.farm.FarmhouseExteriorGameTests;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.pet.PetBowlBlock;
import com.stardew.craft.pet.PetRecord;
import com.stardew.craft.pet.PetVariant;
import com.stardew.craft.pet.PetWorldData;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class SpousePorchGameTests {
    @GameTest(batch = "spouses_visit_their_cabin_porch", templateNamespace="stardewcraft_farmhouse_exterior", template="empty", timeoutTicks=1200)
    public static void spousesVisitTheirCabinPorch(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clock = StardewTimeManager.get();
        int year = clock.getCurrentYear(), season = clock.getCurrentSeason(), date = clock.getCurrentDay(), time = clock.getCurrentTime();
        var weather = WeatherManager.getCurrentWeather(level);
        var player = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "Gardener", ignored -> {});
        var farms = FarmInstanceRegistry.get(level.getServer());
        var farm = farms.createFarm(UUID.randomUUID(), "Host", "Orchard", FarmType.STANDARD);
        var other = farms.createFarm(UUID.randomUUID(), "Visitor", "Meadow", FarmType.STANDARD);
        var friends = NpcFriendshipDataManager.get(level);
        var pets = PetWorldData.get(level.getServer());
        Runnable cleanup = () -> {
            pets.removeFarm(farm.getInstanceId()); pets.removeFarm(other.getInstanceId());
            friends.clearPlayer(player.getUUID()); farms.deleteFarm(farm.getOwnerUUID()); farms.deleteFarm(other.getOwnerUUID());
            clock.setCurrentYear(year); clock.setCurrentSeason(season); clock.setCurrentDay(date); clock.setCurrentTime(time);
            WeatherManager.setWeather(level,weather);
        };
        try {
            FarmhouseExteriorGameTests.furnishedLegacyCabin(h, level, farm, player.getUUID());
            var house = SpouseResidence.ofResident(level, farm, player.getUUID());
            var porch = house.porchStandingSpot();
            // The fixture has a registered, protected exterior. Install its actual walkable porch floor.
            com.stardew.craft.building.runtime.BuildingProtection.internal(() -> {
                for (var p : BlockPos.betweenClosed(porch.offset(-2,-1,-2), porch.offset(2,-1,2)))
                    level.setBlockAndUpdate(p, Blocks.OAK_PLANKS.defaultBlockState());
                level.setBlockAndUpdate(porch, Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(porch.above(), Blocks.AIR.defaultBlockState());
            });
            h.assertTrue(level.getBlockState(porch.below()).is(Blocks.OAK_PLANKS), "Existing cabin has a porch floor");
            var bowl = porch.east(6);
            var second = porch.east(10);
            var foreign = other.getSpawnPoint();
            for (var pos : List.of(bowl, second, foreign)) {
                level.setBlockAndUpdate(pos.below(), Blocks.DIRT.defaultBlockState());
                level.setBlockAndUpdate(pos, ModBlocks.PET_BOWL_WOOD.get().defaultBlockState());
            }
            pets.bowl(new PetWorldData.Bowl(other.getInstanceId(), foreign, "wood", -1));
            var cat = new PetRecord(UUID.randomUUID(), farm.getInstanceId(), PetVariant.CAT0, "Miso", 1);
            cat.bowl = bowl;
            pets.put(cat);
            int n = 0;
            for (String npc : List.of("abigail","alex","elliott","emily","haley","harvey","leah","maru","penny","sam","sebastian","shane")) {
                clock.setCurrentYear(2 + n++); clock.setCurrentSeason(1); clock.setCurrentDay(1); clock.setCurrentTime(360);
                var id = player.getUUID();
                var state = friends.getOrCreate(id,npc);
                state.addPoints(3500,3749);
                h.assertTrue(friends.engage(id,npc,clock.getAbsoluteDay()) && friends.finishWedding(id,clock.getAbsoluteDay()), "Spouse "+npc);
                WeatherManager.setWeather(level,"Rain");
                NpcSpawnManager.prepareCurrentScheduleTargets(level);
                var runtime = NpcRuntimeDataManager.get(level).getOrCreate(npc);
                h.assertFalse(FarmhouseCommute.PORCH.equals(runtime.namedPointId()), npc+" stays off porch during rain");
                WeatherManager.setWeather(level,"Sun");
                boolean found = false;
                for (int i=1; i<=56 && !found; i++) {
                    clock.setCurrentSeason(1+i/28); clock.setCurrentDay(1+i%28);
                    int day = clock.getAbsoluteDay();
                    pets.bowl(new PetWorldData.Bowl(farm.getInstanceId(),bowl,"wood",day-1));
                    pets.bowl(new PetWorldData.Bowl(farm.getInstanceId(),second,"wood",-1));
                    cat.settledDay = day-1;
                    int before = cat.friendship;
                    NpcSpawnManager.prepareCurrentScheduleTargets(level);
                    found = FarmhouseCommute.PORCH.equals(runtime.namedPointId());
                    if (!found) continue;
                    h.assertTrue(cat.friendship == before+6 && cat.settledDay == day,"Yesterday's care is credited before filling bowls");
                    for (var pos : List.of(bowl,second))
                        h.assertTrue(pets.bowl(pos).wateredDay()==day && level.getBlockState(pos).getValue(PetBowlBlock.FULL),"Own bowls filled "+pos);
                    h.assertTrue(pets.bowl(foreign).wateredDay()==-1 && !level.getBlockState(foreign).getValue(PetBowlBlock.FULL),"Other farm isolated");
                    h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,npc),"Spawn from morning schedule");
                    var actor = NpcSpawnManager.getTrackedNpc(level,npc);
                    h.assertTrue(actor.blockPosition().equals(porch),"Uses the resident's porch "+npc);
                    player.setPos(porch.south().getBottomCenter());
                    var dialogue = NpcDataRegistry.dialogues().get(npc);
                    var line = MarriedHomeDialogue.next(player,actor,npc,state,dialogue);
                    h.assertTrue(line != null && line.startsWith("stardewcraft.married."+npc+".outdoor_"),"06:00 outdoor line "+npc+" "+line);
                    var saved = friends.save(new net.minecraft.nbt.CompoundTag(),level.registryAccess());
                    var reloaded = NpcFriendshipDataManager.load(saved,level.registryAccess()).get(id,npc);
                    h.assertTrue(reloaded.porchDecisionDay==day && reloaded.porchLine==state.porchLine,"Morning survives reload");
                    var third = porch.east(14);
                    level.setBlockAndUpdate(third.below(), Blocks.DIRT.defaultBlockState());
                    level.setBlockAndUpdate(third,ModBlocks.PET_BOWL_WOOD.get().defaultBlockState());
                    pets.bowl(new PetWorldData.Bowl(farm.getInstanceId(),third,"wood",-1));
                    com.stardew.craft.pet.PetService.fillSpouseBowls(level,farm.getInstanceId(),day);
                    h.assertTrue(pets.bowl(third).wateredDay() == -1 && cat.friendship == before+6,
                            "A second household cannot repeat the chore that day");
                    pets.removeBowl(third);
                    clock.setCurrentTime(660);
                    line = MarriedHomeDialogue.next(player,actor,npc,state,dialogue);
                    h.assertTrue(line != null && line.startsWith("stardewcraft.married."+npc+".outdoor_"),"11:00 outdoor line "+npc+" "+line);
                    clock.setCurrentTime(780);
                    NpcSpawnManager.prepareCurrentScheduleTargets(level);
                    var route=NpcRoutePlanner.resolveRoute(level,npc,runtime,porch);
                    h.assertTrue(route.ready() && route.destinationSteps.stream().anyMatch(s -> FarmhouseCommute.ENTER.equals(s.pointId)),
                            "13:00 route enters this cabin "+npc);
                    StardewCraft.LOGGER.info("[SPOUSE-PORCH] {} 06:00 porch {}, 11:00 {}, 13:00 home, two bowls, yesterday's +6, other farm dry",npc,porch,line);
                }
                h.assertTrue(found,"No ordinary porch morning for "+npc+" home="+runtime.activeScheduleKey()+"/"+runtime.namedPointId()
                        +" decision="+state.porchDecisionDay+"/"+state.porchLine+" bed="+state.sleptInBed()+" spot="+porch
                        +" loaded="+level.hasChunkAt(porch)+" below="+level.getBlockState(porch.below())+" blocked="+FamilyMorning.kitchenBlocked(level,porch)
                        +" weather="+WeatherManager.getCurrentWeather(level));
                if (npc.equals("shane")) {
                    var actor = NpcSpawnManager.getTrackedNpc(level,npc);
                    var kitchen = com.stardew.craft.farm.FarmhouseInterior.targetAt(level,house,com.stardew.craft.farm.FarmhouseInterior.KITCHEN);
                    long start = level.getGameTime();
                    int[] lastTick = {actor.tickCount};
                    h.onEachTick(() -> {
                        try {
                            if (level.players().isEmpty()) {
                                if (lastTick[0] == actor.tickCount) level.tickNonPassenger(actor);
                                lastTick[0] = actor.tickCount;
                                NpcCentralMovementService.tick(level);
                            }
                            if (actor.position().distanceToSqr(kitchen)<.5) {
                                StardewCraft.LOGGER.info("[SPOUSE-PORCH] Shane walked from porch through his own cabin door to his kitchen in {} server ticks", level.getGameTime()-start);
                                cleanup.run();
                                StardewCraft.LOGGER.info("[SPOUSE-PORCH] Twelve spouses passed");
                                h.succeed();
                            } else {
                                h.assertTrue(level.getGameTime()-start<1050,"Walk back to kitchen stalled at "+actor.position());
                            }
                        } catch (RuntimeException | Error failure) { cleanup.run(); throw failure; }
                    });
                    return;
                }
                friends.clearPlayer(id);
            }
        } catch (RuntimeException | Error failure) {
            cleanup.run();
            throw failure;
        }
    }
}
