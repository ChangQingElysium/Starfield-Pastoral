package com.stardew.craft.gametest;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.communitycenter.block.*;
import com.stardew.craft.communitycenter.block.VaultSafeBlock.Phase;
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

@GameTestHolder("stardewcraft_cc_safe")
@PrefixGameTestTemplate(false)
public final class VaultSafeGameTests {
    private static VaultSafeBlock block(){return (VaultSafeBlock)ModBlocks.SAFE_BOX.get();}
    private static BlockPos prepare(GameTestHelper h) {
        for(int x=1;x<17;x++)for(int z=1;z<17;z++)for(int y=0;y<6;y++)h.getLevel().setBlock(h.absolutePos(new BlockPos(x,y,z)),y==0?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState(),3);
        var pos=h.absolutePos(new BlockPos(8,1,8));drops(h,pos).forEach(ItemEntity::discard);return pos;
    }
    private static Player player(GameTestHelper h,BlockPos pos,Direction facing,ItemStack stack) {
        var p=PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);p.setPos(Vec3.atCenterOf(pos.relative(facing,4)));p.setYRot(facing.getOpposite().toYRot());p.setItemInHand(InteractionHand.MAIN_HAND,stack);return p;
    }
    private static BlockPlaceContext context(Player p,BlockPos pos){return new BlockPlaceContext(new UseOnContext(p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atBottomCenterOf(pos),Direction.UP,pos.below(),false)));}
    private static void place(GameTestHelper h,BlockPos pos,Direction facing,ItemStack stack) {
        var p=player(h,pos,facing,stack);h.assertTrue(((BlockItem)stack.getItem()).place(context(p,pos)).consumesAction(),"Safe placement failed");
    }
    private static List<ItemEntity> drops(GameTestHelper h,BlockPos pos){return h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(8),e->e.getItem().is(ModItems.SAFE_BOX.get()));}
    private static VaultSafeBlockEntity be(GameTestHelper h,BlockPos pos){return (VaultSafeBlockEntity)h.getLevel().getBlockEntity(pos);}
    private static BlockPos cell(BlockPos root,int i,Direction facing){return root.offset(VaultSafeBlock.rotateOffset(VaultSafeBlock.localOffset(i),facing));}
    private static void whole(GameTestHelper h,BlockPos pos,Direction facing,Phase phase) {
        int entities=0;
        for(int i=0;i<(phase==Phase.OPEN?VaultSafeBlock.BODY+VaultSafeBlock.DOOR:VaultSafeBlock.BODY);i++) {
            var c=cell(pos,i,facing);var state=h.getLevel().getBlockState(c);
            h.assertTrue(state.is(block())&&!state.getValue(VaultSafeBlock.LEGACY)&&state.getValue(VaultSafeBlock.CELL)==i&&state.getValue(VaultSafeBlock.PHASE)==phase,"Wrong safe part "+i);
            h.assertTrue(pos.equals(block().findMainPos(h.getLevel(),c,state)),"Wrong owner");
            var shape=state.getCollisionShape(h.getLevel(),c);
            if(!shape.isEmpty()){var b=shape.bounds();h.assertTrue(b.minX>=0&&b.maxX<=1&&b.minY>=0&&b.maxY<=1&&b.minZ>=0&&b.maxZ<=1,"Collision exceeds cell");}
            if(h.getLevel().getBlockEntity(c)!=null)entities++;
        }h.assertTrue(entities==1,"Missing/duplicate inventory");
        if(phase!=Phase.OPEN)for(int i=VaultSafeBlock.BODY;i<VaultSafeBlock.BODY+VaultSafeBlock.DOOR;i++)h.assertTrue(!h.getLevel().getBlockState(cell(pos,i,facing)).is(block()),"Door reservation not freed");
    }
    @GameTest(templateNamespace="stardewcraft_cc_safe",template="ring_utilities",timeoutTicks=100)
    public static void allFacingsPhasesPartsPackAndRestoreOneInventory(GameTestHelper h) {
        for(var facing:Direction.Plane.HORIZONTAL)for(var phase:Phase.values())for(int i=0;i<(phase==Phase.OPEN?VaultSafeBlock.BODY+VaultSafeBlock.DOOR:VaultSafeBlock.BODY);i++) {
            var pos=prepare(h);place(h,pos,facing,new ItemStack(ModItems.SAFE_BOX.get()));var safe=be(h,pos);
            var valuables=new ItemStack(Items.DIAMOND,13);PortItemData.set(valuables, DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Preserved gems"));safe.setItem(0,valuables);
            h.assertTrue(block().setPhase(h.getLevel(),pos,h.getLevel().getBlockState(pos),phase),"Phase change failed");whole(h,pos,facing,phase);
            var c=cell(pos,i,facing);var p=player(h,pos,facing,ItemStack.EMPTY);var state=h.getLevel().getBlockState(c);
            h.assertTrue(state.getDestroyProgress(p,h.getLevel(),c)>0&&p.hasCorrectToolForDrops(state),"Hand cannot recover safe");
            state.getBlock().playerWillDestroy(h.getLevel(),c,state,p);h.getLevel().destroyBlock(c,true);
            var drops=drops(h,pos);h.assertTrue(drops.size()==1&&com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount()==1,"Wrong packed safe count "+i+" "+phase);
            h.assertTrue(safe.isEmpty(),"Stale menu retains duplicate inventory");
            var packed=com.stardew.craft.port.PortJava.getFirst(drops).getItem().copy();com.stardew.craft.port.PortJava.getFirst(drops).discard();
            for(var part:block().placementPositions(pos,facing,Phase.OPEN))h.assertTrue(h.getLevel().getBlockState(part).isAir(),"Orphan safe cell");
            place(h,pos,facing,packed);whole(h,pos,facing,phase==Phase.BROKEN?Phase.BROKEN:Phase.CLOSED);
            h.assertTrue(ItemStack.isSameItemSameTags(be(h,pos).getItem(0),valuables)&&be(h,pos).getItem(0).getCount()==13,"Roundtrip lost contents/components");h.getLevel().removeBlock(pos,false);
        }h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_safe",template="ring_utilities")
    public static void twoMenusLastViewerClosesAndBrokenAllowsWithdrawalOnly(GameTestHelper h) {
        var pos=prepare(h);place(h,pos,Direction.NORTH,new ItemStack(ModItems.SAFE_BOX.get()));var safe=be(h,pos);var a=player(h,pos,Direction.NORTH,ItemStack.EMPTY);var b=player(h,pos,Direction.NORTH,ItemStack.EMPTY);
        block().setPhase(h.getLevel(),pos,h.getLevel().getBlockState(pos),Phase.OPEN);
        var ma=new com.stardew.craft.communitycenter.menu.VaultSafeMenu(1,a.getInventory(),safe);var mb=new com.stardew.craft.communitycenter.menu.VaultSafeMenu(2,b.getInventory(),safe);
        h.assertTrue(safe.openers()==2,"Two menus not counted");ma.removed(a);whole(h,pos,Direction.NORTH,Phase.OPEN);h.assertTrue(safe.openers()==1,"First viewer closed both");mb.removed(b);whole(h,pos,Direction.NORTH,Phase.CLOSED);
        safe.setItem(0,new ItemStack(Items.DIAMOND,11));block().setPhase(h.getLevel(),pos,h.getLevel().getBlockState(pos),Phase.BROKEN);
        var menu=new com.stardew.craft.communitycenter.menu.VaultSafeMenu(3,a.getInventory(),safe);a.getInventory().setItem(9,new ItemStack(Items.GOLD_INGOT,5));
        menu.quickMoveStack(a,27);h.assertTrue(a.getInventory().getItem(9).getCount()==5&&safe.getItem(1).isEmpty(),"Broken safe accepted insertion");
        safe.setItem(1,new ItemStack(Items.GOLD_INGOT));h.assertTrue(safe.getItem(1).isEmpty(),"Direct broken insert bypass");
        menu.quickMoveStack(a,0);h.assertTrue(safe.isEmpty()&&a.getInventory().countItem(Items.DIAMOND)==11,"Broken safe cannot recover contents");menu.removed(a);
        block().setPhase(h.getLevel(),pos,h.getLevel().getBlockState(pos),Phase.CLOSED);whole(h,pos,Direction.NORTH,Phase.CLOSED);h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_safe",template="ring_utilities")
    public static void openingRespectsBlocksWaterEntitiesAndFreesOnlyOwnCells(GameTestHelper h) {
        var pos=prepare(h);place(h,pos,Direction.NORTH,new ItemStack(ModItems.SAFE_BOX.get()));var front=cell(pos,VaultSafeBlock.BODY,Direction.NORTH);
        for(var obstacle:List.of(Blocks.STONE,Blocks.WATER,Blocks.GRASS,Blocks.CHEST)) {
            h.getLevel().setBlock(front,obstacle.defaultBlockState(),2|16);
            h.assertTrue(!block().setPhase(h.getLevel(),pos,h.getLevel().getBlockState(pos),Phase.OPEN)&&h.getLevel().getBlockState(front).is(obstacle),"Door overwrote obstacle");
            whole(h,pos,Direction.NORTH,Phase.CLOSED);h.getLevel().setBlock(front,Blocks.AIR.defaultBlockState(),2|16);
        }
        var mob=net.minecraft.world.entity.EntityType.COW.create(h.getLevel());mob.setPos(Vec3.atBottomCenterOf(front));h.getLevel().addFreshEntity(mob);
        h.assertTrue(!block().setPhase(h.getLevel(),pos,h.getLevel().getBlockState(pos),Phase.OPEN),"Door opened through entity");mob.discard();
        var next=pos.west(4);place(h,next,Direction.NORTH,new ItemStack(ModItems.SAFE_BOX.get()));
        h.assertTrue(block().setPhase(h.getLevel(),pos,h.getLevel().getBlockState(pos),Phase.OPEN),"Clear door failed");whole(h,pos,Direction.NORTH,Phase.OPEN);
        block().setPhase(h.getLevel(),pos,h.getLevel().getBlockState(pos),Phase.CLOSED);whole(h,pos,Direction.NORTH,Phase.CLOSED);whole(h,next,Direction.NORTH,Phase.CLOSED);h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_safe",template="ring_utilities")
    public static void menuStorageRestrictionsAndNbtRoundtrip(GameTestHelper h) {
        var pos=prepare(h);place(h,pos,Direction.NORTH,new ItemStack(ModItems.SAFE_BOX.get()));var safe=be(h,pos);var p=player(h,pos,Direction.NORTH,ItemStack.EMPTY);
        block().setPhase(h.getLevel(),pos,h.getLevel().getBlockState(pos),Phase.OPEN);var menu=new com.stardew.craft.communitycenter.menu.VaultSafeMenu(1,p.getInventory(),safe);
        for(var item:List.of(ModItems.SAFE_BOX.get(),ModItems.BROKEN_SAFE_BOX.get(),Items.SHULKER_BOX)) {
            p.getInventory().setItem(9,new ItemStack(item));menu.quickMoveStack(p,27);h.assertTrue(safe.isEmpty()&&p.getInventory().getItem(9).is(item),"Nested inventory accepted");
        }
        p.getInventory().setItem(9,new ItemStack(Items.DIAMOND,21));menu.quickMoveStack(p,27);h.assertTrue(safe.getItem(0).getCount()==21,"Shift storage failed");
        var tag=safe.saveWithoutMetadata();var copy=new VaultSafeBlockEntity(pos,safe.getBlockState());copy.load(tag);h.assertTrue(copy.getItem(0).getCount()==21,"NBT lost valuables");
        h.assertTrue(ModItems.SAFE_BOX.get().getDefaultInstance().getMaxStackSize()==1,"Packed safes stack");menu.removed(p);h.succeed();
    }
    private static BlockPos old(GameTestHelper h,BlockPos target,VaultSafeBlock old,Direction facing,BlockPos omitted) {
        var root=target.offset(VaultSafeBlock.rotateOffset(new BlockPos(1,0,1),facing));var main=old.defaultBlockState().setValue(VaultSafeBlock.FACING,facing);h.getLevel().setBlock(root,main,2|16);
        for(int x=-1;x<=1;x++)for(int y=0;y<=1;y++)for(int z=-1;z<=0;z++) {
            var c=root.offset(VaultSafeBlock.rotateOffset(new BlockPos(x,y,z),facing));if(c.equals(root)||c.equals(omitted))continue;
            h.getLevel().setBlock(c,main.setValue(VaultSafeBlock.PART,VaultSafeBlock.Part.EXTENSION),2|16);
        }return root;
    }
    @GameTest(templateNamespace="stardewcraft_cc_safe",template="ring_utilities")
    public static void legacyBothIdsMigrateAllFacingsAndPreserveInventory(GameTestHelper h) {
        for(var oldBlock:List.of(block(),(VaultSafeBlock)ModBlocks.BROKEN_SAFE_BOX.get()))for(var facing:Direction.Plane.HORIZONTAL) {
            var target=prepare(h);var root=old(h,target,oldBlock,facing,null);h.getLevel().removeBlockEntity(root);
            VaultSafeMigration.loaded(new net.minecraftforge.event.level.ChunkEvent.Load(h.getLevel().getChunkAt(root),false));
            h.assertTrue(be(h,root)!=null,"Missing old BE recovery");be(h,root).setItem(0,new ItemStack(Items.DIAMOND,7));
            h.assertTrue(oldBlock.upgradeLegacy(h.getLevel(),root,h.getLevel().getBlockState(root)),"Legacy migration failed");whole(h,target,facing,oldBlock==block()?Phase.CLOSED:Phase.BROKEN);
            h.assertTrue(be(h,target).getItem(0).getCount()==7&&drops(h,target).isEmpty(),"Migration lost or duplicated contents");
            var wanted=block().placementPositions(target,facing);
            for(int x=-1;x<=1;x++)for(int y=0;y<=1;y++)for(int z=-1;z<=0;z++){var c=root.offset(VaultSafeBlock.rotateOffset(new BlockPos(x,y,z),facing));if(!wanted.contains(c))h.assertTrue(h.getLevel().isEmptyBlock(c),"Old fragment");}
            h.getLevel().removeBlock(target,false);
        }h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_safe",template="ring_utilities")
    public static void legacyConflictAndAmbiguousOwnershipAreProtected(GameTestHelper h) {
        var target=prepare(h);var obstacle=target.above();var root=old(h,target,block(),Direction.NORTH,obstacle);be(h,root).setItem(0,new ItemStack(Items.EMERALD,3));
        h.getLevel().setBlock(obstacle,Blocks.CHEST.defaultBlockState(),2|16);var chest=(net.minecraft.world.level.block.entity.ChestBlockEntity)h.getLevel().getBlockEntity(obstacle);chest.setItem(0,new ItemStack(Items.DIAMOND,5));
        h.assertTrue(!block().upgradeLegacy(h.getLevel(),root,h.getLevel().getBlockState(root))&&chest.getItem(0).getCount()==5&&be(h,root).getItem(0).getCount()==3,"Migration damaged conflict");chest.clearContent();h.getLevel().setBlock(obstacle,Blocks.AIR.defaultBlockState(),2|16);
        h.assertTrue(block().upgradeLegacy(h.getLevel(),root,h.getLevel().getBlockState(root))&&be(h,target).getItem(0).getCount()==3,"Retry lost contents");
        h.getLevel().removeBlock(target,false);target=prepare(h);var first=old(h,target,block(),Direction.NORTH,null);var second=old(h,target.west(2),block(),Direction.NORTH,null);
        var before=new LinkedHashMap<BlockPos,BlockState>();for(var c:BlockPos.betweenClosed(target.offset(-2,0,0),target.offset(2,1,1)))before.put(c.immutable(),h.getLevel().getBlockState(c));
        h.assertTrue(!block().upgradeLegacy(h.getLevel(),first,h.getLevel().getBlockState(first)),"Ambiguous cells claimed");for(var e:before.entrySet())h.assertTrue(h.getLevel().getBlockState(e.getKey()).equals(e.getValue()),"Ambiguous layout changed");h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_safe",template="ring_utilities")
    public static void legacyItemOwnerRepairAndCreativeRecovery(GameTestHelper h) {
        var pos=prepare(h);place(h,pos,Direction.EAST,new ItemStack(ModItems.BROKEN_SAFE_BOX.get()));whole(h,pos,Direction.EAST,Phase.BROKEN);
        h.assertTrue(com.stardew.craft.item.catalog.StardewItemCatalog.visibleItems().contains(ModItems.SAFE_BOX.get())&&!com.stardew.craft.item.catalog.StardewItemCatalog.visibleItems().contains(ModItems.BROKEN_SAFE_BOX.get()),"Duplicate legacy catalogue item");
        UUID a=UUID.randomUUID(),b=UUID.randomUUID();var data=com.stardew.craft.communitycenter.state.CommunityCenterSavedData.get(h.getLevel());data.markAreaComplete(a,4);
        h.assertTrue(VaultSafeBlock.phaseForOwner(h.getLevel(),a,Phase.BROKEN)==Phase.CLOSED&&VaultSafeBlock.phaseForOwner(h.getLevel(),b,Phase.CLOSED)==Phase.BROKEN,"Owner progression leaked");
        var p=PortGameTests.makeMockPlayer(h, GameType.CREATIVE);GameType.CREATIVE.updatePlayerAbilities(p.getAbilities());var c=cell(pos,23,Direction.EAST);var state=h.getLevel().getBlockState(c);block().playerWillDestroy(h.getLevel(),c,state,p);h.getLevel().destroyBlock(c,false);h.assertTrue(drops(h,pos).isEmpty(),"Empty creative safe drops");
        place(h,pos,Direction.NORTH,new ItemStack(ModItems.SAFE_BOX.get()));be(h,pos).setItem(0,new ItemStack(Items.DIAMOND,9));block().playerWillDestroy(h.getLevel(),pos,h.getLevel().getBlockState(pos),p);h.getLevel().destroyBlock(pos,false);
        h.assertTrue(drops(h,pos).size()==1,"Creative deletion lost contents");var packed=com.stardew.craft.port.PortJava.getFirst(drops(h,pos)).getItem().copy();com.stardew.craft.port.PortJava.getFirst(drops(h,pos)).discard();place(h,pos,Direction.NORTH,packed);h.assertTrue(be(h,pos).getItem(0).getCount()==9,"Creative packed contents lost");h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_safe",template="ring_utilities")
    public static void placementAndLostSupport(GameTestHelper h) {
        for(int scenario=0;scenario<3;scenario++) {
            var pos=prepare(h);var bad=scenario==2?pos.offset(1,-1,1):pos.offset(1,1,1);h.getLevel().setBlock(bad,scenario==0?Blocks.STONE.defaultBlockState():scenario==1?Blocks.WATER.defaultBlockState():Blocks.AIR.defaultBlockState(),3);
            var stack=new ItemStack(ModItems.SAFE_BOX.get());var p=player(h,pos,Direction.NORTH,stack);h.assertTrue(!((BlockItem)stack.getItem()).place(context(p,pos)).consumesAction()&&stack.getCount()==1,"Invalid placement consumed safe");
        }
        var pos=prepare(h);place(h,pos,Direction.NORTH,new ItemStack(ModItems.SAFE_BOX.get()));be(h,pos).setItem(0,new ItemStack(Items.DIAMOND,6));block().setPhase(h.getLevel(),pos,h.getLevel().getBlockState(pos),Phase.OPEN);h.getLevel().destroyBlock(pos.east().below(),true);
        for(var c:block().placementPositions(pos,Direction.NORTH,Phase.OPEN))h.assertTrue(h.getLevel().isEmptyBlock(c),"Support loss left safe part");h.assertTrue(drops(h,pos).size()==1,"Support loss duplicated safe");h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_cc_safe",template="ring_utilities",timeoutTicks=80)
    public static void waterExplosionAndReloadCloseWithoutLosingContents(GameTestHelper h) {
        var pos=prepare(h);place(h,pos,Direction.NORTH,new ItemStack(ModItems.SAFE_BOX.get()));be(h,pos).setItem(0,new ItemStack(Items.DIAMOND,12));block().setPhase(h.getLevel(),pos,h.getLevel().getBlockState(pos),Phase.OPEN);
        // No viewers after a load: scheduled reconciliation must release the open door volume.
        block().tick(h.getLevel().getBlockState(pos),h.getLevel(),pos,h.getLevel().random);whole(h,pos,Direction.NORTH,Phase.CLOSED);
        h.getLevel().setBlock(pos.north(),Blocks.WATER.defaultBlockState(),3);h.getLevel().scheduleTick(pos.north(),net.minecraft.world.level.material.Fluids.WATER,1);
        h.runAfterDelay(25,()->{whole(h,pos,Direction.NORTH,Phase.CLOSED);h.assertTrue(be(h,pos).getItem(0).getCount()==12,"Water lost contents");h.getLevel().explode(null,pos.getX()+1,pos.getY()+1,pos.getZ()+1,5,Level.ExplosionInteraction.TNT);
            h.assertTrue(drops(h,pos).size()==1,"Explosion duplicated/lost safe");var data=PortItemData.get(com.stardew.craft.port.PortJava.getFirst(drops(h,pos)).getItem(), DataComponents.BLOCK_ENTITY_DATA);h.assertTrue(data!=null&&!data.copyTag().getList("Items",10).isEmpty(),"Explosion lost packed contents");h.succeed();});
    }
    @GameTest(templateNamespace="stardewcraft_cc_safe",template="ring_utilities")
    public static void realClickMenuAndDecorSwitchDoNotCompleteVault(GameTestHelper h) {
        var pos=prepare(h);place(h,pos,Direction.NORTH,new ItemStack(ModItems.SAFE_BOX.get()));
        // FakePlayer deliberately disables openMenu; exercise the actual provider/menu without a network login.
        var p=new net.minecraftforge.common.util.FakePlayer(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"Safe use")) {
            @Override public OptionalInt openMenu(net.minecraft.world.MenuProvider provider) {
                if(containerMenu!=inventoryMenu)closeContainer();containerMenu=provider.createMenu(1,getInventory(),this);return OptionalInt.of(1);
            }
        };p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);p.setPos(Vec3.atCenterOf(pos.north(4)));p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        try {var c=cell(pos,13,Direction.NORTH);var hit=new BlockHitResult(Vec3.atCenterOf(c),Direction.NORTH,c,false);
        PortBlockInteraction.stateUseWithoutItem(h.getLevel().getBlockState(c), h.getLevel(),p,hit);h.assertTrue(p.containerMenu instanceof com.stardew.craft.communitycenter.menu.VaultSafeMenu&&be(h,pos).openers()==1,"Click did not open safe menu");whole(h,pos,Direction.NORTH,Phase.OPEN);
        p.closeContainer();whole(h,pos,Direction.NORTH,Phase.CLOSED);p.setShiftKeyDown(true);PortBlockInteraction.stateUseWithoutItem(h.getLevel().getBlockState(c), h.getLevel(),p,hit);whole(h,pos,Direction.NORTH,Phase.BROKEN);
        p.setShiftKeyDown(false);PortBlockInteraction.stateUseWithoutItem(h.getLevel().getBlockState(c), h.getLevel(),p,hit);h.assertTrue(p.containerMenu instanceof com.stardew.craft.communitycenter.menu.VaultSafeMenu,"Broken safe contents inaccessible");p.closeContainer();
        h.assertTrue(!com.stardew.craft.communitycenter.state.CommunityCenterSavedData.get(h.getLevel()).isAreaComplete(p.getUUID(),4),"Furniture completed vault bundle");h.succeed();} finally {p.closeContainer();p.discard();}
    }

}
