package com.stardew.craft.gametest;

import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.JojaWallSignBlock;
import com.stardew.craft.block.decor.JojaWallSignBlock.Style;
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
import net.minecraft.world.level.block.state.BlockState;
import com.stardew.craft.port.PortBlockInteraction;
import net.minecraft.world.phys.*;
import net.minecraftforge.gametest.*;
import java.util.*;

@GameTestHolder("stardewcraft_joja_sign")
@PrefixGameTestTemplate(false)
public final class JojaWallSignGameTests {
    private static JojaWallSignBlock block(){return (JojaWallSignBlock)ModBlocks.JOJA_WALL_SIGN.get();}
    private static BlockPos cell(BlockPos root,Direction f,Style style,int i){return root.offset(JojaWallSignBlock.rotateOffset(JojaWallSignBlock.offset(style,i),f));}
    private static BlockPos prepare(GameTestHelper h,Direction f){
        for(int x=1;x<17;x++)for(int z=1;z<17;z++)for(int y=0;y<6;y++)h.getLevel().setBlock(h.absolutePos(new BlockPos(x,y,z)),y==0?Blocks.STONE.defaultBlockState():Blocks.AIR.defaultBlockState(),3);
        var root=h.absolutePos(new BlockPos(8,1,8));for(int x=0;x<6;x++)for(int y=0;y<2;y++)h.getLevel().setBlock(root.offset(JojaWallSignBlock.rotateOffset(new BlockPos(x,y,1),f)),Blocks.STONE.defaultBlockState(),3);drops(h,root).forEach(ItemEntity::discard);return root;
    }
    private static Player player(GameTestHelper h,BlockPos root,Direction f,ItemStack stack){var p=PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);p.setPos(Vec3.atCenterOf(root.relative(f,4)));p.setItemInHand(InteractionHand.MAIN_HAND,stack);return p;}
    private static BlockPlaceContext context(Player p,BlockPos root,Direction f){var wall=root.relative(f.getOpposite());return new BlockPlaceContext(new UseOnContext(p,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(wall).add(Vec3.atLowerCornerOf(f.getNormal()).scale(.5)),f,wall,false)));}
    private static ItemStack stack(Style style){var stack=new ItemStack(ModItems.JOJA_WALL_SIGN.get());JojaWallSignBlock.setItemStyle(stack,style);return stack;}
    private static void place(GameTestHelper h,BlockPos root,Direction f,ItemStack stack){var p=player(h,root,f,stack);h.assertTrue(((BlockItem)stack.getItem()).place(context(p,root,f)).consumesAction(),"Wall sign placement failed "+f);}
    private static List<ItemEntity> drops(GameTestHelper h,BlockPos p){return h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(p).inflate(8),e->e.getItem().is(ModItems.JOJA_WALL_SIGN.get()));}
    private static void whole(GameTestHelper h,BlockPos root,Direction f,Style style){int entities=0;
        for(int i=0;i<style.cells();i++){var pos=cell(root,f,style,i);var s=h.getLevel().getBlockState(pos);h.assertTrue(s.is(block())&&s.getValue(JojaWallSignBlock.CELL)==i&&s.getValue(JojaWallSignBlock.STYLE)==style,"Wrong cell/style");h.assertTrue(root.equals(block().findMainPos(h.getLevel(),pos,s)),"Wrong owner");
            var shape=s.getCollisionShape(h.getLevel(),pos);if(style==Style.SLOGAN)h.assertTrue(shape.isEmpty(),"Paint has solid collision");else{var b=shape.bounds();h.assertTrue(b.minX>=0&&b.minY>=0&&b.minZ>=0&&b.maxX<=1&&b.maxY<=1&&b.maxZ<=1,"Collision exceeds cell");}if(h.getLevel().getBlockEntity(pos)!=null)entities++;}h.assertTrue(entities==1,"Wrong BE count");}
    @GameTest(templateNamespace="stardewcraft_joja_sign",template="ring_utilities")
    public static void allStylesFacingsAndPartsRetainStyleOnRecovery(GameTestHelper h){
        for(var f:Direction.Plane.HORIZONTAL)for(var style:Style.values())for(int i=0;i<style.cells();i++){
            var root=prepare(h,f);place(h,root,f,stack(style));whole(h,root,f,style);var p=player(h,root,f,ItemStack.EMPTY);var c=cell(root,f,style,i);var s=h.getLevel().getBlockState(c);h.assertTrue(JojaWallSignBlock.itemStyle(block().getCloneItemStack(h.getLevel(),c,s))==style,"Pick block lost style");h.assertTrue(s.getDestroyProgress(p,h.getLevel(),c)>0&&p.hasCorrectToolForDrops(s),"Hand recovery fails");block().playerWillDestroy(h.getLevel(),c,s,p);h.getLevel().destroyBlock(c,true);
            var drops=drops(h,root);h.assertTrue(drops.size()==1&&com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount()==1&&JojaWallSignBlock.itemStyle(com.stardew.craft.port.PortJava.getFirst(drops).getItem())==style,"Lost/duplicated/wrong style drop");for(var pos:block().positions(root,f,style))h.assertTrue(h.getLevel().isEmptyBlock(pos),"Orphan sign");var copy=com.stardew.craft.port.PortJava.getFirst(drops).getItem().copy();com.stardew.craft.port.PortJava.getFirst(drops).discard();place(h,root,f,copy);whole(h,root,f,style);h.getLevel().removeBlock(root,false);
        }h.succeed();}
    @GameTest(templateNamespace="stardewcraft_joja_sign",template="ring_utilities")
    public static void expandShrinkAndBlockedChangesPreserveBothLayouts(GameTestHelper h){
        var f=Direction.NORTH;var root=prepare(h,f);place(h,root,f,stack(Style.STORE));
        for(var obstacle:List.of(Blocks.CHEST,Blocks.WATER,Blocks.GRASS)){
            var bad=root.east(4).above();h.getLevel().setBlock(bad,obstacle.defaultBlockState(),2|16);if(h.getLevel().getBlockEntity(bad)instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest)chest.setItem(0,new ItemStack(Items.DIAMOND,7));
            h.assertTrue(!block().setStyle(h.getLevel(),root,Style.FRESH,null)&&h.getLevel().getBlockState(bad).is(obstacle),"Switch overwrote external cell");whole(h,root,f,Style.STORE);if(h.getLevel().getBlockEntity(bad)instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest){h.assertTrue(chest.getItem(0).getCount()==7,"Switch lost inventory");chest.clearContent();}h.getLevel().setBlock(bad,Blocks.AIR.defaultBlockState(),2|16);
        }
        for(var style:List.of(Style.FRESH,Style.SLOGAN,Style.STORE)){h.assertTrue(block().setStyle(h.getLevel(),root,style,null),"Clear switch failed");whole(h,root,f,style);for(int x=0;x<6;x++)for(int y=0;y<2;y++){var c=root.offset(x,y,0);if(!block().positions(root,f,style).contains(c))h.assertTrue(h.getLevel().isEmptyBlock(c),"Switch left obsolete cell");}}
        h.assertTrue(drops(h,root).isEmpty(),"Changing style generated items");h.succeed();}
    @GameTest(templateNamespace="stardewcraft_joja_sign",template="ring_utilities")
    public static void supportAndPermissionChangesAreAtomic(GameTestHelper h){
        var root=prepare(h,Direction.NORTH);place(h,root,Direction.NORTH,stack(Style.STORE));var missing=root.offset(4,1,1);h.getLevel().removeBlock(missing,false);
        h.assertTrue(!block().setStyle(h.getLevel(),root,Style.FRESH,null),"Missing wall anchor accepted");whole(h,root,Direction.NORTH,Style.STORE);h.getLevel().setBlock(missing,Blocks.STONE.defaultBlockState(),3);
        var visitor=PortGameTests.makeMockPlayer(h, GameType.ADVENTURE);GameType.ADVENTURE.updatePlayerAbilities(visitor.getAbilities());h.assertTrue(!block().setStyle(h.getLevel(),root,Style.FRESH,visitor),"Adventure changed furniture");
        block().setStyle(h.getLevel(),root,Style.FRESH,null);h.getLevel().removeBlock(root.offset(2,1,1),false);whole(h,root,Direction.NORTH,Style.FRESH);h.getLevel().removeBlock(missing,false);
        h.assertTrue(drops(h,root).size()==1,"Missing support did not drop once");for(var c:block().positions(root,Direction.NORTH,Style.FRESH))h.assertTrue(h.getLevel().isEmptyBlock(c),"Support loss left pieces");h.succeed();}
    @GameTest(templateNamespace="stardewcraft_joja_sign",template="ring_utilities")
    public static void itemSelectionPlacementRejectionAndEntityClearance(GameTestHelper h){
        var root=prepare(h,Direction.NORTH);var stack=stack(Style.STORE);var p=player(h,root,Direction.NORTH,stack);p.setShiftKeyDown(true);stack.getItem().use(h.getLevel(),p,InteractionHand.MAIN_HAND);h.assertTrue(JojaWallSignBlock.itemStyle(stack)==Style.FRESH&&stack.getCount()==1,"Air style selection failed");
        h.getLevel().setBlock(root.east(4),Blocks.WATER.defaultBlockState(),3);h.assertTrue(!((BlockItem)stack.getItem()).place(context(p,root,Direction.NORTH)).consumesAction()&&stack.getCount()==1,"Wet placement consumed item");h.getLevel().setBlock(root.east(4),Blocks.AIR.defaultBlockState(),3);
        place(h,root,Direction.NORTH,stack(Style.SLOGAN));var mob=net.minecraft.world.entity.EntityType.COW.create(h.getLevel());mob.setPos(root.getX()+1.5,root.getY(),root.getZ()+.8);h.getLevel().addFreshEntity(mob);
        h.assertTrue(!block().setStyle(h.getLevel(),root,Style.FRESH,null),"Solid sign grew through entity in decal cell");whole(h,root,Direction.NORTH,Style.SLOGAN);mob.discard();h.assertTrue(block().setStyle(h.getLevel(),root,Style.FRESH,null),"Cleared entity still blocks");h.succeed();}
    @GameTest(templateNamespace="stardewcraft_joja_sign",template="ring_utilities",timeoutTicks=80)
    public static void waterAndExplosionPreserveSelectedStyle(GameTestHelper h){
        var root=prepare(h,Direction.NORTH);place(h,root,Direction.NORTH,stack(Style.SLOGAN));h.getLevel().setBlock(root.north(),Blocks.WATER.defaultBlockState(),3);h.getLevel().scheduleTick(root.north(),net.minecraft.world.level.material.Fluids.WATER,1);
        h.runAfterDelay(25,()->{whole(h,root,Direction.NORTH,Style.SLOGAN);h.getLevel().explode(null,root.getX()+2,root.getY()+.5,root.getZ()+.5,4,Level.ExplosionInteraction.TNT);h.assertTrue(drops(h,root).size()==1&&JojaWallSignBlock.itemStyle(com.stardew.craft.port.PortJava.getFirst(drops(h,root)).getItem())==Style.SLOGAN,"Explosion lost style or duplicate drop");h.succeed();});}
    @GameTest(templateNamespace="stardewcraft_joja_sign",template="ring_utilities")
    public static void neighboringRootsAndCreativeRemovalAreIsolated(GameTestHelper h){
        var root=prepare(h,Direction.NORTH);place(h,root,Direction.NORTH,stack(Style.STORE));place(h,root.east(3),Direction.NORTH,stack(Style.STORE));h.assertTrue(!block().setStyle(h.getLevel(),root,Style.SLOGAN,null),"Switch claimed adjacent sign");
        var p=PortGameTests.makeMockPlayer(h, GameType.CREATIVE);var c=root.east();block().playerWillDestroy(h.getLevel(),c,h.getLevel().getBlockState(c),p);h.getLevel().destroyBlock(c,false);h.assertTrue(drops(h,root).isEmpty(),"Creative sign drop");whole(h,root.east(3),Direction.NORTH,Style.STORE);h.succeed();}
    @GameTest(templateNamespace="stardewcraft_joja_sign",template="ring_utilities")
    public static void clickSwitchAndReadingUseTheCurrentRootStyle(GameTestHelper h){
        var root=prepare(h,Direction.NORTH);place(h,root,Direction.NORTH,stack(Style.STORE));var messages=new ArrayList<String>();
        var p=new net.minecraftforge.common.util.FakePlayer(h.getLevel(),new com.mojang.authlib.GameProfile(UUID.randomUUID(),"Wall sign")){
            @Override public void displayClientMessage(net.minecraft.network.chat.Component text,boolean overlay){if(text.getContents()instanceof net.minecraft.network.chat.contents.TranslatableContents t)messages.add(t.getKey());}
        };p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        for(var style:Style.values()){
            whole(h,root,Direction.NORTH,style);var c=cell(root,Direction.NORTH,style,style.cells()-1);var hit=new BlockHitResult(Vec3.atCenterOf(c),Direction.NORTH,c,false);
            p.setShiftKeyDown(false);PortBlockInteraction.stateUseWithoutItem(h.getLevel().getBlockState(c), h.getLevel(),p,hit);h.assertTrue(com.stardew.craft.port.PortJava.getLast(messages).equals("block.stardewcraft.joja_wall_sign.read."+style.getSerializedName()),"Read wrong style");
            p.setShiftKeyDown(true);PortBlockInteraction.stateUseWithoutItem(h.getLevel().getBlockState(c), h.getLevel(),p,hit);whole(h,root,Direction.NORTH,style.next());
        }h.succeed();}

}
