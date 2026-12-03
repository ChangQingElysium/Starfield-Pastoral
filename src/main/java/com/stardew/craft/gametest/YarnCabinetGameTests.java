package com.stardew.craft.gametest;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.communitycenter.block.*;
import com.stardew.craft.communitycenter.menu.YarnCabinetMenu;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.util.*;
import net.neoforged.neoforge.gametest.*;
import java.util.*;

@GameTestHolder("stardewcraft_yarn_cabinet")
@PrefixGameTestTemplate(false)
public final class YarnCabinetGameTests {
    private static YarnCabinetBlock block(){return (YarnCabinetBlock)ModBlocks.YARN_CABINET.get();}
    private static FakePlayer player(GameTestHelper h,BlockPos pos,Direction facing){
        var p=FakePlayerFactory.get(h.getLevel(),new GameProfile(UUID.randomUUID(),"Yarn test"));p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);p.setPos(Vec3.atCenterOf(pos.relative(facing,4)));p.setYRot(facing.getOpposite().toYRot());return p;
    }
    private static BlockPos cell(BlockPos root,int i,Direction f){return root.offset(YarnCabinetBlock.rotateOffset(YarnCabinetBlock.localOffset(i),f));}
    private static void floor(GameTestHelper h,BlockPos root,Direction f){for(int i=0;i<2;i++)h.getLevel().setBlock(cell(root,i,f).below(),Blocks.STONE.defaultBlockState(),3);}
    private static YarnCabinetBlockEntity place(GameTestHelper h,BlockPos root,Direction f){
        floor(h,root,f);var p=player(h,root,f);var stack=new ItemStack(ModItems.YARN_CABINET.get(),2);p.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var result=p.gameMode.useItemOn(p,h.getLevel(),stack,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(root.below()).add(0,.5,0),Direction.UP,root.below(),false));
        h.assertTrue(result.consumesAction()&&stack.getCount()==1,"Cabinet placement failed "+f);assertWhole(h,root,f,false);return (YarnCabinetBlockEntity)h.getLevel().getBlockEntity(root);
    }
    private static void assertWhole(GameTestHelper h,BlockPos root,Direction f,boolean stocked){int count=0;
        for(int i=0;i<4;i++){var pos=cell(root,i,f);var s=h.getLevel().getBlockState(pos);h.assertTrue(s.is(block())&&s.getValue(YarnCabinetBlock.CELL)==i&&!s.getValue(YarnCabinetBlock.LEGACY)&&s.getValue(YarnCabinetBlock.STOCKED)==stocked,"Wrong cell/state "+i);
            h.assertTrue(root.equals(block().findMainPos(h.getLevel(),pos,s)),"Wrong owner");if(h.getLevel().getBlockEntity(pos)!=null)count++;
            var b=s.getCollisionShape(h.getLevel(),pos).bounds();h.assertTrue(b.minX>=0&&b.minY>=0&&b.minZ>=0&&b.maxX<=1&&b.maxY<=1&&b.maxZ<=1,"Collision escapes cell");}
        h.assertTrue(count==1,"Duplicate/missing inventory BE");}
    private static void clearDrops(GameTestHelper h,BlockPos root){h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(root).inflate(7)).forEach(ItemEntity::discard);}
    private static int drops(GameTestHelper h,BlockPos root,Item item){return h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(root).inflate(7)).stream().filter(e->e.getItem().is(item)).mapToInt(e->e.getItem().getCount()).sum();}
    @GameTest(templateNamespace="stardewcraft_yarn_cabinet",template="ring_utilities",timeoutTicks=100)
    public static void oldStaticChunkWithoutEntityCreatesAndMigratesInventory(GameTestHelper h){
        var level=h.getLevel();var root=h.absolutePos(new BlockPos(8,1,8));floor(h,root,Direction.NORTH);level.setBlock(root,block().defaultBlockState(),2|16);
        var chunk=level.getChunkAt(root);chunk.removeBlockEntity(root);
        YarnCabinetMigration.loaded(new net.neoforged.neoforge.event.level.ChunkEvent.Load(chunk,false));
        h.assertTrue(chunk.getBlockEntity(root) instanceof YarnCabinetBlockEntity,"Legacy chunk did not create inventory BE");
        h.runAfterDelay(3,()->{assertWhole(h,root,Direction.NORTH,false);h.succeed();});
    }
    @GameTest(templateNamespace="stardewcraft_yarn_cabinet",template="ring_utilities",timeoutTicks=100)
    public static void fourFacingsEveryPartDropsInventoryExactlyOnce(GameTestHelper h){var root=h.absolutePos(new BlockPos(8,1,8));
        for(Direction f:Direction.Plane.HORIZONTAL)for(int i=0;i<4;i++){
            var be=place(h,root,f);be.setItem(0,new ItemStack(Items.STRING,13));assertWhole(h,root,f,true);clearDrops(h,root);
            var p=player(h,root,f);p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);var target=cell(root,i,f);var state=h.getLevel().getBlockState(target);
            h.assertTrue(state.getDestroyProgress(p,h.getLevel(),target)>0&&p.hasCorrectToolForDrops(state),"Bare hand cannot recover cabinet");p.gameMode.destroyBlock(target);
            for(int j=0;j<4;j++)h.assertTrue(h.getLevel().isEmptyBlock(cell(root,j,f)),"Removal left extension");
            h.assertTrue(drops(h,root,ModItems.YARN_CABINET.get())==1&&drops(h,root,Items.STRING)==13,"Duplicate/lost cabinet or contents");
        }h.succeed();}
    @GameTest(templateNamespace="stardewcraft_yarn_cabinet",template="ring_utilities",timeoutTicks=100)
    public static void storageRestrictionsMenuAndNbtRoundtrip(GameTestHelper h){var root=h.absolutePos(new BlockPos(8,1,8));var be=place(h,root,Direction.NORTH);var p=player(h,root,Direction.NORTH);
        h.assertTrue(be.canPlaceItem(0,new ItemStack(ModItems.CLOTH.get()))&&be.canPlaceItem(0,new ItemStack(ModItems.WOOL.get()))&&be.canPlaceItem(0,new ItemStack(ModItems.FIBER.get()))&&be.canPlaceItem(0,new ItemStack(Items.BLUE_DYE)),"Textile family missing");
        be.setItem(0,new ItemStack(Items.DIAMOND,5));h.assertTrue(be.isEmpty(),"Direct insert bypasses material restriction");
        var menu=new YarnCabinetMenu(1,p.getInventory(),be);p.getInventory().setItem(9,new ItemStack(Items.DIAMOND,5));menu.quickMoveStack(p,18);h.assertTrue(be.isEmpty()&&p.getInventory().getItem(9).getCount()==5,"Shift inserted nonmaterial");
        p.getInventory().setItem(9,new ItemStack(Items.STRING,27));menu.quickMoveStack(p,18);assertWhole(h,root,Direction.NORTH,true);h.assertTrue(be.getItem(0).getCount()==27,"Shift did not store material");
        var tag=be.saveWithoutMetadata(h.getLevel().registryAccess());var copy=new YarnCabinetBlockEntity(root,be.getBlockState());copy.loadWithComponents(tag,h.getLevel().registryAccess());h.assertTrue(copy.getItem(0).getCount()==27,"Reload lost inventory");
        menu.quickMoveStack(p,0);assertWhole(h,root,Direction.NORTH,false);h.assertTrue(be.isEmpty(),"Removing last material left stocked model");h.succeed();}
    @GameTest(templateNamespace="stardewcraft_yarn_cabinet",template="ring_utilities",timeoutTicks=100)
    public static void obstructedWetAndUnsupportedPlacementConsumesNothing(GameTestHelper h){var root=h.absolutePos(new BlockPos(8,1,8));var level=h.getLevel();
        for(int scenario=0;scenario<3;scenario++){
            floor(h,root,Direction.NORTH);var bad=cell(root,3,Direction.NORTH);if(scenario<2)level.setBlock(bad,scenario==0?Blocks.CHEST.defaultBlockState():Blocks.WATER.defaultBlockState(),3);else level.removeBlock(root.east().below(),false);
            var p=player(h,root,Direction.NORTH);var stack=new ItemStack(ModItems.YARN_CABINET.get(),2);p.setItemInHand(InteractionHand.MAIN_HAND,stack);p.gameMode.useItemOn(p,level,stack,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(root.below()).add(0,.5,0),Direction.UP,root.below(),false));
            h.assertTrue(stack.getCount()==2,"Rejected placement consumed cabinet");for(int i=0;i<4;i++)h.assertTrue(!level.getBlockState(cell(root,i,Direction.NORTH)).is(block()),"Rejected placement left fragment");level.setBlock(bad,Blocks.AIR.defaultBlockState(),3);
        }h.succeed();}
    @GameTest(templateNamespace="stardewcraft_yarn_cabinet",template="ring_utilities",timeoutTicks=100)
    public static void adjacentCreativeAndLostFloorPreserveContents(GameTestHelper h){var root=h.absolutePos(new BlockPos(8,1,8));var level=h.getLevel();var left=place(h,root,Direction.NORTH);var right=place(h,root.east(2),Direction.NORTH);left.setItem(0,new ItemStack(Items.STRING,4));right.setItem(0,new ItemStack(Items.RED_DYE,7));clearDrops(h,root);
        var p=player(h,root,Direction.NORTH);p.gameMode.changeGameModeForPlayer(GameType.CREATIVE);p.gameMode.destroyBlock(root.east().above());
        h.assertTrue(drops(h,root,ModItems.YARN_CABINET.get())==0&&drops(h,root,Items.STRING)==4,"Creative duplicated furniture or deleted stored materials");assertWhole(h,root.east(2),Direction.NORTH,true);
        clearDrops(h,root);level.removeBlock(root.east(3).below(),false);h.assertTrue(drops(h,root,ModItems.YARN_CABINET.get())==1&&drops(h,root,Items.RED_DYE)==7,"Support loss duplicated/lost inventory");h.succeed();}
    @GameTest(templateNamespace="stardewcraft_yarn_cabinet",template="ring_utilities",timeoutTicks=100)
    public static void legacyFootprintShrinksWithoutTouchingPlayerChest(GameTestHelper h){var root=h.absolutePos(new BlockPos(8,1,8));var level=h.getLevel();floor(h,root,Direction.NORTH);
        var old=block().defaultBlockState();level.setBlock(root,old,2|16);
        for(int x=-1;x<=1;x++)for(int y=0;y<2;y++)for(int z=0;z<2;z++)if((x!=0||y!=0||z!=0)&&!(x==1&&y==1&&z==0))level.setBlock(root.offset(x,y,z),old.setValue(MapDecorStaticBlock.PART,MapDecorStaticBlock.Part.EXTENSION),2|16);
        var bad=root.east().above();level.setBlock(bad,Blocks.CHEST.defaultBlockState(),2|16);
        var chest=(net.minecraft.world.level.block.entity.ChestBlockEntity)level.getBlockEntity(bad);chest.setItem(0,new ItemStack(Items.DIAMOND,3));
        h.assertTrue(!block().upgradeLegacy(level,root,old)&&level.getBlockState(root).getValue(YarnCabinetBlock.LEGACY),"Migration overwrote blocked cell");
        h.assertTrue(level.getBlockEntity(bad)==chest&&chest.getItem(0).getCount()==3,"Migration touched player inventory");
        level.removeBlock(bad,false);clearDrops(h,root);h.assertTrue(block().upgradeLegacy(level,root,old),"Cleared legacy layout did not migrate");assertWhole(h,root,Direction.NORTH,false);
        for(int x=-1;x<=1;x++)for(int y=0;y<2;y++)for(int z=0;z<2;z++)if(x<0||z>0)h.assertTrue(level.isEmptyBlock(root.offset(x,y,z)),"Old footprint fragment remains");
        h.assertTrue(drops(h,root,ModItems.YARN_CABINET.get())==0,"Migration generated free furniture");h.succeed();}
    @GameTest(templateNamespace="stardewcraft_yarn_cabinet",template="ring_utilities",timeoutTicks=100)
    public static void waterAndExplosionDoNotDuplicateStoredMaterials(GameTestHelper h){var root=h.absolutePos(new BlockPos(8,1,8));var level=h.getLevel();var be=place(h,root,Direction.NORTH);be.setItem(0,new ItemStack(Items.STRING,12));var water=root.north();level.setBlock(water.below(),Blocks.STONE.defaultBlockState(),3);
        for(Direction d:new Direction[]{Direction.NORTH,Direction.WEST,Direction.EAST})level.setBlock(water.relative(d),Blocks.STONE.defaultBlockState(),3);level.setBlock(water,Blocks.WATER.defaultBlockState(),3);level.scheduleTick(water,Fluids.WATER,1);
        h.runAfterDelay(25,()->{assertWhole(h,root,Direction.NORTH,true);h.assertTrue(be.getItem(0).getCount()==12,"Water lost contents");level.setBlock(water,Blocks.AIR.defaultBlockState(),3);clearDrops(h,root);level.explode(null,root.getX()+1,root.getY()+1.5,root.getZ()+.3,3,Level.ExplosionInteraction.TNT);
            for(int i=0;i<4;i++)h.assertTrue(!level.getBlockState(cell(root,i,Direction.NORTH)).is(block()),"Explosion left cabinet fragment");h.assertTrue(drops(h,root,Items.STRING)==12&&drops(h,root,ModItems.YARN_CABINET.get())==1,"Explosion duplicated/lost contents");h.succeed();});}
}
