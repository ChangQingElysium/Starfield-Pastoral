package com.stardew.craft.gametest;

import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.entity.seat.SofaSeatEntity;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.gingerisland.IslandExteriorRockBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_builder_feedback")
@PrefixGameTestTemplate(false)
public final class BuilderFeedbackGameTests {
    @GameTest(templateNamespace="stardewcraft_exterior_rock", template="empty", timeoutTicks=100)
    public static void roofsPlaceBetweenNeighboursAndChairLeavesHeadroom(GameTestHelper h) {
        var level=h.getLevel();var root=h.absolutePos(new BlockPos(5,3,5));
        var player=PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);
        player.setPos(root.getX()+4,root.getY(),root.getZ()+4);
        for(String kind:new String[]{"slope","eave","corner","ridge"}) for(Direction facing:Direction.Plane.HORIZONTAL) {
            var block=(MapDecorStaticBlock)GingerIslandBlocks.get("ginger_farm_thatch_"+kind);
            for(Direction neighbour:Direction.values()) level.setBlock(root.relative(neighbour),Blocks.STONE.defaultBlockState(),3);
            level.setBlock(root,Blocks.AIR.defaultBlockState(),3);
            player.setYRot(facing.getOpposite().toYRot());
            var stack=new ItemStack(block);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            var hit=new BlockHitResult(Vec3.atCenterOf(root.below()).add(0,.5,0),Direction.UP,root.below(),false);
            var context=new BlockPlaceContext(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));
            h.assertTrue(((BlockItem)stack.getItem()).place(context).consumesAction(),"Roof cannot fit between neighbours: "+kind);
            h.assertTrue(block.placementPositions(root,facing).size()==1&&block.placementAnchorYOffset()==0,"Roof still reserves fringes");
            for(Direction neighbour:Direction.values()) h.assertTrue(level.getBlockState(root.relative(neighbour)).is(Blocks.STONE),"Roof replaced neighbour");
            level.setBlock(root,Blocks.AIR.defaultBlockState(),3);
        }
        for(Direction direction:Direction.values()) level.setBlock(root.relative(direction),Blocks.AIR.defaultBlockState(),3);
        var chair=GingerIslandBlocks.get("ginger_resort_beach_chair");
        level.setBlock(root,chair.defaultBlockState(),3);
        var collision=chair.defaultBlockState().getCollisionShape(level,root);
        h.assertTrue(!Shapes.joinIsNotEmpty(collision,Block.box(4,18,2,12,26,12),BooleanOp.AND),"Chair blocks seated head/view");
        h.assertTrue(Shapes.joinIsNotEmpty(collision,Block.box(4,9,4,12,11,12),BooleanOp.AND),"Seat lost solid surface");
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_exterior_rock", template="empty", timeoutTicks=100)
    public static void benchDismountAvoidsSeatAndObstructedFront(GameTestHelper h) {
        var level=h.getLevel();var root=h.absolutePos(new BlockPos(5,2,5));
        var player=PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)level.setBlock(root.offset(x,-1,z),Blocks.STONE.defaultBlockState(),3);
        var bench=ModBlocks.PARK_BENCH.get();
        for(Direction facing:Direction.Plane.HORIZONTAL) {
            for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)for(int y=0;y<4;y++)level.setBlock(root.offset(x,y,z),Blocks.AIR.defaultBlockState(),3);
            var state=bench.defaultBlockState().setValue(MapDecorStaticBlock.FACING,facing);
            level.setBlock(root,state,3);((MapDecorStaticBlock)bench).placeExtensions(level,root,state);
            // A two-high obstruction forces a different safe exit.
            level.setBlock(root.relative(facing),Blocks.STONE.defaultBlockState(),3);
            level.setBlock(root.relative(facing).above(),Blocks.STONE.defaultBlockState(),3);
            var seat=SofaSeatEntity.getOrCreate(level,root,.475);
            h.assertTrue(seat!=null&&player.startRiding(seat,true),"Could not mount bench");
            seat.positionRider(player);
            Vec3 exit=seat.getDismountLocationForPassenger(player);
            h.assertTrue(exit.distanceTo(Vec3.atBottomCenterOf(root))>.8,"Dismount still inside bench");
            h.assertTrue(level.noCollision(player,player.getDimensions(Pose.STANDING).makeBoundingBox(exit)),"Dismount clips bench/wall");
            player.stopRiding();
            h.assertTrue(level.noCollision(player,player.getDimensions(Pose.STANDING).makeBoundingBox(player.position())),
                    "Actual stopRiding left player inside the bench");
            seat.discard();
        }
        h.succeed();
    }

    @GameTest(templateNamespace="stardewcraft_exterior_rock", template="empty", timeoutTicks=100)
    public static void upperRockModulesAndStrippedPalmUseRealPlacement(GameTestHelper h) {
        var level=h.getLevel();var root=h.absolutePos(new BlockPos(5,3,5));var player=PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);
        player.setPos(root.getX()+3,root.getY(),root.getZ()+3);
        for(String kind:new String[]{"stairs","slab","inner_corner","outer_corner"})for(Direction facing:Direction.Plane.HORIZONTAL) {
            var block=(IslandExteriorRockBlock)GingerIslandBlocks.get("ginger_north_cliff_"+kind);
            level.setBlock(root,Blocks.AIR.defaultBlockState(),3);level.setBlock(root.above(),Blocks.STONE.defaultBlockState(),3);
            player.setYRot(facing.getOpposite().toYRot());
            var stack=new ItemStack(block);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            var hit=new BlockHitResult(Vec3.atBottomCenterOf(root.above()),Direction.DOWN,root.above(),false);
            h.assertTrue(((BlockItem)stack.getItem()).place(new BlockPlaceContext(new UseOnContext(player,InteractionHand.MAIN_HAND,hit))).consumesAction(),"Ceiling placement failed");
            var state=level.getBlockState(root);
            h.assertTrue(state.getValue(IslandExteriorRockBlock.HALF)==Half.TOP,"Upper placement remained bottom");
            var shape=state.getCollisionShape(level,root);
            h.assertTrue(shape.max(Direction.Axis.Y)==1,"Upper surface does not meet ceiling");
            level.setBlock(root,Blocks.AIR.defaultBlockState(),3);
        }
        for(var block:new Block[]{ModBlocks.PALM_LOG.get(),ModBlocks.PALM_WOOD.get()})for(var axis:Direction.Axis.values()) {
            level.setBlock(root,block.defaultBlockState().setValue(RotatedPillarBlock.AXIS,axis),3);
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_AXE));
            var context=new UseOnContext(player,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(root),Direction.NORTH,root,false));
            h.assertTrue(Items.IRON_AXE.useOn(context).consumesAction(),"Axe did not strip palm");
            var state=level.getBlockState(root);
            h.assertTrue(state.is(block==ModBlocks.PALM_LOG.get()?ModBlocks.STRIPPED_PALM_LOG.get():ModBlocks.STRIPPED_PALM_WOOD.get()),"Wrong stripped identity");
            h.assertTrue(state.getValue(RotatedPillarBlock.AXIS)==axis,"Stripping lost pillar axis");
        }
        h.succeed();
    }
}
