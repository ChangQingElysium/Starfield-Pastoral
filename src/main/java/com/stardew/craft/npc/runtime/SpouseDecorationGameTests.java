package com.stardew.craft.npc.runtime;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.DecorBlockEntity;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.core.ModTags;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.farm.FarmhouseExteriorGameTests;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.deco.DecorationService;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.npc.data.HouseholdDialogueLine;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class SpouseDecorationGameTests {
    private static int furnitureCount(ServerLevel level, SpouseResidence home) {
        var positions = new HashSet<BlockPos>();
        var bounds = home.cabin().bounds();
        ChunkPos.rangeClosed(new ChunkPos(bounds.min()),new ChunkPos(bounds.maxInclusive())).forEach(c ->
                level.getChunk(c.x,c.z).findBlocks(s -> s.is(ModTags.Blocks.FURNITURE)
                        && (!s.hasProperty(MapDecorStaticBlock.PART) || s.getValue(MapDecorStaticBlock.PART)==MapDecorStaticBlock.Part.MAIN),
                        (p,s) -> { if (bounds.contains(p)) positions.add(p.immutable()); }));
        return positions.size();
    }

    @GameTest(batch = "spouse_decorates_only_their_own_home", templateNamespace="stardewcraft_farmhouse_exterior", template="empty", timeoutTicks=1600)
    public static void spouseDecoratesOnlyTheirOwnHome(GameTestHelper h) {
        var level=h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clock=StardewTimeManager.get();
        int year=clock.getCurrentYear(), season=clock.getCurrentSeason(), date=clock.getCurrentDay(), time=clock.getCurrentTime();
        var weather=WeatherManager.getCurrentWeather(level);
        var tomorrow=WeatherManager.getTomorrowWeather(level);
        var resident=MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Decorator",ignored -> {});
        var id=resident.getUUID();
        var farms=FarmInstanceRegistry.get(level.getServer());
        var farm=farms.createFarm(UUID.randomUUID(),"Host","Shared Farm",FarmType.STANDARD);
        var cabin=FarmhouseExteriorGameTests.furnishedLegacyCabin(h,level,farm,id);
        var home=SpouseResidence.ofResident(level,farm,id);
        var buildings=BuildingWorldData.get(level.getServer());
        var mainFloor=SpouseResidence.main(farm).position(12,0,4);
        level.setBlockAndUpdate(mainFloor,ModBlocks.FLOORING_BLOCK.get().defaultBlockState());
        DecorationService.applyFlooring(level,mainFloor,"35");
        var friends=NpcFriendshipDataManager.get(level);
        String npc="elliott";
        var state=friends.getOrCreate(id,npc);
        try {
            state.addPoints(3500,3500);
            h.assertTrue(friends.engage(id,npc,1,farm.getInstanceId()) && friends.finishWedding(id,1),"Marriage in the helper's cabin");
            resident.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(home.position(9,1,7)));
            var sentinel=home.position(22,1,4);
            level.setBlockAndUpdate(sentinel,Blocks.BARREL.defaultBlockState());
            var barrel=(net.minecraft.world.level.block.entity.BarrelBlockEntity)level.getBlockEntity(sentinel);
            barrel.setItem(0,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND,3));
            clock.setCurrentTime(420); clock.setCurrentSeason(0); clock.setCurrentDay(10);
            WeatherManager.setWeather(level,"Sun");
            int before=furnitureCount(level,home);
            var sheet=NpcDataRegistry.dialogues().get(npc);
            var kitchen=home.position(4,1,3);
            boolean placed=false, floor=false, wall=false, failed=false, breakfast=false, ownRoom=false, kitchenMood=false;
            for (int y=3; y<4000 && !(placed && floor && wall && failed && breakfast && ownRoom && kitchenMood); y++) {
                clock.setCurrentYear(y);
                int today=clock.getAbsoluteDay();
                var duty=FamilyMorning.resolve(level,npc,home,null,"Sun",clock);
                if (duty==null) continue;
                if (state.decorationDay!=today) {
                    // An ordinary gift breakfast remains distinct from a decorating day.
                    var row=sheet.getAsJsonObject("married_home").getAsJsonObject(duty.topic());
                    if (!ownRoom && duty.topic().equals("spouseRoom_Elliott")) {
                        NpcScheduleRuntimeService.invalidateCache();
                        NpcScheduleRuntimeService.tick(level);
                        h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,npc),"Spawn the resident on a normal morning");
                        var actor=NpcSpawnManager.getTrackedNpc(level,npc);
                        actor.getPersistentData().putInt("FarmhouseKitchenDay",today);
                        NpcScheduleRuntimeService.invalidateCache();
                        NpcScheduleRuntimeService.tick(level);
                        var route=NpcRuntimeDataManager.get(level).getOrCreate(npc);
                        h.assertTrue(com.stardew.craft.farm.FarmhouseInterior.ROOM.equals(route.namedPointId()) && route.facing()==0,
                                "Personal room is the destination after visiting the kitchen: "+route.namedPointId());
                        var greeting=MarriedHomeDialogue.next(resident,actor,npc,state,sheet);
                        h.assertTrue(greeting!=null && greeting.startsWith(row.get("text").getAsString()+"."),"Personal room line "+greeting);
                        h.assertTrue(FamilyMorning.load(duty.save()).equals(duty),"Saved ordinary room choice");
                        ownRoom=true;
                    } else if (!kitchenMood && duty.topic().startsWith("Good_")) {
                        h.assertTrue(duty.topic().equals(MarriedHomeDialogue.indoorMood(today,level.getSeed()/2,600,14,"spring","Elliott")),
                                "Kitchen mood uses the original morning time and hearts");
                        kitchenMood=true;
                    }
                    if (!breakfast && row!=null && row.has("gifts") && row.getAsJsonObject("gifts").has("0") && duty.topic().startsWith("Indoor_Day_")) {
                        var old=level.getBlockState(kitchen);
                        level.setBlockAndUpdate(kitchen,Blocks.BARREL.defaultBlockState());
                        state.familyMorning=null;
                        var missed=FamilyMorning.resolve(level,npc,home,null,"Sun",clock);
                        h.assertTrue(missed!=null && missed.line()==4455 && missed.bedside(),"Blocked gift breakfast");
                        level.setBlockAndUpdate(kitchen,old);
                        breakfast=true;
                    }
                    continue;
                }
                if (duty.line()==4488 || duty.line()==4489) {
                    before++;
                    h.assertTrue(furnitureCount(level,home)==before,"Exactly one new furniture root");
                    var local=duty.furnitureSpot();
                    var feet=home.position(local.getX(),local.getY(),local.getZ());
                    var item=level.getBlockState(feet.east());
                    h.assertTrue(item.is(ModTags.Blocks.FURNITURE) && duty.localFacing()==Direction.EAST,"Face the new piece");
                    if (!placed) {
                        NpcScheduleRuntimeService.invalidateCache();
                        NpcScheduleRuntimeService.tick(level);
                        h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,npc),"Spawn the decorator");
                        var actor=NpcSpawnManager.getTrackedNpc(level,npc);
                        var conversations=new java.util.ArrayList<String>();
                        for (int n=0;n<15;n++) {
                            var part=MarriedHomeDialogue.next(resident,actor,npc,state,sheet);
                            if (part==null || part.isEmpty()) break;
                            conversations.add(part);
                        }
                        h.assertTrue(conversations.size()>=3 && conversations.get(conversations.size()-2).contains(".4486:")
                                && com.stardew.craft.port.PortJava.getLast(conversations).contains("."+duty.line()),"Ordinary greeting, question and delivery comment: "+conversations);
                        var copy=NpcFriendshipDataManager.load(friends.save(new CompoundTag()),level.registryAccess()).get(id,npc);
                        h.assertTrue(copy.decorationDay==today && duty.equals(copy.familyMorning),"Save the result and daily receipt");
                        for (int n=0;n<3;n++) h.assertTrue(duty.equals(FamilyMorning.resolve(level,npc,home,null,"Sun",clock)),"Reentering preserves the decision");
                        h.assertTrue(furnitureCount(level,home)==before,"No second delivery on return");
                        StardewCraft.LOGGER.info("[SPOUSE-DECOR] Installed {} in helper cabin at {}; conversations {}",item,feet.east(),conversations);
                        placed=true;
                    }
                } else if (duty.line()==4497) {
                    var p=duty.furnitureSpot();
                    var tile=home.position(p.getX(),p.getY()-1,p.getZ());
                    var style=((DecorBlockEntity)level.getBlockEntity(tile)).getStyleId();
                    var key=p.getX()>=18 ? "Floor_BEDROOM" : "Floor_LIVING_ROOM";
                    h.assertTrue(Integer.parseInt(style)>=0 && Integer.parseInt(style)<40 && style.equals(buildings.cabinDecoration(home.cabin(),key)), "Save the selected room's floor style "+key+"="+style);
                    h.assertTrue(level.getBlockEntity(mainFloor) instanceof DecorBlockEntity main && "35".equals(main.getStyleId()),"Main farmhouse retains its floor");
                    if (!floor) StardewCraft.LOGGER.info("[SPOUSE-DECOR] Changed {} in the cabin to {}, the main farmhouse kept its own finish",key,style);
                    floor=true;
                } else if (duty.furnitureSpot()!=null) {
                    h.assertTrue(buildings.cabinDecoration(home.cabin(),"Wall_BEDROOM").isEmpty()
                            && buildings.cabinDecoration(home.cabin(),"Wall_LIVING_ROOM").isEmpty(),"An open tile has no wallpaper ID");
                    wall=true;
                } else if (!failed) {
                    var old=level.getBlockState(kitchen);
                    level.setBlockAndUpdate(kitchen,Blocks.BARREL.defaultBlockState());
                    // Observe a later unsuccessful delivery with an already occupied kitchen.
                    for (int offset=4000; offset<6500 && !failed; offset++) {
                        clock.setCurrentYear(offset);
                        var missed=FamilyMorning.resolve(level,npc,home,null,"Sun",clock);
                        if (missed!=null && missed.line()==4490) failed=missed.bedside();
                        if (missed!=null && (missed.line()==4488 || missed.line()==4489)) before++;
                    }
                    level.setBlockAndUpdate(kitchen,old);
                }
            }
            h.assertTrue(placed && floor && wall && failed && breakfast && ownRoom && kitchenMood,"Furniture, floor, wallpaper no-op, failed delivery and breakfast: "+List.of(placed,floor,wall,failed,breakfast,ownRoom,kitchenMood));
            h.assertTrue(barrel.getItem(0).getCount()==3 && level.getBlockEntity(sentinel)==barrel,"Original furniture contents survive");
            StardewCraft.LOGGER.info("[SPOUSE-DECOR] Passed one delivery per day, isolated finishes, wallpaper no-op, blocked kitchen, breakfast, personal room route and dialogue, kitchen mood and protected contents");
            h.succeed();
        } finally {
            friends.clearPlayer(id);
            buildings.demolish(cabin); farms.deleteFarm(farm.getOwnerUUID());
            clock.setCurrentYear(year); clock.setCurrentSeason(season); clock.setCurrentDay(date); clock.setCurrentTime(time);
            WeatherManager.setWeather(level,weather); WeatherManager.setTomorrowWeather(level,tomorrow);
        }
    }
}
