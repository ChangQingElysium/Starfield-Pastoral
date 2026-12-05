package com.stardew.craft.npc.runtime;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.BedDecorBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmType;
import com.stardew.craft.farm.FarmhouseExteriorGameTests;
import com.stardew.craft.farm.FarmhouseInterior;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.npc.animation.NpcScheduleActivity;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_farmhouse_exterior")
@PrefixGameTestTemplate(false)
public final class SpouseBedGameTests {
    private record Style(BedDecorBlock bed, int widthOffset, int row) {}

    @GameTest(batch="spouse_bed_schedule",templateNamespace="stardewcraft_farmhouse_exterior",template="empty",timeoutTicks=600)
    public static void marriedSpousesUseActualDoubleBeds(GameTestHelper h) {
        var level=h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var registry=FarmInstanceRegistry.get(level.getServer());
        var owner=UUID.randomUUID();
        var resident=UUID.randomUUID();
        var farm=registry.createFarm(owner,"SpouseBed","Juniper",FarmType.STANDARD);
        var friends=NpcFriendshipDataManager.get(level);
        try {
            FarmhouseExteriorGameTests.furnishedLegacyCabin(h,level,farm,resident);
            var home=SpouseResidence.ofResident(level,farm,resident);
            var stock=home.position(20,1,2);
            var moved=home.position(24,1,4);
            h.assertTrue(FarmhouseInterior.bedAt(level,home).block().equals(stock),"Original bed in the furnished home");
            level.destroyBlock(stock,false);
            var ordinary=(BedDecorBlock)ModBlocks.BED_2.get();
            var tropical=(BedDecorBlock)GingerIslandBlocks.get("ginger_tropical_bed");
            var styles=List.of(new Style(ordinary,-1,1),new Style(tropical,1,2),
                    new Style(ModBlocks.EXOTIC_DOUBLE_BED.get(),2,2),new Style(ModBlocks.BLUE_PINSTRIPE_DOUBLE_BED.get(),2,2),
                    new Style(ModBlocks.DELUXE_RED_DOUBLE_BED.get(),2,2));
            for (var style : styles) for (var facing : Direction.Plane.HORIZONTAL) {
                install(h,level,moved,style.bed(),facing);
                var support=FarmhouseInterior.bedAt(level,home);
                var across=style.widthOffset()<0 ? facing.getCounterClockWise() : facing.getClockWise();
                var first=moved.relative(facing.getOpposite(),style.row());
                var second=first.relative(across,Math.abs(style.widthOffset()));
                var body=second.relative(facing);
                h.assertTrue(support!=null && support.block().equals(moved)
                        && support.origin().equals(net.minecraft.world.phys.Vec3.atBottomCenterOf(body).add(0,style.bed().sleepYOffset()-BedDecorBlock.SLEEP_Y_OFFSET,0))
                        && support.approach().equals(net.minecraft.world.phys.Vec3.atBottomCenterOf(body.relative(across))),"Spouse anchor: "+style+" "+facing);
                h.assertTrue(style.bed().sleepAnchor(level,moved,level.getBlockState(moved)).equals(first)
                        && style.bed().sleepAnchor(level,second,level.getBlockState(second)).equals(second),"Player can select either pillow");
                var area=NpcSupportTarget.occupiedArea(support,FarmhouseInterior.BED);
                h.assertTrue(area.contains(second.getCenter()) && !area.contains(first.getCenter()),"Only spouse lane is reserved");
                level.destroyBlock(moved,false);
            }
            install(h,level,moved,ModBlocks.BLUE_PINSTRIPE_DOUBLE_BED.get(),Direction.NORTH);
            install(h,level,stock,ordinary,Direction.SOUTH);
            h.assertTrue(FarmhouseInterior.bedAt(level,home).block().equals(moved),"First placed adult bed precedes later bed at stock coordinates");
            for (var id : List.of("abigail","alex","elliott","emily","haley","harvey","leah","maru","penny","sam","sebastian","shane")) {
                friends.getOrCreate(resident,id).addPoints(3500,3749);
                h.assertTrue(friends.engage(resident,id,1,farm.getInstanceId()) && friends.finishWedding(resident,1),"Marriage fixture "+id);
                verifySleep(h,level,id,moved);
                friends.clearPlayer(resident);
            }
            level.destroyBlock(moved,false);
            h.assertTrue(FarmhouseInterior.bedAt(level,home).block().equals(stock),"Next bed after removal");
            level.destroyBlock(stock,false);
            install(h,level,moved,ModBlocks.BLUE_PINSTRIPE_BED.get(),Direction.NORTH);
            h.assertTrue(FarmhouseInterior.bedAt(level,home)==null && !FarmhouseInterior.hasResidentSpouseBed(level,home,false)
                    && FarmhouseInterior.hasResidentSpouseBed(level,home,true),"Adult single is only eligible for pending roommate");
            h.assertTrue(FarmhouseInterior.targetAt(level,home,FarmhouseInterior.BED)!=null,"No-bed night still has a standing destination");
            StardewCraft.LOGGER.info("[SPOUSE-BEDS] Passed 5 beds x 4 rotations, 12 spouses entering sleep, placement order, removal, separate pillow lanes, single-bed and missing-bed branches.");
        } finally {
            friends.clearPlayer(resident);
            registry.deleteFarm(owner);
        }
        h.succeed();
    }

    private static void install(GameTestHelper h,ServerLevel level,BlockPos root,BedDecorBlock bed,Direction facing) {
        var state=bed.defaultBlockState().setValue(BedDecorBlock.FACING,facing);
        level.setBlock(root,state,2);
        h.assertTrue(bed.placeExtensions(level,root,state),"Place full bed "+bed+" at "+root);
    }

    private static void verifySleep(GameTestHelper h,ServerLevel level,String id,BlockPos expected) {
        var actor=new StardewNpcEntity(ModEntities.STARDEW_NPC.get(),level);
        actor.setNpcId(id);
        var support=NpcSupportTarget.resolve(level,FarmhouseInterior.BED,id);
        h.assertTrue(support!=null && expected.equals(support.block()),"Resident bed for "+id);
        actor.setPos(support.approach());
        actor.setYRot(support.approachYaw());
        actor.setOnGround(true);
        var runtime=NpcRuntimeDataManager.get(level);
        var state=new NpcRuntimeState(id);
        state.setActiveScheduleKey(FarmhouseCommute.HOME);
        state.setLocationName("farmhouse");
        state.setNamedPointId(FarmhouseInterior.BED);
        state.setRouteBehaviorToken(id+"_sleep");
        var previous=runtime.states().put(id,state);
        var activity=new NpcScheduleActivity(actor);
        try {
            for (int i=0;i<12 && actor.getScheduleActivityEvent().isEmpty();i++) activity.tick();
            var event=actor.getScheduleActivityEvent();
            h.assertTrue("bed".equals(event.getString("support")) && expected.asLong()==event.getLong("block")
                    && new Vec3(event.getDouble("x"),event.getDouble("y"),event.getDouble("z")).equals(support.origin()),
                    id+" starts their own sleep clip at the bed");
            var entry=new Vec3(event.getDouble("approachX"),event.getDouble("approachY"),event.getDouble("approachZ"))
                    .scale(1.0/16).yRot((float)Math.toRadians(180-support.yaw())).add(support.origin());
            h.assertTrue(entry.distanceToSqr(actor.position())<1e-8,id+" enters from the actual bedside");
        } finally {
            activity.cancel();
            if (previous==null) runtime.states().remove(id); else runtime.states().put(id,previous);
        }
    }
}
