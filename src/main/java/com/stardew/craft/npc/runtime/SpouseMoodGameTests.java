package com.stardew.craft.npc.runtime;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.core.ModTags;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.farm.FarmhouseExteriorGameTests;
import com.stardew.craft.farm.FarmhouseInterior;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.npc.data.HouseholdDialogueLine;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import com.stardew.craft.weather.WeatherManager;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class SpouseMoodGameTests {
    @GameTest(batch = "spouse_chooses_furniture_on_an_unhappy_morning", templateNamespace="stardewcraft_farmhouse_exterior", template="empty", timeoutTicks=1600)
    public static void spouseChoosesFurnitureOnAnUnhappyMorning(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clock = StardewTimeManager.get();
        int year = clock.getCurrentYear(), season = clock.getCurrentSeason(), date = clock.getCurrentDay(), time = clock.getCurrentTime();
        String weather = WeatherManager.getCurrentWeather(level), tomorrow = WeatherManager.getTomorrowWeather(level);
        var viewer = MarriageHouseholdGameTests.recordingPlayer(level, UUID.randomUUID(), "MorningFarmer", ignored -> {});
        var id = viewer.getUUID();
        var registry = FarmInstanceRegistry.get(level.getServer());
        var farm = registry.createFarm(UUID.randomUUID(), "Host", "Furniture", FarmType.STANDARD);
        var cabin = FarmhouseExteriorGameTests.furnishedLegacyCabin(h, level, farm, id);
        var home = SpouseResidence.ofResident(level, farm, id);
        var friends = NpcFriendshipDataManager.get(level);
        String npc = "sam";
        var state = friends.getOrCreate(id, npc);
        Runnable cleanup = () -> {
            friends.clearPlayer(id);
            BuildingWorldData.get(level.getServer()).demolish(cabin);
            registry.deleteFarm(farm.getOwnerUUID());
            clock.setCurrentYear(year); clock.setCurrentSeason(season); clock.setCurrentDay(date); clock.setCurrentTime(time);
            WeatherManager.setWeather(level,weather); WeatherManager.setTomorrowWeather(level,tomorrow);
        };
        try {
            state.addPoints(3500,3500);
            h.assertTrue(friends.engage(id,npc,1,farm.getInstanceId()) && friends.finishWedding(id,1), "Marriage to the cabin resident");
            state.addPoints(-3000,3500);
            var anchor = home.position(12,1,5);
            level.setBlockAndUpdate(anchor,ModBlocks.WALNUT_CHAIR.get().defaultBlockState());
            level.setBlockAndUpdate(anchor.west(),Blocks.AIR.defaultBlockState());
            viewer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(9,1,8)));
            WeatherManager.setWeather(level,"Sun");
            clock.setCurrentTime(420);
            clock.setCurrentSeason(0);
            clock.setCurrentDay(9); // Tuesday, no regular trip for Sam.
            FamilyMorning mood = null;
            BlockPos start = null;
            for (int y=3; y<800; y++) {
                clock.setCurrentYear(y);
                mood = FamilyMorning.resolve(level,npc,home,null,"Sun",clock);
                if (mood == null || mood.line() != 4431) continue;
                var end = BlockPos.containing(FamilyMorning.targetAt(level,home,npc,FamilyMorning.FURNITURE));
                for (var direction : Direction.Plane.HORIZONTAL) {
                    var near = end.relative(direction);
                    var far = near.relative(direction);
                    if (level.isEmptyBlock(near) && level.isEmptyBlock(near.above()) && level.isEmptyBlock(far)
                            && level.isEmptyBlock(far.above()) && home.hasChildFloor(level, near) && home.hasChildFloor(level, far)) {
                        start = far;
                        break;
                    }
                }
                if (start != null) break;
            }
            h.assertTrue(start != null && mood != null && mood.line()==4431, "Find the original two-interaction morning in a furnished home, last decision "+mood);
            var target = FamilyMorning.targetAt(level,home,npc,FamilyMorning.FURNITURE);
            var feet = BlockPos.containing(target);
            h.assertTrue(home.contains(feet) && level.getBlockState(feet.east()).is(ModTags.Blocks.FURNITURE),"Face an actual furnishing in the spouse's own home");
            NpcScheduleRuntimeService.invalidateCache();
            NpcScheduleRuntimeService.tick(level);
            var movement = NpcRuntimeDataManager.get(level).getOrCreate(npc);
            h.assertTrue(FamilyMorning.FURNITURE.equals(movement.namedPointId()) && movement.facing()==1,
                    "Morning schedule walks to the chosen furniture and faces east: "+movement.namedPointId()+"/"+movement.facing());
            h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,npc), "Spawn Sam from his schedule");
            var actor = NpcSpawnManager.getTrackedNpc(level,npc);
            var sheet = NpcDataRegistry.dialogues().get(npc);
            String first = MarriedHomeDialogue.next(viewer,actor,npc,state,sheet);
            String second = MarriedHomeDialogue.next(viewer,actor,npc,state,sheet);
            h.assertTrue((HouseholdDialogueLine.MOOD+"4431.0").equals(first) && (HouseholdDialogueLine.MOOD+"4431.1").equals(second)
                    && "".equals(MarriedHomeDialogue.next(viewer,actor,npc,state,sheet)), "Two interactions then silence: "+first+", "+second);
            var copy = NpcFriendshipDataManager.load(friends.save(new CompoundTag()),level.registryAccess()).get(id,npc);
            h.assertTrue(mood.equals(copy.familyMorning),"Chosen furniture position and exact line survive reload");
            actor.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(start));
            var oldBlock = level.getBlockState(feet);
            level.setBlockAndUpdate(feet,Blocks.STONE.defaultBlockState());
            h.assertTrue(mood.equals(FamilyMorning.resolve(level,npc,home,null,"Sun",clock)),"Afternoon changes cannot reroll the morning");
            state.readHomePart((clock.getAbsoluteDay()-1)*4, "", 0);
            state.familyMorning = null; // Replay the same dawn with the place already blocked.
            var blocked = FamilyMorning.resolve(level,npc,home,null,"Sun",clock);
            h.assertTrue(blocked != null && blocked.bedside() && blocked.line()==4406,"Blocked first choice goes back to bed");
            NpcScheduleRuntimeService.invalidateCache();
            NpcScheduleRuntimeService.tick(level);
            h.assertTrue(FarmhouseInterior.BEDSIDE.equals(movement.namedPointId()) && movement.facing()==1,"Blocked morning bedside route");
            h.assertTrue("stardewcraft.married.children.obstacle.4406".equals(MarriedHomeDialogue.next(viewer,actor,npc,state,sheet)), "Bedside dialogue");

            Set<Integer> male = new HashSet<>(), female = new HashSet<>();
            var random = StardewDeterministicRandom.createFromDoubles(91,2,3,4,5);
            for (int i=0; i<500; i++) {
                male.add(FamilyMorning.unhappyLine(random,true));
                female.add(FamilyMorning.unhappyLine(random,false));
            }
            h.assertTrue(male.equals(Set.of(4420,4421,4422,4423,4424,4425,4426,4431,4432,4433))
                    && female.equals(Set.of(4420,4421,4422,4423,4424,4425,4426,4427,4429,4432,4433)), "Exact gender-specific source pools");
            level.setBlockAndUpdate(feet, oldBlock);
            state.familyMorning = mood;
            NpcScheduleRuntimeService.invalidateCache();
            NpcScheduleRuntimeService.tick(level);
            follow(h,level,actor,start,feet,cleanup);
        } catch (RuntimeException | Error failure) {
            cleanup.run();
            throw failure;
        }
    }
    @GameTest(batch = "rainy_spouse_uses_household_windows", templateNamespace="stardewcraft_farmhouse_exterior", template="empty", timeoutTicks=1600)
    public static void rainySpouseUsesHouseholdWindows(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clock = StardewTimeManager.get();
        int year=clock.getCurrentYear(), season=clock.getCurrentSeason(), date=clock.getCurrentDay(), time=clock.getCurrentTime();
        var viewer = MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"WindowFarmer",ignored -> {});
        var id = viewer.getUUID();
        var registry = FarmInstanceRegistry.get(level.getServer());
        var farm = registry.createFarm(UUID.randomUUID(),"Host","Rain windows",FarmType.STANDARD);
        var cabin = FarmhouseExteriorGameTests.furnishedLegacyCabin(h,level,farm,id);
        var home = SpouseResidence.ofResident(level,farm,id);
        var friends = NpcFriendshipDataManager.get(level);
        var state = friends.getOrCreate(id,"haley");
        var weather = WeatherManager.getCurrentWeather(level);
        var tomorrow = WeatherManager.getTomorrowWeather(level);
        try {
            state.addPoints(2500,3500);
            h.assertTrue(friends.engage(id,"haley",1,farm.getInstanceId()) && friends.finishWedding(id,1),"Marry the cabin resident");
            var wall = home.position(19,2,1);
            var floor = wall.below().south();
            var window = ModBlocks.PORTHOLE.get().defaultBlockState()
                    .setValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING,Direction.SOUTH);
            level.setBlockAndUpdate(wall.north(),Blocks.OAK_PLANKS.defaultBlockState());
            level.setBlockAndUpdate(wall,window);
            level.setBlockAndUpdate(floor,Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(floor.above(),Blocks.AIR.defaultBlockState());
            viewer.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(9,1,8)));
            WeatherManager.setWeather(level,"Rain");
            clock.setCurrentSeason(0); clock.setCurrentDay(9); clock.setCurrentTime(420);
            FamilyMorning morning = null;
            for (int y=3; y<300; y++) {
                clock.setCurrentYear(y);
                morning = FamilyMorning.resolve(level,"haley",home,null,"Rain",clock);
                if (morning!=null && morning.line()==4498) break;
            }
            h.assertTrue(morning!=null && morning.line()==4498,"Find a visit to the bedroom porthole, last choice "+morning);
            h.assertTrue(FamilyMorning.targetAt(level,home,"haley",FamilyMorning.FURNITURE).equals(net.minecraft.world.phys.Vec3.atBottomCenterOf(floor)),"Stand on the floor below the wall-mounted porthole");
            NpcScheduleRuntimeService.invalidateCache();
            NpcScheduleRuntimeService.tick(level);
            var movement = NpcRuntimeDataManager.get(level).getOrCreate("haley");
            h.assertTrue(FamilyMorning.FURNITURE.equals(movement.namedPointId()) && movement.facing()==0,"Face the actual window");
            h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,"haley"),"Spawn Haley on the rainy schedule");
            var actor = NpcSpawnManager.getTrackedNpc(level,"haley");
            var sheet = NpcDataRegistry.dialogues().get("haley");
            var line = HouseholdDialogueLine.parse(MarriedHomeDialogue.next(viewer,actor,"haley",state,sheet));
            h.assertTrue(line!=null && line.key().endsWith(".4498") && Boolean.FALSE.equals(line.maleSpeaker()),"Window dialogue uses Haley's voice");
            var loaded = NpcFriendshipDataManager.load(friends.save(new CompoundTag()),level.registryAccess());
            h.assertTrue(morning.equals(loaded.get(id,"haley").familyMorning),"Remember window and facing during restart");
            actor.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(9,1,6)));
            // Turn the same furnishing onto a different wall. The next dawn should face the window.
            var side = home.position(24,2,4);
            var nextFeet = side.below().west();
            level.setBlockAndUpdate(side.east(),Blocks.OAK_PLANKS.defaultBlockState());
            level.setBlockAndUpdate(side,window.setValue(com.stardew.craft.block.decor.MapDecorStaticBlock.FACING,Direction.WEST));
            level.setBlockAndUpdate(nextFeet,Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(nextFeet.above(),Blocks.AIR.defaultBlockState());
            state.familyMorning=null;
            var ordered=FamilyMorning.resolve(level,"haley",home,null,"Rain",clock);
            h.assertTrue(ordered!=null && ordered.equals(morning), "The first of two windows is still preferred");
            level.removeBlock(wall,false);
            level.setBlockAndUpdate(wall,window);
            state.familyMorning=null;
            var rotated=FamilyMorning.resolve(level,"haley",home,null,"Rain",clock);
            h.assertTrue(rotated!=null && rotated.line()==4498 && rotated.localFacing()==Direction.EAST
                    && FamilyMorning.targetAt(level,home,"haley",FamilyMorning.FURNITURE).equals(net.minecraft.world.phys.Vec3.atBottomCenterOf(nextFeet)),"Facing follows a window on the side wall");
            level.setBlockAndUpdate(nextFeet,Blocks.BARREL.defaultBlockState());
            state.familyMorning=null;
            var otherWindow=FamilyMorning.resolve(level,"haley",home,null,"Rain",clock);
            h.assertTrue(otherWindow!=null && otherWindow.equals(morning),"Skip a blocked older window and use the next one");
            level.removeBlock(wall,false);
            state.familyMorning=null;
            state.readHomePart((clock.getAbsoluteDay()-1)*4,"",0);
            var blocked=FamilyMorning.resolve(level,"haley",home,null,"Rain",clock);
            h.assertTrue(blocked!=null && blocked.bedside() && blocked.line()==4499,"Blocked window goes back to bed");
            NpcScheduleRuntimeService.invalidateCache();
            NpcScheduleRuntimeService.tick(level);
            h.assertTrue(FarmhouseInterior.BEDSIDE.equals(movement.namedPointId()) && (HouseholdDialogueLine.MOOD+"4499").equals(
                    MarriedHomeDialogue.next(viewer,actor,"haley",state,sheet)),"Rainy bedside dialogue and route");
            state.addPoints(250,3500);
            state.familyMorning=null;
            var eleven=FamilyMorning.resolve(level,"haley",home,null,"Rain",clock);
            h.assertTrue(eleven==null || eleven.line()!=4498 && eleven.line()!=4499,"Eleven hearts excludes this window visit");
            StardewCraft.LOGGER.info("[SPOUSE-RAIN] Passed porthole at {}, side wall {}, placement and replacement order, alternate and blocked windows, both responses, 11-heart boundary and reload",floor,nextFeet);
            h.succeed();
        } finally {
            friends.clearPlayer(id);
            BuildingWorldData.get(level.getServer()).demolish(cabin);
            registry.deleteFarm(farm.getOwnerUUID());
            clock.setCurrentYear(year); clock.setCurrentSeason(season); clock.setCurrentDay(date); clock.setCurrentTime(time);
            WeatherManager.setWeather(level,weather); WeatherManager.setTomorrowWeather(level,tomorrow);
        }
    }

    private static void follow(GameTestHelper h, ServerLevel level, StardewNpcEntity actor, BlockPos start, BlockPos feet, Runnable cleanup) {
        class Walk implements Runnable {
            int previousTick = actor.tickCount;
            int ticks;
            boolean walked;
            @Override public void run() {
                try {
                    if (level.players().isEmpty() && !Boolean.getBoolean("stardewcraft.npcHeadlessScheduleTest")) {
                        if (previousTick == actor.tickCount) level.tickNonPassenger(actor);
                        previousTick = actor.tickCount;
                        NpcCentralMovementService.tick(level);
                    }
                    var p = actor.position();
                    if (ticks % 100 == 0) StardewCraft.LOGGER.info("[SPOUSE-MOOD] Walk tick {} at {} toward {}, yaw {}", ticks,p,feet,actor.getYRot());
                    if (p.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(start)) > .1 && p.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(feet)) > .12) walked = true;
                    if (walked && p.distanceToSqr(net.minecraft.world.phys.Vec3.atBottomCenterOf(feet)) < .015
                            && Math.abs(net.minecraft.util.Mth.wrapDegrees(actor.getYRot()+90)) < 4) {
                        StardewCraft.LOGGER.info("[SPOUSE-MOOD] Passed actual walk {} to {} in {} ticks facing {}, both conversations, saved target, blocked bedside and gender-specific lines",start,feet,ticks,actor.getYRot());
                        cleanup.run();
                        h.succeed();
                        return;
                    }
                    h.assertTrue(++ticks < 400, "Furniture walk from "+start+" toward "+feet+" ended "+p+" yaw="+actor.getYRot()+" walked="+walked);

                } catch (RuntimeException | Error failure) {
                    cleanup.run();
                    throw failure;
                }
            }
        }
        h.onEachTick(new Walk());
    }

}
