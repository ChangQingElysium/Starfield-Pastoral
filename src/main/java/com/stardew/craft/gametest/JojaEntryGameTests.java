package com.stardew.craft.gametest;

import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.JojaEntryBlock;
import com.stardew.craft.item.ModItems;
import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import com.stardew.craft.port.PortBlockInteraction;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import net.minecraftforge.gametest.*;
import java.util.*;

@GameTestHolder("stardewcraft_joja_entry")
@PrefixGameTestTemplate(false)
public final class JojaEntryGameTests {
    private static JojaEntryBlock block(){return (JojaEntryBlock)ModBlocks.JOJA_ENTRY.get();}
    private static BlockPos prepare(GameTestHelper h){
        for(int x=1;x<17;x++)for(int z=1;z<17;z++)for(int y=0;y<6;y++)h.getLevel().setBlock(h.absolutePos(new BlockPos(x,y,z)),y==0?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState(),3);
        var pos=h.absolutePos(new BlockPos(8,1,8));drops(h,pos).forEach(ItemEntity::discard);return pos;
    }
    private static Player player(GameTestHelper h,BlockPos pos,Direction facing,ItemStack stack){var p=PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);p.setPos(Vec3.atCenterOf(pos.relative(facing,4)));p.setYRot(facing.getOpposite().toYRot());p.setItemInHand(InteractionHand.MAIN_HAND,stack);return p;}
    private static BlockPlaceContext context(Player p,BlockPos pos){return new BlockPlaceContext(new UseOnContext(p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atBottomCenterOf(pos),Direction.UP,pos.below(),false)));}
    private static void place(GameTestHelper h,BlockPos pos,Direction facing){var stack=new ItemStack(ModItems.JOJA_ENTRY.get());var p=player(h,pos,facing,stack);h.assertTrue(((BlockItem)stack.getItem()).place(context(p,pos)).consumesAction(),"Door placement failed");}
    private static List<ItemEntity> drops(GameTestHelper h,BlockPos pos){return h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(8),e->e.getItem().is(ModItems.JOJA_ENTRY.get()));}
    private static BlockPos cell(BlockPos root,int i,Direction f){return root.offset(JojaEntryBlock.rotateOffset(JojaEntryBlock.offset(i),f));}
    private static void whole(GameTestHelper h,BlockPos root,Direction f,boolean open){int bes=0;for(int i=0;i<4;i++){var p=cell(root,i,f);var s=h.getLevel().getBlockState(p);h.assertTrue(s.is(block())&&s.getValue(JojaEntryBlock.CELL)==i&&s.getValue(JojaEntryBlock.OPEN)==open&&s.getValue(JojaEntryBlock.FACING)==f,"Wrong door cell");h.assertTrue(root.equals(block().findMainPos(h.getLevel(),p,s)),"Wrong door owner");for(var b:s.getCollisionShape(h.getLevel(),p).toAabbs())h.assertTrue(b.minX>=0&&b.minY>=0&&b.minZ>=0&&b.maxX<=1&&b.maxY<=1&&b.maxZ<=1,"Collision leaves its cell");if(h.getLevel().getBlockEntity(p)!=null)bes++;}h.assertTrue(bes==1,"Wrong BE count");}
    @GameTest(templateNamespace="stardewcraft_joja_entry",template="ring_utilities")
    public static void fourFacingsBothStatesEveryPartRecovery(GameTestHelper h){
        for(var f:Direction.Plane.HORIZONTAL)for(boolean open:new boolean[]{false,true})for(int i=0;i<4;i++){
            var root=prepare(h);place(h,root,f);h.assertTrue(block().setOpen(h.getLevel(),root,open,null),"Could not change door state");whole(h,root,f,open);
            var p=player(h,root,f,ItemStack.EMPTY);var c=cell(root,i,f);var state=h.getLevel().getBlockState(c);h.assertTrue(state.getDestroyProgress(p,h.getLevel(),c)>0&&p.hasCorrectToolForDrops(state),"Hand cannot recover door");block().playerWillDestroy(h.getLevel(),c,state,p);h.getLevel().destroyBlock(c,true);
            h.assertTrue(drops(h,root).size()==1&&com.stardew.craft.port.PortJava.getFirst(drops(h,root)).getItem().getCount()==1,"Wrong drop count");for(var target:block().positions(root,f,open))h.assertTrue(h.getLevel().isEmptyBlock(target),"Orphan door part");
        }h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_joja_entry",template="ring_utilities")
    public static void placementRejectsObstructionsAndUnsupportedFloor(GameTestHelper h){
        for(int scenario=0;scenario<4;scenario++){
            var root=prepare(h);var bad=scenario==2?root.east().below():root.east().above();if(scenario<3)h.getLevel().setBlock(bad,scenario==0?Blocks.CHEST.defaultBlockState():scenario==1?Blocks.WATER.defaultBlockState():Blocks.AIR.defaultBlockState(),3);
            var mob=scenario==3?net.minecraft.world.entity.EntityType.COW.create(h.getLevel()):null;if(mob!=null){mob.setPos(root.getX()+.5,root.getY(),root.getZ()+.2);h.getLevel().addFreshEntity(mob);}
            var stack=new ItemStack(ModItems.JOJA_ENTRY.get());var p=player(h,root,Direction.NORTH,stack);h.assertTrue(!((BlockItem)stack.getItem()).place(context(p,root)).consumesAction()&&stack.getCount()==1,"Rejected placement consumed item");if(mob!=null)mob.discard();
        }h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_joja_entry",template="ring_utilities")
    public static void openPassageAndSweepProtection(GameTestHelper h){
        var root=prepare(h);place(h,root,Direction.NORTH);
        // Full standing-player box clears threshold/header and remains centred between open leaves.
        var passage=new AABB(root.getX()+.7,root.getY()+.0625,root.getZ()-.5,root.getX()+1.3,root.getY()+1.8625,root.getZ()+1.5);
        h.assertTrue(!h.getLevel().noCollision(passage),"Closed door has no blocking collision");
        h.assertTrue(block().setOpen(h.getLevel(),root,true,null)&&h.getLevel().noCollision(passage),"Open door prevents normal player passage");
        var cow=net.minecraft.world.entity.EntityType.COW.create(h.getLevel());cow.setPos(root.getX()+1,root.getY()+.0625,root.getZ()+.5);h.getLevel().addFreshEntity(cow);
        h.assertTrue(!block().setOpen(h.getLevel(),root,false,null),"Door closed through entity");whole(h,root,Direction.NORTH,true);cow.discard();h.assertTrue(block().setOpen(h.getLevel(),root,false,null),"Door stayed blocked after entity left");
        cow=net.minecraft.world.entity.EntityType.COW.create(h.getLevel());cow.setPos(root.getX()+1,root.getY()+.0625,root.getZ()+.7);h.getLevel().addFreshEntity(cow);h.assertTrue(!block().setOpen(h.getLevel(),root,true,null),"Door opened through entity");cow.discard();h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_joja_entry",template="ring_utilities")
    public static void oneCellDepthAndNeighborIsolation(GameTestHelper h){
        var root=prepare(h);place(h,root,Direction.NORTH);var next=root.east(2);place(h,next,Direction.NORTH);
        var chest=root.south();h.getLevel().setBlock(chest,Blocks.CHEST.defaultBlockState(),3);var be=(net.minecraft.world.level.block.entity.ChestBlockEntity)h.getLevel().getBlockEntity(chest);be.setItem(0,new ItemStack(Items.DIAMOND,7));
        h.assertTrue(block().setOpen(h.getLevel(),root,true,null),"Unnecessarily reserves rear block");whole(h,next,Direction.NORTH,false);h.assertTrue(be.getItem(0).getCount()==7&&h.getLevel().getBlockEntity(chest)==be,"Rear contents changed");
        h.getLevel().destroyBlock(root.east().below(),true);h.assertTrue(drops(h,root).size()==1,"Support loss lost or duplicated door");whole(h,next,Direction.NORTH,false);for(var p:block().positions(root,Direction.NORTH,true))h.assertTrue(h.getLevel().isEmptyBlock(p),"Unsupported part remains");h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_joja_entry",template="ring_utilities")
    public static void clickAnyPartCreativeAndPickaxe(GameTestHelper h){
        var root=prepare(h);place(h,root,Direction.NORTH);var p=player(h,root,Direction.NORTH,ItemStack.EMPTY);
        for(int i=0;i<4;i++){var c=cell(root,i,Direction.NORTH);PortBlockInteraction.stateUseWithoutItem(h.getLevel().getBlockState(c), h.getLevel(),p,new BlockHitResult(Vec3.atCenterOf(c),Direction.NORTH,c,false));whole(h,root,Direction.NORTH,i%2==0);}
        var s=h.getLevel().getBlockState(root);var hand=s.getDestroyProgress(p,h.getLevel(),root);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_PICKAXE));h.assertTrue(s.getDestroyProgress(p,h.getLevel(),root)>hand,"Pickaxe does not accelerate removal");h.assertTrue(s.getPistonPushReaction()==net.minecraft.world.level.material.PushReaction.BLOCK,"Piston may split door");
        p=new net.minecraftforge.common.util.FakePlayer(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"Door creative"));((net.minecraftforge.common.util.FakePlayer)p).gameMode.changeGameModeForPlayer(GameType.CREATIVE);h.assertTrue(p.isCreative(),"Creative fixture is not creative");var c=cell(root,3,Direction.NORTH);block().playerWillDestroy(h.getLevel(),c,h.getLevel().getBlockState(c),p);h.getLevel().destroyBlock(c,false);h.assertTrue(drops(h,root).isEmpty(),"Creative removal dropped door");h.succeed();
    }
    @GameTest(templateNamespace="stardewcraft_joja_entry",template="ring_utilities",timeoutTicks=80)
    public static void redstoneOpensAndClosesAllParts(GameTestHelper h){
        var root=prepare(h);place(h,root,Direction.NORTH);var signal=root.east().above().east();h.getLevel().setBlock(signal,Blocks.REDSTONE_BLOCK.defaultBlockState(),3);
        h.runAfterDelay(5,()->{whole(h,root,Direction.NORTH,true);h.assertTrue(h.getLevel().getBlockState(root).getValue(JojaEntryBlock.POWERED),"Missing powered state");h.getLevel().removeBlock(signal,false);});
        h.runAfterDelay(12,()->{whole(h,root,Direction.NORTH,false);h.assertTrue(!h.getLevel().getBlockState(root).getValue(JojaEntryBlock.POWERED),"Stale powered state");h.succeed();});
    }
    @GameTest(templateNamespace="stardewcraft_joja_entry",template="ring_utilities",timeoutTicks=80)
    public static void flowingWaterAndExplosion(GameTestHelper h){var root=prepare(h);place(h,root,Direction.NORTH);h.getLevel().setBlock(root.north(),Blocks.WATER.defaultBlockState(),3);h.getLevel().scheduleTick(root.north(),net.minecraft.world.level.material.Fluids.WATER,1);h.runAfterDelay(25,()->{whole(h,root,Direction.NORTH,false);h.getLevel().removeBlock(root.north(),false);h.getLevel().explode(null,root.getX()+1,root.getY()+1,root.getZ()+.5,5,Level.ExplosionInteraction.TNT);h.assertTrue(drops(h,root).size()==1,"Explosion lost or duplicated door");h.succeed();});}
}
