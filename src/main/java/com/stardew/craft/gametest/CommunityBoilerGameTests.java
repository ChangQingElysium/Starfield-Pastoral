package com.stardew.craft.gametest;

import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.communitycenter.block.*;
import com.stardew.craft.communitycenter.block.CommunityBoilerBlock.Phase;
import com.stardew.craft.item.ModItems;
import net.minecraft.core.*;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import com.stardew.craft.port.PortBlockInteraction;
import net.minecraft.world.phys.*;
import net.minecraftforge.gametest.*;
import java.util.*;

@GameTestHolder("stardewcraft_cc_boiler")
@PrefixGameTestTemplate(false)
public final class CommunityBoilerGameTests {
    private static CommunityBoilerBlock block(){return (CommunityBoilerBlock)ModBlocks.BOILER_DECOR.get();}
    private static BlockPos prepare(GameTestHelper h) {
        for(int x=1;x<17;x++)for(int z=1;z<17;z++)for(int y=0;y<6;y++)h.getLevel().setBlock(h.absolutePos(new BlockPos(x,y,z)),y==0?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState(),3);
        var pos=h.absolutePos(new BlockPos(8,1,8));drops(h,pos).forEach(ItemEntity::discard);return pos;
    }
    private static Player player(GameTestHelper h,BlockPos pos,Direction facing,ItemStack stack) {
        var p=PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);p.setPos(Vec3.atCenterOf(pos.relative(facing,4)));p.setYRot(facing.getOpposite().toYRot());p.setItemInHand(InteractionHand.MAIN_HAND,stack);return p;
    }
    private static BlockPlaceContext context(Player p,BlockPos pos){return new BlockPlaceContext(new UseOnContext(p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atBottomCenterOf(pos),Direction.UP,pos.below(),false)));}
    private static void place(GameTestHelper h,BlockPos pos,Direction facing,ItemStack stack) {
        var p=player(h,pos,facing,stack);h.assertTrue(((BlockItem)stack.getItem()).place(context(p,pos)).consumesAction(),"Boiler placement failed");
    }
    private static List<ItemEntity> drops(GameTestHelper h,BlockPos pos){return h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(8),e->e.getItem().is(ModItems.BOILER_DECOR.get()));}
    private static void whole(GameTestHelper h,BlockPos pos,Direction facing,Phase phase) {
        int entities=0;
        for(int i=0;i<12;i++) {
            var cell=pos.offset(CommunityBoilerBlock.rotateOffset(CommunityBoilerBlock.localOffset(i),facing));var state=h.getLevel().getBlockState(cell);
            h.assertTrue(state.is(block())&&!state.getValue(CommunityBoilerBlock.LEGACY)&&state.getValue(CommunityBoilerBlock.CELL)==i&&state.getValue(CommunityBoilerBlock.PHASE)==phase,"Wrong boiler part "+i);
            h.assertTrue(pos.equals(block().findMainPos(h.getLevel(),cell,state)),"Wrong owner");
            var shape=state.getCollisionShape(h.getLevel(),cell).bounds();h.assertTrue(shape.minX>=0&&shape.maxX<=1&&shape.minY>=0&&shape.maxY<=1&&shape.minZ>=0&&shape.maxZ<=1,"Collision exceeds one cell");
            h.assertTrue(state.getLightEmission(h.getLevel(),cell)==(phase==Phase.RUNNING&&i<2?12:0),"Incorrect light source");
            if(h.getLevel().getBlockEntity(cell)!=null)entities++;
        }h.assertTrue(entities==1,"Missing/duplicate boiler entity");
    }
    @GameTest(templateNamespace="stardewcraft_cc_boiler",template="ring_utilities")
    public static void allFacingsPartsAndPhasesDropOneCanonicalItem(GameTestHelper h) {
        for(var facing:Direction.Plane.HORIZONTAL)for(var phase:Phase.values())for(int i=0;i<12;i++) {
            var pos=prepare(h);place(h,pos,facing,new ItemStack(ModItems.BOILER_DECOR.get()));block().setPhase(h.getLevel(),pos,h.getLevel().getBlockState(pos),phase);whole(h,pos,facing,phase);
            var cell=pos.offset(CommunityBoilerBlock.rotateOffset(CommunityBoilerBlock.localOffset(i),facing));var p=player(h,pos,facing,ItemStack.EMPTY);var state=h.getLevel().getBlockState(cell);
            state.getBlock().playerWillDestroy(h.getLevel(),cell,state,p);h.getLevel().destroyBlock(cell,true);
            var drops=drops(h,pos);h.assertTrue(drops.size()==1&&com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount()==1,"Wrong drop count");
            var packed=com.stardew.craft.port.PortJava.getFirst(drops).getItem().copy();com.stardew.craft.port.PortJava.getFirst(drops).discard();for(var c:block().placementPositions(pos,facing))h.assertTrue(h.getLevel().getBlockState(c).isAir(),"Orphan boiler part");
            place(h,pos,facing,packed);whole(h,pos,facing,phase==Phase.BROKEN?Phase.BROKEN:Phase.REPAIRED);
            h.getLevel().removeBlock(pos,false);
        }h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_boiler",template="ring_utilities")
    public static void realClickTogglesFireAndConditionWithoutUnlockingMinecarts(GameTestHelper h) {
        var pos=prepare(h);place(h,pos,Direction.NORTH,new ItemStack(ModItems.BOILER_DECOR.get()));var p=player(h,pos,Direction.NORTH,ItemStack.EMPTY);
        var cell=pos.offset(1,1,1);var hit=new BlockHitResult(Vec3.atCenterOf(cell),Direction.NORTH,cell,false);
        PortBlockInteraction.stateUseWithoutItem(h.getLevel().getBlockState(cell), h.getLevel(),p,hit);whole(h,pos,Direction.NORTH,Phase.RUNNING);
        PortBlockInteraction.stateUseWithoutItem(h.getLevel().getBlockState(cell), h.getLevel(),p,hit);whole(h,pos,Direction.NORTH,Phase.REPAIRED);
        p.setShiftKeyDown(true);PortBlockInteraction.stateUseWithoutItem(h.getLevel().getBlockState(cell), h.getLevel(),p,hit);whole(h,pos,Direction.NORTH,Phase.BROKEN);
        p.setShiftKeyDown(false);PortBlockInteraction.stateUseWithoutItem(h.getLevel().getBlockState(cell), h.getLevel(),p,hit);whole(h,pos,Direction.NORTH,Phase.BROKEN);
        h.assertTrue(!com.stardew.craft.communitycenter.state.CommunityCenterSavedData.get(h.getLevel()).isAreaComplete(p.getUUID(),3),"Furniture click completed bundle area");h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_boiler",template="ring_utilities")
    public static void legacyInventoryPlacesCanonicalBrokenVariant(GameTestHelper h) {
        var pos=prepare(h);place(h,pos,Direction.EAST,new ItemStack(ModItems.BROKEN_BOILER.get()));whole(h,pos,Direction.EAST,Phase.BROKEN);
        h.assertTrue(com.stardew.craft.item.catalog.StardewItemCatalog.visibleItems().contains(ModItems.BOILER_DECOR.get())&&!com.stardew.craft.item.catalog.StardewItemCatalog.visibleItems().contains(ModItems.BROKEN_BOILER.get()),"Duplicate legacy item remains in catalogue");h.succeed();
    }
    private static BlockPos old(GameTestHelper h,BlockPos target,CommunityBoilerBlock old,Direction facing,BlockPos omitted) {
        var root=target.above();var main=old.defaultBlockState().setValue(CommunityBoilerBlock.FACING,facing);h.getLevel().setBlock(root,main,2|16);
        for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++) {
            var cell=root.offset(CommunityBoilerBlock.rotateOffset(new BlockPos(x,y,z),facing));if(cell.equals(root)||cell.equals(omitted))continue;
            h.getLevel().setBlock(cell,main.setValue(CommunityBoilerBlock.PART,CommunityBoilerBlock.Part.EXTENSION),2|16);
        }return root;
    }
    @GameTest(templateNamespace="stardewcraft_cc_boiler",template="ring_utilities")
    public static void legacyMigrationBothIdsAllFacingsAndMissingBlockEntity(GameTestHelper h) {
        for(var oldBlock:List.of(block(),(CommunityBoilerBlock)ModBlocks.BROKEN_BOILER.get()))for(var facing:Direction.Plane.HORIZONTAL) {
            var target=prepare(h);var root=old(h,target,oldBlock,facing,null);h.getLevel().removeBlockEntity(root);
            CommunityBoilerMigration.loaded(new net.minecraftforge.event.level.ChunkEvent.Load(h.getLevel().getChunkAt(root),false));
            h.assertTrue(h.getLevel().getBlockEntity(root) instanceof CommunityBoilerBlockEntity,"Old chunk did not create required BE");
            h.assertTrue(oldBlock.upgradeLegacy(h.getLevel(),root,h.getLevel().getBlockState(root)),"Safe legacy migration failed");
            whole(h,target,facing,oldBlock==block()?Phase.REPAIRED:Phase.BROKEN);
            var wanted=block().placementPositions(target,facing);
            for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++) {var c=root.offset(CommunityBoilerBlock.rotateOffset(new BlockPos(x,y,z),facing));if(!wanted.contains(c))h.assertTrue(h.getLevel().getBlockState(c).isAir(),"Old footprint fragment");}
            h.assertTrue(drops(h,target).isEmpty(),"Migration created items");h.getLevel().removeBlock(target,false);
        }h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_boiler",template="ring_utilities")
    public static void legacyMigrationPreservesConflictingContainerAndRetries(GameTestHelper h) {
        var target=prepare(h);var obstacle=target.offset(1,1,1);var root=old(h,target,block(),Direction.NORTH,obstacle);
        h.getLevel().setBlock(obstacle,Blocks.CHEST.defaultBlockState(),2|16);
        var chest=(net.minecraft.world.level.block.entity.ChestBlockEntity)h.getLevel().getBlockEntity(obstacle);chest.setItem(0,new ItemStack(Items.DIAMOND,7));
        h.assertTrue(!block().upgradeLegacy(h.getLevel(),root,h.getLevel().getBlockState(root)),"Migration overwrote a container");
        h.assertTrue(chest.getItem(0).getCount()==7&&h.getLevel().getBlockState(root).getValue(CommunityBoilerBlock.LEGACY),"Conflict damaged old layout or contents");
        chest.clearContent();h.getLevel().setBlock(obstacle,Blocks.AIR.defaultBlockState(),2|16);
        h.assertTrue(block().upgradeLegacy(h.getLevel(),root,h.getLevel().getBlockState(root)),"Migration did not retry after space cleared");whole(h,target,Direction.NORTH,Phase.REPAIRED);h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_boiler",template="ring_utilities")
    public static void placementSupportAndNeighborIsolation(GameTestHelper h) {
        for(int obstacle=0;obstacle<3;obstacle++) {
            var pos=prepare(h);var bad=obstacle==0?pos.above(2):obstacle==1?pos.offset(1,0,1):pos.offset(1,-1,1);
            h.getLevel().setBlock(bad,obstacle==0?Blocks.STONE.defaultBlockState():obstacle==1?Blocks.WATER.defaultBlockState():Blocks.AIR.defaultBlockState(),3);
            var stack=new ItemStack(ModItems.BOILER_DECOR.get());var p=player(h,pos,Direction.NORTH,stack);
            h.assertTrue(!((BlockItem)stack.getItem()).place(context(p,pos)).consumesAction()&&stack.getCount()==1,"Invalid placement consumed item");
        }
        var pos=prepare(h);var next=pos.east(2);place(h,pos,Direction.NORTH,new ItemStack(ModItems.BOILER_DECOR.get()));place(h,next,Direction.NORTH,new ItemStack(ModItems.BOILER_DECOR.get()));
        h.getLevel().destroyBlock(pos.offset(1,2,1),true);whole(h,next,Direction.NORTH,Phase.REPAIRED);drops(h,pos).forEach(ItemEntity::discard);
        h.getLevel().destroyBlock(next.offset(1,-1,1),true);h.assertTrue(drops(h,next).size()==1,"Support loss duplicated/lost boiler");h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_boiler",template="ring_utilities",timeoutTicks=80)
    public static void flowingWaterAndExplosionKeepSingleDrop(GameTestHelper h) {
        var pos=prepare(h);place(h,pos,Direction.NORTH,new ItemStack(ModItems.BOILER_DECOR.get()));block().setPhase(h.getLevel(),pos,h.getLevel().getBlockState(pos),Phase.RUNNING);
        h.getLevel().setBlock(pos.north(),Blocks.WATER.defaultBlockState(),3);h.getLevel().scheduleTick(pos.north(),net.minecraft.world.level.material.Fluids.WATER,1);
        h.runAfterDelay(25,()->{whole(h,pos,Direction.NORTH,Phase.RUNNING);h.getLevel().explode(null,pos.getX()+1,pos.getY()+1,pos.getZ()+1,5,Level.ExplosionInteraction.TNT);h.assertTrue(drops(h,pos).size()==1,"Explosion duplicated/lost boiler");h.succeed();});
    }
    @GameTest(templateNamespace="stardewcraft_cc_boiler",template="ring_utilities")
    public static void ownerProgressAndCreativeBreak(GameTestHelper h) {
        UUID a=UUID.randomUUID(),b=UUID.randomUUID();var data=com.stardew.craft.communitycenter.state.CommunityCenterSavedData.get(h.getLevel());data.markAreaComplete(a,3);
        h.assertTrue(CommunityBoilerBlock.phaseForOwner(h.getLevel(),a,Phase.BROKEN)==Phase.RUNNING&&CommunityBoilerBlock.phaseForOwner(h.getLevel(),b,Phase.RUNNING)==Phase.BROKEN,"Repair progression leaked across owners");
        h.assertTrue(CommunityBoilerBlock.phaseForOwner(h.getLevel(),a,Phase.REPAIRED)==Phase.REPAIRED,"Progress refresh relit a manually extinguished boiler");
        var pos=prepare(h);place(h,pos,Direction.NORTH,new ItemStack(ModItems.BOILER_DECOR.get()));var p=PortGameTests.makeMockPlayer(h, GameType.CREATIVE);GameType.CREATIVE.updatePlayerAbilities(p.getAbilities());var cell=pos.above(2);var state=h.getLevel().getBlockState(cell);
        state.getBlock().playerWillDestroy(h.getLevel(),cell,state,p);h.getLevel().destroyBlock(cell,false);h.assertTrue(drops(h,pos).isEmpty(),"Creative break dropped furniture");h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_boiler",template="ring_utilities")
    public static void ambiguousLegacyCellsAreNotClaimedOrErased(GameTestHelper h) {
        var target=prepare(h);var first=old(h,target,block(),Direction.NORTH,null);var second=old(h,target.east(2),block(),Direction.NORTH,null);
        var before=new java.util.LinkedHashMap<BlockPos,BlockState>();
        for(var cell:BlockPos.betweenClosed(first.offset(-1,-1,-1),second.offset(1,1,1)))before.put(cell.immutable(),h.getLevel().getBlockState(cell));
        h.assertTrue(!block().upgradeLegacy(h.getLevel(),first,h.getLevel().getBlockState(first)),"Ambiguous cell was claimed");
        for(var e:before.entrySet())h.assertTrue(h.getLevel().getBlockState(e.getKey()).equals(e.getValue()),"Ambiguous old layout was changed");
        h.assertTrue(drops(h,target).isEmpty(),"Rejected migration produced drops");h.succeed();
    }
}
