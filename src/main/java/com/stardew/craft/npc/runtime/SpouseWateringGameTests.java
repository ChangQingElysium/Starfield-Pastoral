package com.stardew.craft.npc.runtime;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.agriculture.StardewCropRuntime;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.crop.StardewCropBlock;
import com.stardew.craft.manager.CropGrowthManager;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.farm.FarmhouseExteriorGameTests;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.pet.PetRecord;
import com.stardew.craft.pet.PetVariant;
import com.stardew.craft.pet.PetWorldData;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class SpouseWateringGameTests {
    private static void plant(ServerLevel level, BlockPos soil, Block crop) {
        level.setBlockAndUpdate(soil, ModBlocks.FARMLAND.get().defaultBlockState());
        level.setBlockAndUpdate(soil.above(), crop.defaultBlockState());
    }

    private static int moisture(ServerLevel level, BlockPos soil) {
        return level.getBlockState(soil).getValue(FarmBlock.MOISTURE);
    }

    static void preparePreviousEvening(GameTestHelper h, ServerLevel level, FarmInstance farm,
                                               int firstYear, SpouseChores.Result wanted, NpcFriendshipDataManager.FriendshipState... spouses) {
        var clock = StardewTimeManager.get();
        for (int offset = 0; offset < (spouses.length > 1 ? 48 : 8); offset++) {
            clock.setCurrentYear(firstYear + offset);
            for (int day = 2; day <= 28; day++) {
                if (day == 13 || day == 24) continue;
                clock.setCurrentDay(day);
                NpcSpawnManager.prepareCurrentScheduleTargets(level);
                if (java.util.Arrays.stream(spouses).anyMatch(s -> s.porchDecisionDay != clock.getAbsoluteDay() || s.chore != wanted)) continue;
                clock.setCurrentDay(day - 1);
                for (var state : spouses) {
                    state.porchDecisionDay = -1;
                    state.chore = SpouseChores.Result.NONE;
                }
                farm.markActiveOnDay(clock.getAbsoluteDay());
                WeatherManager.setTomorrowWeather(level, "Sun");
                return;
            }
        }
        h.fail("Schedule never chose the requested chore: "+wanted);
    }

    @GameTest(batch = "married_farmhand_waters_at_dawn", templateNamespace="stardewcraft_farmhouse_exterior", template="empty", timeoutTicks=1600)
    public static void marriedFarmhandWatersAtDawn(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clock = StardewTimeManager.get();
        int year = clock.getCurrentYear(), season = clock.getCurrentSeason(), date = clock.getCurrentDay(), time = clock.getCurrentTime();
        String weather = WeatherManager.getCurrentWeather(level), tomorrow = WeatherManager.getTomorrowWeather(level);
        var player = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "Gardener", ignored -> {});
        var farms = FarmInstanceRegistry.get(level.getServer());
        var farm = farms.createFarm(UUID.randomUUID(), "Host", "Orchard", FarmType.STANDARD);
        var other = farms.createFarm(UUID.randomUUID(), "Visitor", "Meadow", FarmType.STANDARD);
        var friends = NpcFriendshipDataManager.get(level);
        var pets = PetWorldData.get(level.getServer());
        var soils = new ArrayList<BlockPos>();
        var anchor = farm.getSpawnPoint().south(8);
        BlockPos fiber = anchor.west(), foreign = other.getSpawnPoint().south(8);
        try {
            FarmhouseExteriorGameTests.furnishedLegacyCabin(h, level, farm, player.getUUID());
            var house = SpouseResidence.ofResident(level, farm, player.getUUID());
            var porch = house.porchStandingSpot();
            com.stardew.craft.building.runtime.BuildingProtection.internal(() -> {
                level.setBlockAndUpdate(porch.below(), Blocks.OAK_PLANKS.defaultBlockState());
                level.setBlockAndUpdate(porch, Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(porch.above(), Blocks.AIR.defaultBlockState());
            });
            var id = player.getUUID();
            String npc = "leah";
            clock.setCurrentYear(3); clock.setCurrentSeason(0); clock.setCurrentDay(1); clock.setCurrentTime(360);
            WeatherManager.setWeather(level,"Sun");
            var state = friends.getOrCreate(id,npc);
            state.addPoints(3500,3749);
            h.assertTrue(friends.engage(id,npc,clock.getAbsoluteDay()) && friends.finishWedding(id,clock.getAbsoluteDay()), "Marriage setup");
            preparePreviousEvening(h,level,farm,3,SpouseChores.Result.PENDING,state);
            for (int x=0; x<8; x++) for (int z=0; z<8; z++) {
                var p = anchor.offset(x,0,z);
                soils.add(p);
                plant(level,p,ModBlocks.PARSNIP_CROP.get());
            }
            plant(level,fiber,ModBlocks.FIBER_CROP.get());
            plant(level,foreign,ModBlocks.PARSNIP_CROP.get());
            var bowl = porch.east(7);
            level.setBlockAndUpdate(bowl.below(),Blocks.DIRT.defaultBlockState());
            level.setBlockAndUpdate(bowl,ModBlocks.PET_BOWL_WOOD.get().defaultBlockState());
            pets.bowl(new PetWorldData.Bowl(farm.getInstanceId(),bowl,"wood",-1));
            pets.put(new PetRecord(UUID.randomUUID(), farm.getInstanceId(), PetVariant.CAT0, "Miso", 1));
            h.assertTrue(farm.contains(anchor) && farm.contains(anchor.above()),"Field bounds "+anchor+" "+farm.getFarmBoundsMin()+" "+farm.getFarmBoundsMax());
            h.assertTrue(StardewCropRuntime.inspect(level,anchor.above())!=null && moisture(level,anchor)==0,"Registered dry crop "+level.getBlockState(anchor.above()));
            clock.advanceDay();
            int today = clock.getAbsoluteDay();
            h.assertTrue(state.chore==SpouseChores.Result.WATERED, "Dawn watering after sprinkler step: "+state.chore+", weather="+WeatherManager.getCurrentWeather(level)+", porch="+state.porchLine+", dry="+level.getBlockState(anchor)+", root="+level.getBlockState(anchor.above()));
            h.assertTrue(soils.stream().allMatch(p -> moisture(level,p)==7) && moisture(level,fiber)==0 && moisture(level,foreign)==0,
                    "64 outdoor roots watered, fiber and other farm dry");
            var cropDay = CropGrowthManager.get(level).getState(level,anchor.above());
            h.assertTrue(cropDay.lastDailyDay==today && !cropDay.lastDailyWatered, "Morning water did not count as yesterday's growth");
            h.assertTrue(FarmInstance.load(farm.save()).spouseWateredCrops(today) && !other.spouseWateredCrops(today),"Farm-specific durable receipt");
            h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,npc),"Spawn Leah from schedule");
            var actor = NpcSpawnManager.getTrackedNpc(level,npc);
            player.setPos(porch.south().getBottomCenter());
            var dialogue = NpcDataRegistry.dialogues().get(npc);
            String first = MarriedHomeDialogue.next(player,actor,npc,state,dialogue);
            String second = MarriedHomeDialogue.next(player,actor,npc,state,dialogue);
            String third = MarriedHomeDialogue.next(player,actor,npc,state,dialogue);
            h.assertTrue(first!=null && first.contains(".chore.watered") && second!=null && second.contains(".chore.pet:") && second.contains("Miso")
                    && third!=null && third.startsWith("stardewcraft.married.leah.outdoor_"), "Water, named bowl, outdoor line: "+List.of(""+first,""+second,""+third));
            var copy = NpcFriendshipDataManager.load(friends.save(new CompoundTag(),level.registryAccess()),level.registryAccess()).get(id,npc);
            h.assertTrue(copy.chore==state.chore && copy.filledPetBowls,"Spouse outcome survives load");
            h.assertTrue(SpouseWatering.water(level,farm)==SpouseChores.Result.ALREADY_WET,"Already watered branch");
            for (var p : List.of(anchor.west(30),anchor.east(29),anchor.east(30),anchor.north(30),anchor.south(29),anchor.south(30)))
                level.setBlockAndUpdate(p,ModBlocks.FARMLAND.get().defaultBlockState());
            var edges = List.of(anchor.west(30),anchor.east(29),anchor.east(30),anchor.north(30),anchor.south(29),anchor.south(30));
            SpouseWatering.waterAround(level,edges,anchor);
            h.assertTrue(edges.stream().map(p->moisture(level,p)).toList().equals(List.of(7,7,0,7,7,0)),"60 by 60 asymmetric inclusive edges");
            // Mature single-harvest crops stay dry. A harvestable regrowing crop still needs water.
            var mature = anchor.west(3);
            var regrowing = anchor.west(4);
            for (var pos : List.of(mature,regrowing)) {
                var type = pos.equals(mature) ? ModBlocks.PARSNIP_CROP.get() : ModBlocks.STRAWBERRY_CROP.get();
                plant(level,pos,type);
                level.setBlockAndUpdate(pos.above(),level.getBlockState(pos.above()).setValue(StardewCropBlock.AGE,3));
                soils.add(pos);
            }
            // Leave multiple dry roots to make the random origin independent of the mature crop.
            for (var p : soils) level.setBlockAndUpdate(p,level.getBlockState(p).setValue(FarmBlock.MOISTURE,0));
            h.assertTrue(SpouseWatering.water(level,farm)==SpouseChores.Result.WATERED
                    && moisture(level,mature)==0 && moisture(level,regrowing)==7, "Harvestable parsnip and strawberry");
            level.removeBlock(mature.above(), false);
            level.removeBlock(regrowing.above(), false);
            for (int x : List.of(2,6)) for (int z : List.of(2,6)) {
                var head = anchor.offset(x,1,z);
                level.setBlockAndUpdate(head,ModBlocks.IRIDIUM_SPRINKLER.get().defaultBlockState());
            }
            preparePreviousEvening(h,level,farm,clock.getCurrentYear()+1,SpouseChores.Result.PENDING,state);
            clock.advanceDay();
            h.assertTrue(state.chore==SpouseChores.Result.ALREADY_WET && !farm.spouseWateredCrops(clock.getAbsoluteDay()),
                    "Four sprinklers irrigated the field first, no spouse watering receipt: "+state.chore);
            h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,npc), "Leah returned to her porch");
            actor = NpcSpawnManager.getTrackedNpc(level,npc);
            String already = MarriedHomeDialogue.next(player,actor,npc,state,dialogue);
            h.assertTrue(already != null && already.contains(".chore.already_wet") && "".equals(MarriedHomeDialogue.next(player,actor,npc,state,dialogue)),
                    "Already watered is a standalone conversation: "+already);
            StardewCraft.LOGGER.info("[SPOUSE-WATER] Leah passed dawn, 64 crops, fiber, foreign farm, NBT, edges and three successive porch interactions; another dawn with four sprinklers returned the standalone already-wet line: {} | {} | {}",first,second,third);
            h.succeed();
        } finally {
            soils.add(fiber); soils.add(foreign);
            for (var soil : soils) StardewCropRuntime.untrack(level,soil.above());
            pets.removeFarm(farm.getInstanceId());
            friends.clearPlayer(player.getUUID());
            farms.deleteFarm(farm.getOwnerUUID()); farms.deleteFarm(other.getOwnerUUID());
            clock.setCurrentYear(year); clock.setCurrentSeason(season); clock.setCurrentDay(date); clock.setCurrentTime(time);
            WeatherManager.setWeather(level,weather); WeatherManager.setTomorrowWeather(level,tomorrow);
        }
    }
}
