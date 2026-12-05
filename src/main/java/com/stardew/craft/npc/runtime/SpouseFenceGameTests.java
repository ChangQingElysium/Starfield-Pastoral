package com.stardew.craft.npc.runtime;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.RuralFenceBlock;
import com.stardew.craft.building.runtime.BuildingProtection;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.*;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import com.stardew.craft.port.PortBlockInteraction;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class SpouseFenceGameTests {
    private static void place(GameTestHelper h, ServerPlayer player, BlockPos pos, RuralFenceBlock block) {
        var level = player.serverLevel();
        // A retired test farm may reuse the same slot with its previous fence still standing.
        if (level.getBlockState(pos).getBlock() instanceof RuralFenceBlock) level.removeBlock(pos, false);
        level.setBlockAndUpdate(pos.below(),Blocks.OAK_PLANKS.defaultBlockState());
        player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos.south(3)));
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(block));
        var hit = new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0,.5,0),Direction.UP,pos.below(),false);
        var ctx = new BlockPlaceContext(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));
        h.assertTrue(((BlockItem)block.asItem()).place(ctx).consumesAction() && level.getBlockState(pos.above()).is(block),"Place both fence cells "+pos);
    }

    private static int condition(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getValue(RuralFenceBlock.CONDITION);
    }

    private static CompoundTag post(FarmInstance farm, BlockPos pos) {
        return farm.save().getCompound("FarmFences").getList("Posts",Tag.TAG_COMPOUND).stream()
                .map(CompoundTag.class::cast).filter(tag->tag.getLong("Pos")==pos.asLong()).findFirst().orElseThrow();
    }

    @GameTest(batch = "married_farmhand_repairs_fences_at_dawn", templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=1600)
    public static void marriedFarmhandRepairsFencesAtDawn(GameTestHelper h) {
        var level=h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clock=StardewTimeManager.get();
        int year=clock.getCurrentYear(), season=clock.getCurrentSeason(), date=clock.getCurrentDay(), time=clock.getCurrentTime();
        String weather=WeatherManager.getCurrentWeather(level), tomorrow=WeatherManager.getTomorrowWeather(level);
        var player=MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"FenceKeeper",ignored->{});
        var farms=FarmInstanceRegistry.get(level.getServer());
        var farm=farms.createFarm(UUID.randomUUID(),"Host","Garden",FarmType.STANDARD);
        var neighbor=MarriageHouseholdGameTests.recordingPlayer(level,UUID.randomUUID(),"Neighbor",ignored->{});
        var other=farms.createFarm(neighbor.getUUID(),"Neighbor","Grove",FarmType.STANDARD);
        var friends=NpcFriendshipDataManager.get(level);
        var wood=ModBlocks.WOOD_FENCE.get();
        var hardwood=ModBlocks.HARDWOOD_FENCE.get();
        var stone=ModBlocks.STONE_FENCE.get();
        var origin=farm.getSpawnPoint().south(25);
        var rows=List.of(origin,origin.east(),origin.east(2),origin.east(3),
                origin.east(35),origin.east(36),origin.east(37),origin.east(38));
        var materials=List.of(wood,hardwood,stone,stone);
        var foreign=other.getSpawnPoint().south(25);
        var scenery=origin.south(4);
        String npc="sam";
        try {
            FarmhouseExteriorGameTests.furnishedLegacyCabin(h,level,farm,player.getUUID());
            var porch=SpouseResidence.ofResident(level,farm,player.getUUID()).porchStandingSpot();
            BuildingProtection.internal(()->{
                level.setBlockAndUpdate(porch.below(),Blocks.OAK_PLANKS.defaultBlockState());
                level.setBlockAndUpdate(porch,Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(porch.above(),Blocks.AIR.defaultBlockState());
            });
            clock.setCurrentYear(3); clock.setCurrentSeason(3); clock.setCurrentDay(1); clock.setCurrentTime(360);
            WeatherManager.setWeather(level,"Sun");
            var state=friends.getOrCreate(player.getUUID(),npc);
            state.addPoints(3500,3749);
            h.assertTrue(friends.engage(player.getUUID(),npc,clock.getAbsoluteDay()) && friends.finishWedding(player.getUUID(),clock.getAbsoluteDay()),"Marriage setup");
            SpouseWateringGameTests.preparePreviousEvening(h,level,farm,3,SpouseChores.Result.REPAIR_PENDING,state);
            for (int i=0;i<rows.size();i++) place(h,player,rows.get(i),materials.get(i%materials.size()));
            place(h,neighbor,foreign,wood);
            level.setBlockAndUpdate(scenery.below(),Blocks.OAK_PLANKS.defaultBlockState());
            level.setBlockAndUpdate(scenery,wood.defaultBlockState());
            wood.placeExtensions(level,scenery,level.getBlockState(scenery));
            h.assertTrue(post(farm,origin).getDouble("Lifetime")>=54 && post(farm,origin).getDouble("Lifetime")<=58
                    && post(farm,origin.east()).getDouble("Lifetime")>=558 && post(farm,origin.east()).getDouble("Lifetime")<=562,"Source material lifetimes");
            var registeredStone=post(farm,origin.east(2));
            h.assertTrue(registeredStone.getString("Material").equals("STONE") && registeredStone.getDouble("Lifetime")>=118
                    && registeredStone.getDouble("Lifetime")<=122,"Stone has its own source life and saved identity");
            var stoneState=level.getBlockState(origin.east(2));
            h.assertTrue(stoneState.getValue(RuralFenceBlock.CONNECTIONS.get(Direction.EAST))
                    && !stoneState.getValue(RuralFenceBlock.CONNECTIONS.get(Direction.WEST)),"Stone connects to stone, leaving the hardwood separate");
            other.markActiveOnDay(clock.getAbsoluteDay());
            other.setGoldClockState(true,true);
            clock.advanceDay();
            int today=clock.getAbsoluteDay();
            h.assertTrue(state.chore==SpouseChores.Result.REPAIRED && farm.fences().repaired(today),
                    "Sam selected fence repair: chore="+state.chore+", porch="+state.porchLine+", decision="+state.porchDecisionDay
                            +", day="+today+", weather="+WeatherManager.getCurrentWeather(level)
                            +", stop="+NpcRuntimeDataManager.get(level).getOrCreate(npc).namedPointId());
            var fresh=rows.stream().filter(p->condition(level,p)==RuralFenceBlock.FRESH).toList();
            h.assertTrue(fresh.equals(rows.subList(0,4)) || fresh.equals(rows.subList(4,8)),"One of two distant mixed fence lines repaired: "+fresh);
            var worn=rows.stream().filter(p->!fresh.contains(p)).findFirst().orElseThrow();
            h.assertTrue(condition(level,worn.above())==RuralFenceBlock.WORN && Block.getDrops(level.getBlockState(worn),level,worn,null).isEmpty()
                    && Block.getDrops(level.getBlockState(com.stardew.craft.port.PortJava.getFirst(fresh)),level,com.stardew.craft.port.PortJava.getFirst(fresh),null).size()==1,"Old and newly repaired fence drops");
            h.assertTrue(condition(level,scenery)==0 && condition(level,foreign)==0 && !other.fences().repaired(today),"Decor and neighbor's clock-protected fence");
            var restored=FarmInstance.load(farm.save());
            h.assertTrue(restored.fences().repaired(today) && !farm.fences().repairNearby(level,farm,today)
                    && post(restored,origin.east(2)).getString("Material").equals("STONE"),"Daily repair receipt and stone identity survive reload");
            h.assertTrue(NpcSpawnManager.forceNpcToCurrentSchedule(level,npc),"Locate Sam");
            player.setPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(porch.south()));
            var actor=NpcSpawnManager.getTrackedNpc(level,npc);
            var dialogue=NpcDataRegistry.dialogues().get(npc);
            String line=MarriedHomeDialogue.next(player,actor,npc,state,dialogue), next=MarriedHomeDialogue.next(player,actor,npc,state,dialogue);
            h.assertTrue(line!=null && line.startsWith("stardewcraft.married.chore.repaired_fences") && next!=null && next.startsWith("stardewcraft.married.sam.outdoor_"),"Fence dialogue then outdoor: "+line+" "+next);

            // Advance object time to just below one health and test the real upper-cell item interaction.
            var manual=origin.south(6);
            place(h,player,manual,wood);
            int age=(int)Math.ceil((post(farm,manual).getDouble("Lifetime")-.9)*1440);
            farm.markActiveOnDay(today-1); other.markActiveOnDay(today-1);
            FarmDailyProcessHelper.beginDailyProcess(level);
            try {
                clock.setCurrentTime(800);
                FarmFences.passTime(level,age);
                h.assertTrue(condition(level,manual)==RuralFenceBlock.BROKEN && condition(level,manual.above())==RuralFenceBlock.BROKEN,"Repair threshold on both cells");
                var wrong = new ItemStack(hardwood, 2);
                player.setItemInHand(InteractionHand.MAIN_HAND, wrong);
                var hit=new BlockHitResult(Vec3.atCenterOf(manual.above()),Direction.WEST,manual.above(),false);
                PortBlockInteraction.stateUseItemOn(level.getBlockState(manual.above()), wrong,level,player,InteractionHand.MAIN_HAND,hit);
                h.assertTrue(condition(level,manual)==RuralFenceBlock.BROKEN && wrong.getCount()==2,"Hardwood cannot repair a wood fence");
                var held=new ItemStack(wood,2); player.setItemInHand(InteractionHand.MAIN_HAND,held);
                PortBlockInteraction.stateUseItemOn(level.getBlockState(manual.above()), held,level,player,InteractionHand.MAIN_HAND,hit);
                h.assertTrue(condition(level,manual)==0 && held.getCount()==1 && condition(level,foreign)==0,"One matching fence used, neighbor protected");
                clock.setCurrentTime(1080); FarmFences.passTime(level,100000);
                h.assertTrue(level.getBlockState(manual).is(wood),"Expired fence remains at 18:00");
                clock.setCurrentTime(1090); FarmFences.passTime(level,10);
                h.assertTrue(level.getBlockState(manual).isAir() && level.getBlockState(manual.above()).isAir()
                        && level.getBlockState(scenery).is(wood) && condition(level,foreign)==0,"18:10 decay clears both cells only on eligible farm");
                other.setGoldClockState(true,false);
                clock.setCurrentTime(1100); FarmFences.passTime(level,720);
                h.assertTrue(condition(level,foreign)==RuralFenceBlock.WORN,"Disabling the neighbor's clock resumes wear");

                place(h,player,manual,stone);
                int stoneAge=(int)Math.ceil((post(farm,manual).getDouble("Lifetime")-.9)*1440);
                clock.setCurrentTime(810); FarmFences.passTime(level,stoneAge);
                var broken=level.getBlockState(manual);
                h.assertTrue(broken.getValue(RuralFenceBlock.CONDITION)==RuralFenceBlock.BROKEN
                        && broken.getCollisionShape(level,manual).max(Direction.Axis.Y)<1,"Broken stone stump no longer blocks a full block vertically");
                var stoneHeld=new ItemStack(stone,2); player.setItemInHand(InteractionHand.MAIN_HAND,stoneHeld);
                var baseHit=new BlockHitResult(Vec3.atCenterOf(manual),Direction.WEST,manual,false);
                PortBlockInteraction.stateUseItemOn(broken, stoneHeld,level,player,InteractionHand.MAIN_HAND,baseHit);
                h.assertTrue(condition(level,manual)==RuralFenceBlock.FRESH && stoneHeld.getCount()==1
                        && level.getBlockState(manual).getCollisionShape(level,manual).max(Direction.Axis.Y)==1.5,"Stone item restores fence height once");
            } finally { FarmDailyProcessHelper.endDailyProcess(level); }
            StardewCraft.LOGGER.info("[SPOUSE-FENCES] Sam passed: one of two mixed wood/hardwood/stone rows repaired, stone stored and manually repaired, neighbor and decorative fence preserved, 18:00/18:10 decay and clock toggle. {} | {}",line,next);
            h.succeed();
        } finally {
            friends.clearPlayer(player.getUUID()); farms.deleteFarm(farm.getOwnerUUID()); farms.deleteFarm(other.getOwnerUUID());
            clock.setCurrentYear(year); clock.setCurrentSeason(season); clock.setCurrentDay(date); clock.setCurrentTime(time);
            WeatherManager.setWeather(level,weather); WeatherManager.setTomorrowWeather(level,tomorrow);
        }
    }
}
