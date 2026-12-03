package com.stardew.craft.gametest;

import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.JojaJoinSignBlock;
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

@GameTestHolder("stardewcraft_joja_sign")
@PrefixGameTestTemplate(false)
public final class JojaJoinSignGameTests {
    private static JojaJoinSignBlock block(){return (JojaJoinSignBlock)ModBlocks.JOJA_JOIN_SIGN.get();}
    private static BlockPos prepare(GameTestHelper h) {
        for(int x=1;x<17;x++)for(int z=1;z<17;z++)for(int y=0;y<6;y++)h.getLevel().setBlock(h.absolutePos(new BlockPos(x,y,z)),y==0?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState(),3);
        var pos=h.absolutePos(new BlockPos(8,1,8));drops(h,pos).forEach(ItemEntity::discard);return pos;
    }
    private static Player player(GameTestHelper h,BlockPos pos,Direction facing,ItemStack stack) {
        var p=PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);p.setPos(Vec3.atCenterOf(pos.relative(facing,4)));p.setYRot(facing.getOpposite().toYRot());p.setItemInHand(InteractionHand.MAIN_HAND,stack);return p;
    }
    private static BlockPlaceContext context(Player p,BlockPos pos){return new BlockPlaceContext(new UseOnContext(p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atBottomCenterOf(pos),Direction.UP,pos.below(),false)));}
    private static void place(GameTestHelper h,BlockPos pos,Direction facing,ItemStack stack) {
        var p=player(h,pos,facing,stack);h.assertTrue(((BlockItem)stack.getItem()).place(context(p,pos)).consumesAction(),"Sign placement failed");
    }
    private static List<ItemEntity> drops(GameTestHelper h,BlockPos pos){return h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(pos).inflate(8),e->e.getItem().is(ModItems.JOJA_JOIN_SIGN.get()));}
    private static BlockPos cell(BlockPos root,int i,Direction f){return root.offset(JojaJoinSignBlock.rotateOffset(JojaJoinSignBlock.localOffset(i),f));}
    private static void whole(GameTestHelper h,BlockPos root,Direction f){int count=0;
        for(int i=0;i<4;i++){var p=cell(root,i,f);var state=h.getLevel().getBlockState(p);h.assertTrue(state.is(block())&&state.getValue(JojaJoinSignBlock.CELL)==i&&state.getValue(JojaJoinSignBlock.FACING)==f,"Wrong sign part");h.assertTrue(root.equals(block().findMainPos(h.getLevel(),p,state)),"Wrong sign owner");
            var b=state.getCollisionShape(h.getLevel(),p).bounds();h.assertTrue(b.minX>=0&&b.minY>=0&&b.minZ>=0&&b.maxX<=1&&b.maxY<=1&&b.maxZ<=1,"Collision exceeds cell");if(h.getLevel().getBlockEntity(p)!=null)count++;}
        h.assertTrue(count==1,"Missing/duplicate sign BE");}
    @GameTest(templateNamespace="stardewcraft_joja_sign",template="ring_utilities")
    public static void fourFacingsEveryPartSurvivalRecovery(GameTestHelper h){
        for(var f:Direction.Plane.HORIZONTAL)for(int i=0;i<4;i++){
            var root=prepare(h);place(h,root,f,new ItemStack(ModItems.JOJA_JOIN_SIGN.get()));whole(h,root,f);
            var p=player(h,root,f,ItemStack.EMPTY);var c=cell(root,i,f);var state=h.getLevel().getBlockState(c);
            h.assertTrue(state.getDestroyProgress(p,h.getLevel(),c)>0&&p.hasCorrectToolForDrops(state),"Hand cannot recover sign");block().playerWillDestroy(h.getLevel(),c,state,p);h.getLevel().destroyBlock(c,true);
            h.assertTrue(drops(h,root).size()==1&&com.stardew.craft.port.PortJava.getFirst(drops(h,root)).getItem().getCount()==1,"Wrong drop count");for(var target:block().placementPositions(root,f))h.assertTrue(h.getLevel().isEmptyBlock(target),"Orphan sign part");
        }h.succeed();}
    @GameTest(templateNamespace="stardewcraft_joja_sign",template="ring_utilities")
    public static void rejectedPlacementAndAdjacentSupportIsolation(GameTestHelper h){
        for(int scenario=0;scenario<4;scenario++){
            var root=prepare(h);var bad=scenario==2?root.east().below():root.east().above();
            if(scenario<3)h.getLevel().setBlock(bad,scenario==0?Blocks.CHEST.defaultBlockState():scenario==1?Blocks.WATER.defaultBlockState():Blocks.AIR.defaultBlockState(),3);
            var mob=scenario==3?net.minecraft.world.entity.EntityType.COW.create(h.getLevel()):null;if(mob!=null){mob.setPos(Vec3.atBottomCenterOf(root));h.getLevel().addFreshEntity(mob);}
            var stack=new ItemStack(ModItems.JOJA_JOIN_SIGN.get());var p=player(h,root,Direction.NORTH,stack);h.assertTrue(!((BlockItem)stack.getItem()).place(context(p,root)).consumesAction()&&stack.getCount()==1,"Rejected placement consumed item");if(mob!=null)mob.discard();
        }
        var root=prepare(h);var next=root.east(2);place(h,root,Direction.NORTH,new ItemStack(ModItems.JOJA_JOIN_SIGN.get()));place(h,next,Direction.NORTH,new ItemStack(ModItems.JOJA_JOIN_SIGN.get()));h.getLevel().destroyBlock(root.east().below(),true);
        h.assertTrue(drops(h,root).size()==1,"Lost support duplicated/lost sign");whole(h,next,Direction.NORTH);for(var c:block().placementPositions(root,Direction.NORTH))h.assertTrue(h.getLevel().isEmptyBlock(c),"Lost support left fragments");h.succeed();}
    @GameTest(templateNamespace="stardewcraft_joja_sign",template="ring_utilities")
    public static void readingAllPartsAndCreativeRemoval(GameTestHelper h){
        var root=prepare(h);place(h,root,Direction.NORTH,new ItemStack(ModItems.JOJA_JOIN_SIGN.get()));var messages=new ArrayList<String>();
        var p=new net.minecraftforge.common.util.FakePlayer(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"Sign reader")){
            @Override public void displayClientMessage(net.minecraft.network.chat.Component text,boolean overlay){messages.add(text.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t?t.getKey():text.getString());}
        };
        for(int i=0;i<4;i++){var c=cell(root,i,Direction.NORTH);PortBlockInteraction.stateUseWithoutItem(h.getLevel().getBlockState(c), h.getLevel(),p,new BlockHitResult(Vec3.atCenterOf(c),Direction.NORTH,c,false));}
        h.assertTrue(messages.size()==4&&messages.stream().allMatch("block.stardewcraft.joja_join_sign.read"::equals),"Part click did not read sign");
        p.gameMode.changeGameModeForPlayer(GameType.CREATIVE);var c=cell(root,3,Direction.NORTH);block().playerWillDestroy(h.getLevel(),c,h.getLevel().getBlockState(c),p);h.getLevel().destroyBlock(c,false);h.assertTrue(drops(h,root).isEmpty(),"Creative sign drop");h.succeed();}
    @GameTest(templateNamespace="stardewcraft_joja_sign",template="ring_utilities",timeoutTicks=80)
    public static void flowingWaterExplosionAndAxeProperties(GameTestHelper h){
        var root=prepare(h);place(h,root,Direction.NORTH,new ItemStack(ModItems.JOJA_JOIN_SIGN.get()));var state=h.getLevel().getBlockState(root);var p=player(h,root,Direction.NORTH,ItemStack.EMPTY);var hand=state.getDestroyProgress(p,h.getLevel(),root);p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_AXE));h.assertTrue(state.getDestroyProgress(p,h.getLevel(),root)>hand,"Axe does not accelerate removal");h.assertTrue(state.getPistonPushReaction()==net.minecraft.world.level.material.PushReaction.BLOCK,"Piston splits sign");
        h.getLevel().setBlock(root.north(),Blocks.WATER.defaultBlockState(),3);h.getLevel().scheduleTick(root.north(),net.minecraft.world.level.material.Fluids.WATER,1);
        h.runAfterDelay(25,()->{whole(h,root,Direction.NORTH);h.getLevel().explode(null,root.getX()+1,root.getY()+1,root.getZ()+.5,4,Level.ExplosionInteraction.TNT);h.assertTrue(drops(h,root).size()==1,"Explosion duplicated/lost sign");h.succeed();});}
}
