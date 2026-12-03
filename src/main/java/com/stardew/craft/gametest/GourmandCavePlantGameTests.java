package com.stardew.craft.gametest;

import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_gourmand_plants")
@PrefixGameTestTemplate(false)
public final class GourmandCavePlantGameTests {
    @GameTest(templateNamespace="stardewcraft_gourmand_plants",template="plant",timeoutTicks=80)
    public static void realPlacementKeepsLeavesPassableAndProtectsScenePlantFromWater(GameTestHelper h) {
        var level=h.getLevel();var block=(MapDecorStaticBlock)GingerIslandBlocks.get("ginger_gourmand_cave_plant");
        var root=h.absolutePos(new BlockPos(4,2,4));var area=new AABB(root).inflate(3);
        var player=PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);
        for(Direction facing:Direction.Plane.HORIZONTAL){
            for(int y=0;y<4;y++)level.setBlock(root.above(y),Blocks.AIR.defaultBlockState(),3);
            level.setBlock(root.below(),Blocks.STONE.defaultBlockState(),3);
            level.getEntitiesOfClass(ItemEntity.class,area).forEach(ItemEntity::discard);
            player.setPos(root.getX()+2,root.getY(),root.getZ()+2);player.setYRot(facing.getOpposite().toYRot());
            var stack=PlayerFurnitureGameTests.savedBlockStack(h, block, 1);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            var hit=new BlockHitResult(Vec3.atCenterOf(root.below()).add(0,.5,0),Direction.UP,root.below(),false);
            var context=new BlockPlaceContext(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));
            h.assertTrue(((BlockItem)stack.getItem()).place(context).consumesAction(),"Cannot place plant on a normal building floor");
            var state=level.getBlockState(root);
            h.assertTrue(stack.isEmpty()&&state.getValue(MapDecorStaticBlock.FACING)==facing,"Wrong item consumption/facing");
            h.assertTrue(block.placementPositions(root,facing).size()==1&&level.getBlockState(root.above()).isAir(),"Foliage reserves upper building cells");
            h.assertTrue(state.getCollisionShape(level,root).isEmpty(),"Herb blocks the player");
            h.assertTrue(state.getShape(level,root).bounds().maxY<=7.0/16.0,"Selection includes crown");
            level.destroyBlock(root.below(),false);
            h.assertTrue(level.getBlockState(root).isAir(),"Plant floats after floor removal");
            h.assertTrue(level.getEntitiesOfClass(ItemEntity.class,area).isEmpty(),"Floor removal minted a scene plant");
        }
        level.getEntitiesOfClass(ItemEntity.class,area).forEach(ItemEntity::discard);
        level.setBlock(root.below(),Blocks.STONE.defaultBlockState(),3);
        level.setBlock(root,block.defaultBlockState(),3);
        level.setBlock(root.above(),Blocks.WATER.defaultBlockState(),3);
        level.scheduleTick(root.above(),Fluids.WATER,1);
        h.runAfterDelay(20,()->{
            h.assertTrue(level.getBlockState(root).is(block)&&level.getFluidState(root).isEmpty(),"Water replaced or waterlogged scene plant");
            h.assertTrue(level.getEntitiesOfClass(ItemEntity.class,area).isEmpty(),"Water duplicated plant item");
            h.succeed();
        });
    }
}
