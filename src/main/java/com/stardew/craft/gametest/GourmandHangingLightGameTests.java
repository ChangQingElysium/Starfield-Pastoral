package com.stardew.craft.gametest;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.gingerisland.GingerIslandStateDecorBlock;
import com.stardew.craft.gingerisland.GourmandHangingLightBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Real BlockItem placement and neighbour/removal callbacks, in an isolated headless world. */
@GameTestHolder("stardewcraft_gourmand_lights")
@PrefixGameTestTemplate(false)
public final class GourmandHangingLightGameTests {
    @GameTest(templateNamespace="stardewcraft_gourmand_lights", template="suspension", timeoutTicks=80)
    public static void hangingLengthsOwnTheirCordsAndDropOnlyOneLamp(GameTestHelper h) {
        var level = h.getLevel();
        var lamp = (GourmandHangingLightBlock)GingerIslandBlocks.get("ginger_gourmand_hanging_globe");
        var root = h.absolutePos(new BlockPos(4, 2, 4));
        var player = PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);
        var area = new AABB(root).inflate(4);
        for (int pulse = 0; pulse < 2; pulse++) for (int size = 0; size < 2; size++) for (int length = 0; length <= 3; length++)
                for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (int y=0;y<6;y++) level.setBlock(root.above(y),Blocks.AIR.defaultBlockState(),3);
            level.getEntitiesOfClass(ItemEntity.class,area).forEach(ItemEntity::discard);
            // A temporary side support lets the player select the desired lamp height.
            level.setBlock(root.west(),Blocks.STONE.defaultBlockState(),3);
            level.setBlock(root.above(length+1),Blocks.STONE.defaultBlockState(),3);
            player.setPos(root.getX()+2,root.getY(),root.getZ()+2);
            player.setYRot(facing.getOpposite().toYRot());
            var stack = lamp.stackForVisualState(Integer.toString(size));
            player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            var hit = new BlockHitResult(Vec3.atCenterOf(root.west()).add(.5,0,0),Direction.EAST,root.west(),false);
            var context = new BlockPlaceContext(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));
            h.assertTrue(((BlockItem)stack.getItem()).place(context).consumesAction(),"Real item placement failed");
            var main = level.getBlockState(root);
            h.assertTrue(main.is(lamp) && main.getValue(GourmandHangingLightBlock.HANG)==length
                    && main.getValue(GingerIslandStateDecorBlock.VARIANT)==size
                    && main.getValue(MapDecorStaticBlock.FACING)==facing,"Wrong installed state");
            h.assertTrue(stack.isEmpty(),"Placement did not consume exactly one lamp");
            h.assertTrue(main.getValue(GourmandHangingLightBlock.PULSE)==0,"Scene rhythm leaked into manual placement");
            // Scene templates author a rhythm on the complete assembly; it is not an item variant.
            for(int dy=0;dy<=length;dy++) {
                var cell=root.above(dy);
                level.setBlock(cell,level.getBlockState(cell).setValue(GourmandHangingLightBlock.PULSE,pulse),18);
            }
            main=level.getBlockState(root);
            h.assertTrue(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), NbtUtils.writeBlockState(main))
                    .equals(main), "Block state save codec lost suspension length/size/facing/rhythm");
            var legacy=NbtUtils.writeBlockState(main);legacy.getCompound("Properties").remove("pulse");
            h.assertTrue(NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(),legacy)
                    .getValue(GourmandHangingLightBlock.PULSE)==0,"Legacy lamp has no safe default rhythm");
            for (int i=1;i<=length;i++) {
                var cell=root.above(i);var cord=level.getBlockState(cell);
                h.assertTrue(cord.is(lamp) && root.equals(lamp.findMainPos(level,cell,cord)),"Cord has no owner");
                h.assertTrue(cord.getCollisionShape(level,cell).isEmpty(),"Cord blocks player");
                h.assertTrue(cord.getLightEmission(level,cell)==0,"Cord becomes a light source");
                h.assertTrue(PortItemData.get(lamp.getCloneItemStack(level,cell,cord), DataComponents.BLOCK_STATE)
                        .properties().get("variant").equals(Integer.toString(size)),"Cord picks wrong size");
            }
            // Removal routes alternate: lamp, middle cord, top cord, or ceiling.
            if (length==0) level.destroyBlock(root,true);
            else if (length==1) level.destroyBlock(root.above(),true);
            else if (length==2) level.destroyBlock(root.above(2),true);
            else level.destroyBlock(root.above(4),false);
            for (int i=0;i<=length;i++) h.assertTrue(level.getBlockState(root.above(i)).isAir(),"Orphan suspension part");
            var drops=level.getEntitiesOfClass(ItemEntity.class,area,e->e.getItem().is(lamp.asItem()));
            h.assertTrue(drops.stream().mapToInt(e->e.getItem().getCount()).sum()==1,"Lamp duplicated or lost on removal");
            h.assertTrue(PortItemData.get(com.stardew.craft.port.PortJava.getFirst(drops).getItem(), DataComponents.BLOCK_STATE).properties()
                    .get("variant").equals(Integer.toString(size)),"Drop lost its size");
            h.assertTrue(!PortItemData.get(com.stardew.craft.port.PortJava.getFirst(drops).getItem(), DataComponents.BLOCK_STATE).properties().containsKey("pulse"),
                    "Internal rhythm became inventory state");
        }
        // An obstructed upper cell must remain intact and the inventory must not be consumed.
        level.getEntitiesOfClass(ItemEntity.class,area).forEach(ItemEntity::discard);
        for(int y=0;y<6;y++)level.setBlock(root.above(y),Blocks.AIR.defaultBlockState(),3);
        level.setBlock(root.above(3),Blocks.STONE.defaultBlockState(),3);
        level.setBlock(root.above(),Blocks.WATER.defaultBlockState(),3);
        var stack=lamp.stackForVisualState("1");player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var hit=new BlockHitResult(Vec3.atCenterOf(root.west()).add(.5,0,0),Direction.EAST,root.west(),false);
        var context=new BlockPlaceContext(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));
        h.assertTrue(!((BlockItem)stack.getItem()).place(context).consumesAction(),"Placed through water");
        h.assertTrue(stack.getCount()==1 && level.getBlockState(root).isAir()
                && level.getBlockState(root.above()).is(Blocks.WATER),"Failed placement changed world/inventory");
        // Creative removal of a cord must not fall through to the survival packed drop.
        for(int y=0;y<6;y++)level.setBlock(root.above(y),Blocks.AIR.defaultBlockState(),3);
        level.setBlock(root.above(3),Blocks.STONE.defaultBlockState(),3);
        var creative=PortGameTests.makeMockPlayer(h, GameType.CREATIVE);
        creative.setPos(root.getX()+2,root.getY(),root.getZ()+2);
        creative.setItemInHand(InteractionHand.MAIN_HAND,lamp.stackForVisualState("1"));
        context=new BlockPlaceContext(new UseOnContext(creative,InteractionHand.MAIN_HAND,hit));
        h.assertTrue(((BlockItem)lamp.asItem()).place(context).consumesAction(),"Creative suspension placement failed");
        var cord=level.getBlockState(root.above());
        lamp.playerWillDestroy(level,root.above(),cord,creative);
        level.destroyBlock(root.above(),false);
        h.assertTrue(level.getBlockState(root).isAir() && level.getBlockState(root.above(2)).isAir(),"Creative break left parts");
        h.assertTrue(level.getEntitiesOfClass(ItemEntity.class,area,e->e.getItem().is(lamp.asItem())).isEmpty(),"Creative break dropped lamp");
        h.succeed();
    }
}
