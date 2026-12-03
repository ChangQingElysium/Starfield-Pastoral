package com.stardew.craft.gametest;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.aquarium.*;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.communitycenter.block.*;
import com.stardew.craft.fishpond.service.FishPondQualifiedItemService;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.menu.*;
import net.minecraft.core.*;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.gametest.*;
import java.util.*;

@GameTestHolder("stardewcraft_cc_tank")
@PrefixGameTestTemplate(false)
public final class CommunityFishTankGameTests {
    private static CommunityFishTankBlock block() { return ModBlocks.COMMUNITY_FISH_TANK.get(); }
    private static ItemStack fish(String id) { return FishPondQualifiedItemService.createItemStack("(O)"+id,1); }
    private static BlockPos prepare(GameTestHelper h) {
        for (int x=1;x<22;x++) for (int z=1;z<22;z++) for (int y=0;y<4;y++)
            h.getLevel().setBlock(h.absolutePos(new BlockPos(x,y,z)),y==0?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState(),3);
        var pos=h.absolutePos(new BlockPos(9,1,9));
        drops(h,pos).forEach(ItemEntity::discard);return pos;
    }
    private static Player player(GameTestHelper h,BlockPos pos,Direction facing,ItemStack stack) {
        var p=PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);p.setPos(Vec3.atCenterOf(pos.relative(facing,3)));
        p.setYRot(facing.getOpposite().toYRot());p.setItemInHand(InteractionHand.MAIN_HAND,stack);return p;
    }
    private static BlockPlaceContext context(Player p,BlockPos pos) {
        return new BlockPlaceContext(new UseOnContext(p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atBottomCenterOf(pos),Direction.UP,pos.below(),false)));
    }
    private static CommunityFishTankBlockEntity place(GameTestHelper h,BlockPos pos,Direction facing,ItemStack stack) {
        var p=player(h,pos,facing,stack);
        h.assertTrue(((BlockItem)stack.getItem()).place(context(p,pos)).consumesAction(),"Tank placement failed "+facing);
        return (CommunityFishTankBlockEntity)h.getLevel().getBlockEntity(pos);
    }
    private static List<ItemEntity> drops(GameTestHelper h,BlockPos pos) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(9),e->e.getItem().is(ModItems.COMMUNITY_FISH_TANK.get()));
    }
    private static void whole(GameTestHelper h,BlockPos pos,Direction facing) {
        int be=0;
        for(int i=0;i<24;i++) {
            var cell=pos.offset(CommunityFishTankBlock.rotateOffset(CommunityFishTankBlock.localOffset(i),facing));var s=h.getLevel().getBlockState(cell);
            h.assertTrue(s.is(block())&&s.getValue(CommunityFishTankBlock.CELL)==i,"Missing/wrong cell "+i);
            h.assertTrue(pos.equals(block().findMainPos(h.getLevel(),cell,s)),"Cell resolves to wrong root");
            var box=s.getCollisionShape(h.getLevel(),cell).bounds();
            h.assertTrue(box.minX>=0&&box.maxX<=1&&box.minY>=0&&box.maxY<=1&&box.minZ>=0&&box.maxZ<=1,"Collision spills out of cell");
            if(h.getLevel().getBlockEntity(cell)!=null)be++;
        }
        h.assertTrue(be==1,"Expected one authoritative inventory");
    }
    @GameTest(templateNamespace="stardewcraft_cc_tank",template="ring_utilities",timeoutTicks=100)
    public static void allTwentyFourPartsAtFourFacingsPackExactlyOnce(GameTestHelper h) {
        for(var facing:Direction.Plane.HORIZONTAL)for(int part=0;part<24;part++) {
            var pos=prepare(h);var tank=place(h,pos,facing,new ItemStack(ModItems.COMMUNITY_FISH_TANK.get()));whole(h,pos,facing);
            var catchItem=fish("143");PortItemData.set(catchItem, DataComponents.CUSTOM_NAME,Component.literal("My catfish"));
            com.stardew.craft.item.quality.QualityHelper.setQuality(catchItem,3);tank.insert(catchItem);tank.insert(fish("721"));tank.insert(fish("152"));
            var seed=tank.layoutSeed();
            var broken=pos.offset(CommunityFishTankBlock.rotateOffset(CommunityFishTankBlock.localOffset(part),facing));
            var p=player(h,pos,facing,ItemStack.EMPTY);
            var state=h.getLevel().getBlockState(broken);state.getBlock().playerWillDestroy(h.getLevel(),broken,state,p);h.getLevel().destroyBlock(broken,true);
            var drops=drops(h,pos);h.assertTrue(drops.size()==1&&com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount()==1,"Packed drop duplicated/lost "+facing+" "+part);
            for(var cell:block().placementPositions(pos,facing))h.assertTrue(h.getLevel().getBlockState(cell).isAir(),"Orphan part");
            var packed=com.stardew.craft.port.PortJava.getFirst(drops).getItem().copy();com.stardew.craft.port.PortJava.getFirst(drops).discard();var restored=place(h,pos,facing,packed);
            h.assertTrue(ItemStack.matches(restored.getItem(0),catchItem)&&restored.getItem(5).is(fish("721").getItem())&&restored.getItem(15).is(fish("152").getItem()),"Contents or item properties lost");
            h.assertTrue(restored.layoutSeed()==seed,"Layout seed lost");restored.clearContent();restored.discardEmptyOnRemoval=true;h.getLevel().removeBlock(pos,false);
        }
        h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_tank",template="ring_utilities")
    public static void fiveSwimmersFiveGroundCreaturesAndRestrictedRuins(GameTestHelper h) {
        var pos=prepare(h);var tank=place(h,pos,Direction.NORTH,new ItemStack(ModItems.COMMUNITY_FISH_TANK.get()));
        for(int i=0;i<5;i++)h.assertTrue(tank.insert(fish("145"))==i,"Wrong swimmer slot");
        for(int i=0;i<5;i++)h.assertTrue(tank.insert(fish("721"))==5+i,"Wrong ground slot");
        h.assertTrue(tank.insert(fish("145"))<0&&tank.insert(fish("721"))<0,"Sixth creature accepted");
        tank.setItem(0,new ItemStack(Items.DIAMOND));h.assertTrue(tank.getItem(0).is(fish("145").getItem()),"Direct invalid insertion overwrote fish");
        var p=player(h,pos,Direction.NORTH,ItemStack.EMPTY);p.getInventory().setItem(9,fish("143").copyWithCount(20));
        var menu=new AquariumMenu(ModMenuTypes.COMMUNITY_AQUARIUM.get(),1,p.getInventory(),tank);
        for(int i=0;i<5;i++)menu.quickMoveStack(p,i);
        h.assertTrue(tank.getItem(0).isEmpty(),"Withdrawal failed");
        for(var cell:block().placementPositions(pos,Direction.NORTH))h.getLevel().setBlock(cell,h.getLevel().getBlockState(cell).setValue(CommunityFishTankBlock.REPAIRED,false),3);
        h.assertTrue(tank.insert(fish("143"))<0,"Dry tank accepted fish");menu.quickMoveStack(p,29);
        h.assertTrue(tank.getItem(0).isEmpty()&&p.getInventory().getItem(9).getCount()==20,"Shift inserted into dry tank");
        var saved=tank.saveWithoutMetadata();var mirror=new CommunityFishTankBlockEntity(pos,tank.getBlockState());mirror.load(saved);
        h.assertTrue(mirror.getItem(5).is(fish("721").getItem()),"Ruined load lost existing contents");
        menu.quickMoveStack(p,5);h.assertTrue(tank.getItem(5).isEmpty(),"Dry tank prevents recovery");
        h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_tank",template="ring_utilities")
    public static void obstaclesFluidsAndUnsupportedFloorRejectWithoutConsuming(GameTestHelper h) {
        for(var facing:Direction.Plane.HORIZONTAL)for(int kind=0;kind<3;kind++) {
            var pos=prepare(h);var target=pos.offset(CommunityFishTankBlock.rotateOffset(new BlockPos(5,0,1),facing));
            if(kind==0)h.getLevel().setBlock(target.above(),Blocks.CHEST.defaultBlockState(),3);
            else if(kind==1)h.getLevel().setBlock(target,Blocks.WATER.defaultBlockState(),3);
            else h.getLevel().setBlock(target.below(),Blocks.AIR.defaultBlockState(),3);
            var stack=new ItemStack(ModItems.COMMUNITY_FISH_TANK.get());var p=player(h,pos,facing,stack);
            h.assertTrue(block().getStateForPlacement(context(p,pos))==null,"Ignored obstacle/fluid/support "+kind);
            h.assertTrue(!((BlockItem)stack.getItem()).place(context(p,pos)).consumesAction()&&stack.getCount()==1,"Failed placement consumed item");
            h.assertTrue(h.getLevel().getBlockState(pos).isAir(),"Failed placement left root");
        }h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_tank",template="ring_utilities")
    public static void adjacentTankSurvivesOtherTankAndSupportRemoval(GameTestHelper h) {
        var pos=prepare(h);var neighbor=pos.offset(6,0,0);
        var left=place(h,pos,Direction.NORTH,new ItemStack(ModItems.COMMUNITY_FISH_TANK.get()));
        var right=place(h,neighbor,Direction.NORTH,new ItemStack(ModItems.COMMUNITY_FISH_TANK.get()));left.insert(fish("143"));right.insert(fish("145"));
        h.getLevel().destroyBlock(pos.offset(5,1,1),true);whole(h,neighbor,Direction.NORTH);
        h.assertTrue(right.getItem(0).is(fish("145").getItem()),"Neighbor contents changed");
        drops(h,pos).forEach(ItemEntity::discard);
        h.getLevel().destroyBlock(neighbor.offset(5,-1,1),true);
        h.assertTrue(drops(h,neighbor).size()==1,"Support loss did not pack exactly once");
        for(var cell:block().placementPositions(neighbor,Direction.NORTH))h.assertTrue(h.getLevel().getBlockState(cell).isAir(),"Support loss left fragments");h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_tank",template="ring_utilities",timeoutTicks=80)
    public static void waterAndExplosionPreservePackedContents(GameTestHelper h) {
        var pos=prepare(h);var tank=place(h,pos,Direction.NORTH,new ItemStack(ModItems.COMMUNITY_FISH_TANK.get()));tank.insert(fish("143"));
        h.getLevel().setBlock(pos.north(),Blocks.WATER.defaultBlockState(),3);h.getLevel().scheduleTick(pos.north(),net.minecraft.world.level.material.Fluids.WATER,1);
        h.runAfterDelay(25,()->{
            whole(h,pos,Direction.NORTH);h.assertTrue(tank.getItem(0).is(fish("143").getItem()),"Water removed contents");
            h.getLevel().explode(null,pos.getX()+3,pos.getY()+1,pos.getZ()+1,5,Level.ExplosionInteraction.TNT);
            h.assertTrue(drops(h,pos).size()==1,"Explosion duplicated/lost packed tank");
            var mirror=new CommunityFishTankBlockEntity(pos,block().defaultBlockState());
            mirror.load(PortItemData.get(com.stardew.craft.port.PortJava.getFirst(drops(h,pos)).getItem(), DataComponents.BLOCK_ENTITY_DATA).copyTag());
            h.assertTrue(mirror.getItem(0).is(fish("143").getItem()),"Explosion lost fish");h.succeed();
        });
    }
    @GameTest(templateNamespace="stardewcraft_cc_tank",template="ring_utilities")
    public static void creativeEmptyRemovalDropsNothingButFilledRemovalPreservesFish(GameTestHelper h) {
        for(boolean filled:new boolean[]{false,true}) {
            var pos=prepare(h);var tank=place(h,pos,Direction.NORTH,new ItemStack(ModItems.COMMUNITY_FISH_TANK.get()));if(filled)tank.insert(fish("143"));
            var p=PortGameTests.makeMockPlayer(h, GameType.CREATIVE);GameType.CREATIVE.updatePlayerAbilities(p.getAbilities());var target=pos.offset(5,1,1);var state=h.getLevel().getBlockState(target);
            state.getBlock().playerWillDestroy(h.getLevel(),target,state,p);h.getLevel().destroyBlock(target,false);
            h.assertTrue(drops(h,pos).size()==(filled?1:0),"Creative contents lost or empty drop created");
        }h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_tank",template="ring_utilities")
    public static void liveMotionClearsGlassRocksAndPlants(GameTestHelper h) {
        for(int slot=0;slot<10;slot++)for(int tick=0;tick<12000;tick+=11)for(int variant=0;variant<2;variant++) {
            double w=slot<5?12:5,ht=slot<5?6:4,d=slot<5?4:5;
            var p=CommunityAquariumMotion.sample(variant==1?"frog":"fish",slot,237,tick/20.0,w,ht,d);
            double a=Math.toRadians(p.yaw()),hx=(Math.abs(Math.cos(a))*w+Math.abs(Math.sin(a))*d)/2,hz=(Math.abs(Math.sin(a))*w+Math.abs(Math.cos(a))*d)/2;
            h.assertTrue(CommunityAquariumMotion.clear(new AABB(p.x()-hx,p.y()-ht/2,p.z()-hz,p.x()+hx,p.y()+ht/2,p.z()+hz)),"Fish clips fixed interior: slot="+slot+" t="+tick);
        }h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_tank",template="ring_utilities")
    public static void progressBelongsToTheAllocatedCenterAndNeverAnotherDimension(GameTestHelper h) {
        var level=h.getLevel(); // Isolated GameTest server deliberately loads only vanilla dimensions.
        var original=com.stardew.craft.interior.PlayerInteriorAllocator.get(level);
        var storage=level.getServer().overworld().getDataStorage();
        var tag=new net.minecraft.nbt.CompoundTag();var entries=new net.minecraft.nbt.ListTag();
        UUID a=UUID.randomUUID(),b=UUID.randomUUID();int index=0;
        for(UUID owner:List.of(a,b)) { var e=new net.minecraft.nbt.CompoundTag();e.putUUID("uuid",owner);e.putInt("index",index++);e.putBoolean("ccPlaced",true);entries.add(e); }
        tag.put("players",entries);tag.putInt("nextIndex",2);
        var allocator=com.stardew.craft.interior.PlayerInteriorAllocator.load(tag,level.registryAccess());
        var data=com.stardew.craft.communitycenter.state.CommunityCenterSavedData.get(level);data.markAreaComplete(a,2);
        storage.set("stardew_player_interior_alloc",allocator);
        try {
            var pa=allocator.getCCOrigin(a).offset(4,1,4);var pb=allocator.getCCOrigin(b).offset(4,1,4);
            h.assertTrue(CommunityFishTankBlock.repairedForOwner(level,allocator.findCCOwner(pa)),"Completed tank area not repaired");
            h.assertTrue(!CommunityFishTankBlock.repairedForOwner(level,allocator.findCCOwner(pb)),"Another owner's progress repaired this tank");
            h.assertTrue(CommunityFishTankBlock.repairedAt(h.getLevel(),pb),"Owner lookup leaked into ordinary world");
            h.assertTrue(CommunityFishTankBlock.repairedForOwner(level,allocator.findCCOwner(pa.above(40))),"Room ownership leaked above interior");
        } finally { storage.set("stardew_player_interior_alloc",original); }
        h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_tank",template="ring_utilities")
    public static void sharedMenuCapacityHatsAndLastRemovalSnapshots(GameTestHelper h) {
        var pos=prepare(h);var tank=place(h,pos,Direction.NORTH,new ItemStack(ModItems.COMMUNITY_FISH_TANK.get()));
        var p=player(h,pos,Direction.NORTH,ItemStack.EMPTY);var stack=fish("143").copyWithCount(20);PortItemData.set(stack, DataComponents.CUSTOM_NAME,Component.literal("Tagged"));p.getInventory().setItem(9,stack);
        var a=new AquariumMenu(ModMenuTypes.COMMUNITY_AQUARIUM.get(),1,p.getInventory(),tank);var b=new AquariumMenu(ModMenuTypes.COMMUNITY_AQUARIUM.get(),2,p.getInventory(),tank);
        for(int i=0;i<8;i++)(i%2==0?a:b).quickMoveStack(p,29);
        h.assertTrue(p.getInventory().getItem(9).getCount()==15,"Shared viewers overfilled or consumed fish");
        for(int i=0;i<5;i++)h.assertTrue(tank.getItem(i).getHoverName().getString().equals("Tagged"),"Menu lost custom data");
        var hat=net.minecraft.core.registries.BuiltInRegistries.ITEM.stream().filter(item->item instanceof com.stardew.craft.item.cosmetic.StardewHatItem).findFirst().orElseThrow();
        h.assertTrue(tank.insert(new ItemStack(hat))<0,"Hat accepted without wearer");
        for(int i=0;i<5;i++){h.assertTrue(tank.insert(fish("397"))==5+i,"Wrong urchin slot");h.assertTrue(tank.insert(new ItemStack(hat))==10+i,"Wrong hat slot");}
        var mirror=new CommunityFishTankBlockEntity(pos,tank.getBlockState());
        for(int i=0;i<15;i++) { tank.removeItem(i,1);mirror.onDataPacket(null,tank.getUpdatePacket()); }
        h.assertTrue(tank.isEmpty()&&mirror.isEmpty(),"Last removal left ghost fish or hats");h.succeed();
    }
}
