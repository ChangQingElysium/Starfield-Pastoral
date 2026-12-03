package com.stardew.craft.gametest;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.*;
import com.stardew.craft.blockentity.JojaShelfBlockEntity;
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
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;
import com.stardew.craft.port.PortBlockInteraction;
import net.minecraftforge.gametest.*;
import java.util.*;

@GameTestHolder("stardewcraft_joja_shelf")
@PrefixGameTestTemplate(false)
public final class JojaShelfGameTests {
    private static JojaShelfBlock block(){return (JojaShelfBlock)ModBlocks.SUPERMARKET_SHELF_1.get();}
    private static BlockPos prepare(GameTestHelper h){for(int x=1;x<17;x++)for(int z=1;z<17;z++)for(int y=0;y<6;y++)h.getLevel().setBlock(h.absolutePos(new BlockPos(x,y,z)),y==0?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState(),3);var p=h.absolutePos(new BlockPos(8,1,8));h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(p).inflate(9)).forEach(ItemEntity::discard);return p;}
    private static Player player(GameTestHelper h,BlockPos p,Direction f,ItemStack stack){var player=PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);player.setPos(Vec3.atCenterOf(p.relative(f,5)));player.setYRot(f.getOpposite().toYRot());player.setItemInHand(InteractionHand.MAIN_HAND,stack);return player;}
    private static BlockPlaceContext context(Player p,BlockPos root){return new BlockPlaceContext(new UseOnContext(p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atBottomCenterOf(root),Direction.UP,root.below(),false)));}
    private static void place(GameTestHelper h,BlockPos root,Direction f,ItemStack stack){var p=player(h,root,f,stack);h.assertTrue(((BlockItem)stack.getItem()).place(context(p,root)).consumesAction(),"Rack placement failed");}
    private static void place(GameTestHelper h,BlockPos root,Direction f){place(h,root,f,new ItemStack(ModItems.SUPERMARKET_SHELF_1.get()));}
    private static BlockPos cell(BlockPos root,int i,Direction f){return root.offset(JojaShelfBlock.rotated(JojaShelfBlock.offset(i),f));}
    private static JojaShelfBlockEntity be(GameTestHelper h,BlockPos p){return (JojaShelfBlockEntity)h.getLevel().getBlockEntity(p);}
    private static List<ItemEntity> drops(GameTestHelper h,BlockPos p,Item item){return h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(p).inflate(8),e->e.getItem().is(item));}
    private static void whole(GameTestHelper h,BlockPos root,Direction f,int display){int bes=0;var b=h.getLevel().getBlockState(root).getBlock();for(int i=0;i<6;i++){var p=cell(root,i,f);var s=h.getLevel().getBlockState(p);h.assertTrue(s.is(b)&&!s.getValue(JojaShelfBlock.LEGACY)&&s.getValue(JojaShelfBlock.CELL)==i&&s.getValue(JojaShelfBlock.DISPLAY)==display,"Wrong rack part");h.assertTrue(root.equals(((JojaShelfBlock)b).findMainPos(h.getLevel(),p,s)),"Wrong rack owner");for(var a:s.getCollisionShape(h.getLevel(),p).toAabbs())h.assertTrue(a.minX>=0&&a.minY>=0&&a.minZ>=0&&a.maxX<=1&&a.maxY<=1&&a.maxZ<=1,"Collision extends outside cell");if(h.getLevel().getBlockEntity(p)!=null)bes++;}h.assertTrue(bes==1,"Missing or duplicate rack BE");}
    @GameTest(templateNamespace="stardewcraft_joja_shelf",template="ring_utilities")
    public static void allFacingsAndPartsRecoverInventoryOnce(GameTestHelper h){for(var f:Direction.Plane.HORIZONTAL)for(int i=0;i<6;i++){
        var root=prepare(h);place(h,root,f);whole(h,root,f,0);be(h,root).setItem(17,new ItemStack(Items.DIAMOND,7));var p=player(h,root,f,ItemStack.EMPTY);var c=cell(root,i,f);var s=h.getLevel().getBlockState(c);h.assertTrue(s.getDestroyProgress(p,h.getLevel(),c)>0&&p.hasCorrectToolForDrops(s),"Cannot mine by hand");block().playerWillDestroy(h.getLevel(),c,s,p);h.getLevel().destroyBlock(c,true);
        h.assertTrue(drops(h,root,ModItems.SUPERMARKET_SHELF_1.get()).size()==1,"Wrong rack drop count");h.assertTrue(drops(h,root,Items.DIAMOND).stream().mapToInt(e->e.getItem().getCount()).sum()==7,"Inventory lost or duplicated");for(var target:block().placementPositions(root,f))h.assertTrue(h.getLevel().isEmptyBlock(target),"Rack fragment remains");
    }h.succeed();}
    @GameTest(templateNamespace="stardewcraft_joja_shelf",template="ring_utilities")
    public static void placementRejectsForeignContentsWaterAndEntities(GameTestHelper h){for(int scenario=0;scenario<4;scenario++){
        var root=prepare(h);var bad=scenario==2?root.south().below():root.south().above();if(scenario<3)h.getLevel().setBlock(bad,scenario==0?Blocks.CHEST.defaultBlockState():scenario==1?Blocks.WATER.defaultBlockState():Blocks.AIR.defaultBlockState(),3);
        var mob=scenario==3?net.minecraft.world.entity.EntityType.COW.create(h.getLevel()):null;if(mob!=null){mob.setPos(root.getX()+.5,root.getY(),root.getZ()+1.5);h.getLevel().addFreshEntity(mob);}
        var stack=new ItemStack(ModItems.SUPERMARKET_SHELF_1.get());var p=player(h,root,Direction.NORTH,stack);h.assertTrue(!((BlockItem)stack.getItem()).place(context(p,root)).consumesAction()&&stack.getCount()==1,"Invalid placement consumed item");if(mob!=null)mob.discard();
    }h.succeed();}
    @GameTest(templateNamespace="stardewcraft_joja_shelf",template="ring_utilities")
    public static void legacyActivationDoesNotInventGoods(GameTestHelper h){var root=prepare(h);var main=block().defaultBlockState();h.getLevel().setBlock(root,main,2);for(int i=1;i<6;i++)h.getLevel().setBlock(cell(root,i,Direction.NORTH),main.setValue(MapDecorStaticBlock.PART,MapDecorStaticBlock.Part.EXTENSION),2);h.assertTrue(block().upgradeLegacy(h.getLevel(),root),"Cannot index legacy rack");whole(h,root,Direction.NORTH,1);h.assertTrue(be(h,root).isEmpty(),"Legacy scenery created inventory");h.assertTrue(block().activateStorage(h.getLevel(),root,null),"Cannot activate real storage");whole(h,root,Direction.NORTH,0);h.assertTrue(be(h,root).isEmpty(),"Activation invented goods");be(h,root).setItem(0,new ItemStack(Items.APPLE,12));h.assertTrue(block().activateStorage(h.getLevel(),root,null)&&be(h,root).getItem(0).getCount()==12,"Repeated activation changed stock");h.succeed();}
    @GameTest(templateNamespace="stardewcraft_joja_shelf",template="ring_utilities")
    public static void legacyItemsAndRecoveryUseEmptyCanonicalRack(GameTestHelper h){for(var item:List.of(ModItems.SUPERMARKET_SHELF_1.get(),ModItems.SUPERMARKET_SHELF_2.get())){var root=prepare(h);place(h,root,Direction.NORTH,new ItemStack(item));h.assertTrue(h.getLevel().getBlockState(root).is(block()),"Legacy item placed another rack type");whole(h,root,Direction.NORTH,0);var picked=block().getCloneItemStack(h.getLevel(),root,h.getLevel().getBlockState(root));h.assertTrue(picked.is(ModItems.SUPERMARKET_SHELF_1.get())&&!PortItemData.has(picked, DataComponents.BLOCK_STATE),"Pick block retained fake stock preset");h.getLevel().destroyBlock(root,true);h.assertTrue(drops(h,root,ModItems.SUPERMARKET_SHELF_1.get()).size()==1&&drops(h,root,ModItems.SUPERMARKET_SHELF_2.get()).isEmpty(),"Recovery exposed duplicate item type");}h.succeed();}
    @GameTest(templateNamespace="stardewcraft_joja_shelf",template="ring_utilities")
    public static void inventorySaveSyncMenuAndComparator(GameTestHelper h){var root=prepare(h);place(h,root,Direction.NORTH);var be=be(h,root);var stack=new ItemStack(Items.DIAMOND,37);PortItemData.set(stack, DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal("Shelf stock"));be.setItem(8,stack);var saved=be.saveWithoutMetadata();be.clearContent();be.load(saved);h.assertTrue(ItemStack.matches(be.getItem(8),stack),"Saved stock lost components");var clientCopy=new JojaShelfBlockEntity(root,h.getLevel().getBlockState(root));clientCopy.load(be.getUpdateTag());h.assertTrue(ItemStack.matches(clientCopy.getItem(8),stack),"Client stock differs");var p=player(h,root,Direction.NORTH,ItemStack.EMPTY);var menu=be.createMenu(1,p.getInventory(),p);h.assertTrue(menu.slots.size()==54&&menu.getSlot(8).getItem().getCount()==37,"Menu does not expose correct stock");for(int i=0;i<6;i++){var pos=cell(root,i,Direction.NORTH);h.assertTrue(h.getLevel().getBlockState(pos).getAnalogOutputSignal(h.getLevel(),pos)>0,"Comparator cannot see inventory through part");}h.succeed();}
    @GameTest(templateNamespace="stardewcraft_joja_shelf",template="ring_utilities")
    public static void legacyMigrationRetainsDisplayAndRejectsForeignCells(GameTestHelper h){for(int n:new int[]{1,2})for(var f:Direction.Plane.HORIZONTAL){var root=prepare(h);var b=(JojaShelfBlock)(n==1?ModBlocks.SUPERMARKET_SHELF_1.get():ModBlocks.SUPERMARKET_SHELF_2.get());var main=b.defaultBlockState().setValue(JojaShelfBlock.FACING,f);h.getLevel().setBlock(root,main,2);for(int i=1;i<6;i++)h.getLevel().setBlock(cell(root,i,f),main.setValue(MapDecorStaticBlock.PART,MapDecorStaticBlock.Part.EXTENSION),2);h.assertTrue(b.upgradeLegacy(h.getLevel(),root),"Legacy upgrade failed");whole(h,root,f,n);h.assertTrue(be(h,root).isEmpty(),"Migration granted fake goods");}
        var root=prepare(h);var main=block().defaultBlockState();h.getLevel().setBlock(root,main,2);var occupied=root.south().above();h.getLevel().setBlock(occupied,Blocks.CHEST.defaultBlockState(),2);var chest=(net.minecraft.world.level.block.entity.ChestBlockEntity)h.getLevel().getBlockEntity(occupied);chest.setItem(0,new ItemStack(Items.DIAMOND,9));h.assertTrue(!block().upgradeLegacy(h.getLevel(),root),"Migration overwrote foreign cell");h.assertTrue(h.getLevel().getBlockEntity(occupied)==chest&&chest.getItem(0).getCount()==9,"Migration changed foreign inventory");h.succeed();}
    @GameTest(templateNamespace="stardewcraft_joja_shelf",template="ring_utilities")
    public static void supportLossKeepsNeighborAndCreativePreservesContents(GameTestHelper h){var root=prepare(h);var next=root.south(3);place(h,root,Direction.NORTH);place(h,next,Direction.NORTH);be(h,root).setItem(4,new ItemStack(Items.DIAMOND,5));h.getLevel().destroyBlock(root.north().below(),true);whole(h,next,Direction.NORTH,0);h.assertTrue(drops(h,root,ModItems.SUPERMARKET_SHELF_1.get()).size()==1&&drops(h,root,Items.DIAMOND).stream().mapToInt(e->e.getItem().getCount()).sum()==5,"Support loss lost contents or rack");
        root=prepare(h);place(h,root,Direction.NORTH);be(h,root).setItem(3,new ItemStack(Items.DIAMOND,3));var p=new net.minecraftforge.common.util.FakePlayer(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"Shelf creative"));p.gameMode.changeGameModeForPlayer(GameType.CREATIVE);var c=root.south().above();block().playerWillDestroy(h.getLevel(),c,h.getLevel().getBlockState(c),p);h.getLevel().destroyBlock(c,false);h.assertTrue(drops(h,root,ModItems.SUPERMARKET_SHELF_1.get()).isEmpty()&&drops(h,root,Items.DIAMOND).stream().mapToInt(e->e.getItem().getCount()).sum()==3,"Creative removal lost stock or dropped furniture");h.succeed();}
    @GameTest(templateNamespace="stardewcraft_joja_shelf",template="ring_utilities",timeoutTicks=80)
    public static void waterExplosionMiningAndNpcPassThrough(GameTestHelper h){var root=prepare(h);place(h,root,Direction.NORTH);var s=h.getLevel().getBlockState(root);var p=player(h,root,Direction.NORTH,ItemStack.EMPTY);float hand=s.getDestroyProgress(p,h.getLevel(),root);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_PICKAXE));h.assertTrue(s.getDestroyProgress(p,h.getLevel(),root)>hand,"Pickaxe not faster");h.assertTrue(s.getPistonPushReaction()==net.minecraft.world.level.material.PushReaction.BLOCK,"Piston can split rack");var npc=com.stardew.craft.entity.ModEntities.STARDEW_NPC.get().create(h.getLevel());h.assertTrue(s.getCollisionShape(h.getLevel(),root,CollisionContext.of(npc)).isEmpty()&&!s.getCollisionShape(h.getLevel(),root,CollisionContext.of(p)).isEmpty(),"NPC/player collision policy changed");be(h,root).setItem(2,new ItemStack(Items.DIAMOND,4));h.getLevel().setBlock(root.west(),Blocks.WATER.defaultBlockState(),3);h.getLevel().scheduleTick(root.west(),net.minecraft.world.level.material.Fluids.WATER,1);h.runAfterDelay(25,()->{whole(h,root,Direction.NORTH,0);h.getLevel().removeBlock(root.west(),false);h.getLevel().explode(null,root.getX()+.5,root.getY()+1,root.getZ()+.5,5,Level.ExplosionInteraction.TNT);h.assertTrue(drops(h,root,ModItems.SUPERMARKET_SHELF_1.get()).size()==1&&drops(h,root,Items.DIAMOND).stream().mapToInt(e->e.getItem().getCount()).sum()==4,"Explosion duplicated/lost rack or stock");h.succeed();});}
    @GameTest(templateNamespace="stardewcraft_joja_shelf",template="ring_utilities")
    public static void foldedTrayEdgesSelectTheirOwnInventoryRow(GameTestHelper h){
        for(var facing:Direction.Plane.HORIZONTAL){
            var root=prepare(h);place(h,root,facing);
            for(int side=0;side<2;side++)for(int row=0;row<3;row++)for(int bay=0;bay<3;bay++){
                // Actual front lips and load surfaces of the new mesh, independently specified.
                for(double y:new double[]{new double[]{1.5,7.5,15.5}[row],new double[]{2,10,18}[row]}){
                    be(h,root).clearContent();
                    double x=side==0?-.49:.49,z=-1+bay,wx=x,wz=z;
                    switch(facing){case EAST->{wx=-z;wz=x;}case SOUTH->{wx=-x;wz=-z;}case WEST->{wx=z;wz=-x;}default->{}}
                    var point=new Vec3(root.getX()+.5+wx,root.getY()+y/16,root.getZ()+.5+wz);
                    var hitPos=BlockPos.containing(point);var stack=new ItemStack(Items.APPLE,3);
                    var p=player(h,root,facing,stack);var hit=new BlockHitResult(point,Direction.UP,hitPos,false);
                    PortBlockInteraction.stateUseItemOn(h.getLevel().getBlockState(hitPos), stack,h.getLevel(),p,InteractionHand.MAIN_HAND,hit);
                    int expected=side*9+row*3+bay;
                    h.assertTrue(stack.getCount()==2&&be(h,root).getItem(expected).is(Items.APPLE)
                            &&be(h,root).getItem(expected).getCount()==1,"Tray lip/surface inserted into another row or failed through an extension");
                }
            }
        }h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_joja_shelf",template="ring_utilities")
    public static void dedicatedAndOrdinaryItemsPlaceThroughRealInteraction(GameTestHelper h){
        var root=prepare(h);place(h,root,Direction.NORTH);var hit=new BlockHitResult(new Vec3(root.getX()+.01,root.getY()+.3,root.getZ()+.5),Direction.WEST,root,false);
        for(int variant=0;variant<com.stardew.craft.item.JojaDisplayGoodsItem.VARIANTS.size();variant++){
            be(h,root).clearContent();var stack=com.stardew.craft.item.JojaDisplayGoodsItem.stack(variant);stack.setCount(4);var p=player(h,root,Direction.NORTH,stack);var state=h.getLevel().getBlockState(root);PortBlockInteraction.stateUseItemOn(state, stack,h.getLevel(),p,InteractionHand.MAIN_HAND,hit);
            h.assertTrue(stack.getCount()==3&&be(h,root).getItem(1).getCount()==1&&com.stardew.craft.item.JojaDisplayGoodsItem.variant(be(h,root).getItem(1))==variant,"Dedicated goods placement lost variant or amount");
            PortBlockInteraction.stateUseItemOn(state, stack,h.getLevel(),p,InteractionHand.MAIN_HAND,hit);h.assertTrue(stack.getCount()==2&&be(h,root).getItem(1).getCount()==2,"Stacking display goods lost count");
            var other=new ItemStack(Items.DIAMOND,6);p.setItemInHand(InteractionHand.MAIN_HAND,other);PortBlockInteraction.stateUseItemOn(state, other,h.getLevel(),p,InteractionHand.MAIN_HAND,hit);h.assertTrue(other.getCount()==6&&be(h,root).getItem(1).getCount()==2,"Occupied slot consumed unrelated item");
        }
        be(h,root).clearContent();var normal=new ItemStack(Items.APPLE,5);var p=player(h,root,Direction.NORTH,normal);PortBlockInteraction.stateUseItemOn(h.getLevel().getBlockState(root), normal,h.getLevel(),p,InteractionHand.MAIN_HAND,hit);h.assertTrue(normal.getCount()==4&&be(h,root).getItem(1).is(Items.APPLE),"Normal item did not use same shelf inventory");
        for(var f:Direction.Plane.HORIZONTAL)for(int side=0;side<2;side++)for(int row=0;row<3;row++)for(int bay=0;bay<3;bay++){
            double x=side==0?-.4:.4,z=-1+bay;double wx=x,wz=z;switch(f){case EAST->{wx=-z;wz=x;}case SOUTH->{wx=-x;wz=-z;}case WEST->{wx=z;wz=-x;}default->{}}
            var world=new Vec3(root.getX()+.5+wx,root.getY()+new double[]{.3,.8,1.2}[row],root.getZ()+.5+wz);
            h.assertTrue(JojaShelfBlock.slotAt(root,block().defaultBlockState().setValue(JojaShelfBlock.FACING,f),world)==side*9+row*3+bay,"Facing/side/row hit maps to wrong slot");
        }h.succeed();
    }

}
