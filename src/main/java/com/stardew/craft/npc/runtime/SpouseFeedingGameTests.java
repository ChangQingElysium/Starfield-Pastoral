package com.stardew.craft.npc.runtime;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.animal.runtime.*;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.blockentity.FeedTroughBlockEntity;
import com.stardew.craft.building.runtime.*;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.*;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class SpouseFeedingGameTests {
    private static BuildingRecord house(GameTestHelper h, ServerLevel level, FarmInstance farm,
                                        ResourceLocation family, BlockPos center, boolean ready) {
        var bounds = new BuildingBounds(center.offset(-4,0,-4), center.offset(5,4,5));
        for (var p : BlockPos.betweenClosed(bounds.min().below(),center.offset(5,-1,5)))
            level.setBlockAndUpdate(p, Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(center, PrefabDefinitions.managerBlock(family).defaultBlockState());
        for (int i=0; i<4; i++) level.setBlockAndUpdate(center.offset(i-3,0,-3),ModBlocks.FEED_TROUGH.get().defaultBlockState());
        com.stardew.craft.gametest.ResidenceFixtures.place(level, center.offset(3,0,-3), ModBlocks.HAY_HOPPER.get());
        var home = BuildingRecord.waiting(farm.getInstanceId(),farm.getSlotIndex(),family,BuildingRecord.Mode.SELF_BUILT,
                level.dimension().location(),center,center,Direction.SOUTH,bounds);
        var buildings = BuildingWorldData.get(level.getServer());
        h.assertTrue(buildings.register(home)==BuildingWorldData.Result.SUCCESS, "Register house");
        if (ready) {
            buildings.acceptSelf(home.id(),home.revision(),1);
            BuildingResidence.refresh(level,buildings.find(home.id()));
            h.assertTrue(LivestockHomes.accepts(buildings.find(home.id())), "Usable animal house "+family);
        }
        return buildings.find(home.id());
    }

    private static int servings(ServerLevel level, BuildingRecord house) {
        int n=0;
        for (int i=0;i<4;i++) if (LivestockService.hasHay(level,house.manager().offset(i-3,0,-3),false)) n++;
        return n;
    }

    @GameTest(batch = "married_farmhand_feeds_at_dawn", templateNamespace="stardewcraft_farmhouse_exterior", template="empty", timeoutTicks=1600)
    public static void marriedFarmhandFeedsAtDawn(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clock = StardewTimeManager.get();
        int year=clock.getCurrentYear(), season=clock.getCurrentSeason(), date=clock.getCurrentDay(), minutes=clock.getCurrentTime();
        String weather=WeatherManager.getCurrentWeather(level), tomorrow=WeatherManager.getTomorrowWeather(level);
        var farmer=MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Keeper",ignored -> {});
        var farms=FarmInstanceRegistry.get(level.getServer());
        var farm=farms.createFarm(UUID.randomUUID(),"Host","Orchard",FarmType.STANDARD);
        var other=farms.createFarm(UUID.randomUUID(),"Visitor","Meadow",FarmType.STANDARD);
        var friends=NpcFriendshipDataManager.get(level);
        var livestock=LivestockWorldData.get(level.getServer());
        String npc="harvey";
        UUID secondFarmer = UUID.randomUUID();
        try {
            var anchor = farm.getSpawnPoint().east(48);
            var proposedOrigin = anchor.offset(-7,0,-8).atY(-24);
            var oldWall = proposedOrigin.offset(25,1,5);
            level.setBlockAndUpdate(oldWall, Blocks.BRICKS.defaultBlockState());
            FarmhouseExteriorGameTests.furnishedLegacyCabin(h,level,farm,farmer.getUUID());
            var residence = SpouseResidence.ofResident(level,farm,farmer.getUUID());
            h.assertTrue(!residence.cabin().reservation().contains(oldWall) && level.getBlockState(oldWall).is(Blocks.BRICKS),
                    "Old wall in the future bedroom was preserved outside the new room reservation");
            var porch = residence.porchStandingSpot();
            BuildingProtection.internal(() -> {
                level.setBlockAndUpdate(porch.below(),Blocks.OAK_PLANKS.defaultBlockState());
                level.setBlockAndUpdate(porch,Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(porch.above(),Blocks.AIR.defaultBlockState());
            });
            var center=farm.getSpawnPoint().south(25);
            var coop=house(h,level,farm,PrefabDefinitions.COOP,center,true);
            var barn=house(h,level,farm,PrefabDefinitions.BARN,center.east(15),true);
            var unfinished=house(h,level,farm,PrefabDefinitions.COOP,center.east(30),false);
            var foreign=house(h,level,other,PrefabDefinitions.COOP,other.getSpawnPoint().south(25),true);
            var full=barn.manager().offset(-3,0,-3);
            ((FeedTroughBlockEntity)level.getBlockEntity(full)).setHayPresent(true);
            livestock.hay(farm.getInstanceId(),6);
            livestock.hay(other.getInstanceId(),9);

            clock.setCurrentYear(3); clock.setCurrentSeason(3); clock.setCurrentDay(1); clock.setCurrentTime(360);
            WeatherManager.setWeather(level,"Sun");
            var id=farmer.getUUID();
            var state=friends.getOrCreate(id,npc);
            state.addPoints(3500,3749);
            h.assertTrue(friends.engage(id,npc,clock.getAbsoluteDay()) && friends.finishWedding(id,clock.getAbsoluteDay()),"Marriage setup");
            SpouseWateringGameTests.preparePreviousEvening(h,level,farm,3,SpouseChores.Result.FEED_PENDING,state);
            var hen=new LivestockRecord(UUID.randomUUID(),id,farm.getInstanceId(),coop.id(),"Dot",livestock.allocateRandomId(),clock.getAbsoluteDay(),
                    new LivestockCare(5,5,500,200,0,0,0,true),
                    new LivestockLocation(center.south(),center,false,clock.getAbsoluteDay()*144,false),LivestockSpecies.WHITE_CHICKEN,"",false,true);
            livestock.put(hen);
            clock.advanceDay();
            int today=clock.getAbsoluteDay();
            h.assertTrue(state.chore==SpouseChores.Result.FED,"Winter feeding duty "+state.chore+" / "+WeatherManager.getCurrentWeather(level));
            h.assertTrue(livestock.find(hen.id()).settledDay()==today && livestock.find(hen.id()).care().friendship()<500,
                    "Yesterday's empty trough still affected the hen");
            h.assertTrue(servings(level,coop)==4 && servings(level,barn)==3 && livestock.hay(farm.getInstanceId())==0,
                    "Six silo hay plus one existing serving should make four coop and three barn servings");
            h.assertTrue(servings(level,unfinished)==0 && servings(level,foreign)==0 && livestock.hay(other.getInstanceId())==9,
                    "Unfinished home and foreign farm untouched");
            h.assertTrue(FarmInstance.load(farm.save()).spouseFedAnimals(today),"Farm daily receipt survives reload");
            h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,npc),"Locate Harvey");
            var actor=NpcSpawnManager.getTrackedNpc(level,npc);
            farmer.setPos(porch.south().getBottomCenter());
            var dialogue=NpcDataRegistry.dialogues().get(npc);
            String line=MarriedHomeDialogue.next(farmer,actor,npc,state,dialogue);
            String next=MarriedHomeDialogue.next(farmer,actor,npc,state,dialogue);
            h.assertTrue(line!=null && line.startsWith("stardewcraft.married.chore.fed_animals") && next!=null && next.startsWith("stardewcraft.married.harvey.outdoor_"),"Porch conversation "+line+" then "+next);
            var reloaded=NpcFriendshipDataManager.load(friends.save(new CompoundTag(),level.registryAccess()),level.registryAccess()).get(id,npc);
            h.assertTrue(reloaded.chore==SpouseChores.Result.FED,"Feeding outcome persisted");

            livestock.hay(farm.getInstanceId(),4);
            LivestockService.hasHay(level,full,true);
            h.assertTrue(LivestockService.feedForSpouse(level.getServer(),farm.getInstanceId(),today)
                    && servings(level,barn)==2 && livestock.hay(farm.getInstanceId())==4,"Replay preserves consumed servings and silo");
            livestock.hay(farm.getInstanceId(),0);
            h.assertTrue(LivestockService.feedForSpouse(level.getServer(),farm.getInstanceId(),today+1) && servings(level,barn)==2,
                    "Empty silo still qualifies for original house-visited dialogue");
            livestock.remove(hen.id());
            var penny = friends.getOrCreate(secondFarmer, "penny");
            penny.addPoints(3500,3749);
            FarmhouseExteriorGameTests.furnishedLegacyCabin(h,level,farm,secondFarmer,farm.getSpawnPoint().east(75));
            h.assertTrue(friends.engage(secondFarmer,"penny",today,farm.getInstanceId()) && friends.finishWedding(secondFarmer,today), "Second married household");
            var secondPorch = SpouseResidence.ofResident(level,farm,secondFarmer).porchStandingSpot();
            BuildingProtection.internal(() -> {
                level.setBlockAndUpdate(secondPorch.below(),Blocks.OAK_PLANKS.defaultBlockState());
                level.setBlockAndUpdate(secondPorch,Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(secondPorch.above(),Blocks.AIR.defaultBlockState());
            });
            SpouseWateringGameTests.preparePreviousEvening(h,level,farm,clock.getCurrentYear()+1,SpouseChores.Result.FEED_PENDING,state,penny);
            livestock.hay(farm.getInstanceId(),5);
            clock.advanceDay();
            var outcomes = java.util.List.of(state.chore,penny.chore);
            h.assertTrue(outcomes.contains(SpouseChores.Result.FED) && outcomes.contains(SpouseChores.Result.NONE)
                    && servings(level,coop)==4 && servings(level,barn)==4 && livestock.hay(farm.getInstanceId())==3,
                    "Two farmhand spouses scheduled to feed, one farm receipt and one chore dialogue: "+outcomes);
            StardewCraft.LOGGER.info("[SPOUSE-FEED] Two eligible cabin spouses on one winter morning: Harvey {}, Penny {}, hay remaining 3",state.chore,penny.chore);
            StardewCraft.LOGGER.info("[SPOUSE-FEED] Harvey passed winter dawn: 6 silo hay, coop 4, barn 3, foreign 0, construction 0, hungry hen, saved receipt and replay. {} | {}",line,next);
            h.succeed();
        } finally {
            friends.clearPlayer(secondFarmer); friends.clearPlayer(farmer.getUUID());
            farms.deleteFarm(farm.getOwnerUUID()); farms.deleteFarm(other.getOwnerUUID());
            clock.setCurrentYear(year); clock.setCurrentSeason(season); clock.setCurrentDay(date); clock.setCurrentTime(minutes);
            WeatherManager.setWeather(level,weather); WeatherManager.setTomorrowWeather(level,tomorrow);
        }
    }
}
