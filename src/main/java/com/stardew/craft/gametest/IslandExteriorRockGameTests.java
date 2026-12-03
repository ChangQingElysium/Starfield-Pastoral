package com.stardew.craft.gametest;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.gingerisland.IslandExteriorRockBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_exterior_rock")
@PrefixGameTestTemplate(false)
public final class IslandExteriorRockGameTests {
    @GameTest(templateNamespace="stardewcraft_exterior_rock",template="empty",timeoutTicks=100)
    public static void realPlacementPreservesAllTexturesAndStepsOccludeLikeTerrain(GameTestHelper h) {
        var level=h.getLevel();var root=h.absolutePos(new BlockPos(4,2,4));
        var player=PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);var area=new AABB(root).inflate(2);
        String[] kinds={"block","slab","stairs","inner_corner","outer_corner"};
        double[] volumes={1,.5,.75,.875,.625};
        for(int k=0;k<kinds.length;k++)for(int variant=0;variant<3;variant++)for(var facing:Direction.Plane.HORIZONTAL) {
            var block=GingerIslandBlocks.get("ginger_north_cliff_"+kinds[k]);
            level.getEntitiesOfClass(ItemEntity.class,area).forEach(ItemEntity::discard);
            level.setBlock(root,Blocks.AIR.defaultBlockState(),3);
            level.setBlock(root.east(),Blocks.AIR.defaultBlockState(),3);
            level.setBlock(root.below(),Blocks.STONE.defaultBlockState(),3);
            player.setPos(root.getX()+2,root.getY(),root.getZ()+2);player.setYRot(facing.getOpposite().toYRot());
            var stack=new ItemStack(block);PortItemData.set(stack, DataComponents.BLOCK_STATE, new com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties(java.util.Map.of("variant",Integer.toString(variant))));player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            var hit=new BlockHitResult(Vec3.atCenterOf(root.below()).add(0,.5,0),Direction.UP,root.below(),false);
            var context=new BlockPlaceContext(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));
            h.assertTrue(((BlockItem)block.asItem()).place(context).consumesAction()&&stack.isEmpty(),"Real terrain item placement failed");
            var state=level.getBlockState(root);
            if(k==0) h.assertTrue(!state.hasProperty(MapDecorStaticBlock.FACING),"Full rock still directional");
            else h.assertTrue(state.getValue(MapDecorStaticBlock.FACING)==facing,"Facing lost");
            if(block instanceof IslandExteriorRockBlock rock) h.assertTrue(rock.placementPositions(root,facing).size()==1,"Rock reserves neighbouring air");
            var boxes=state.getCollisionShape(level,root).toAabbs();double volume=0;
            for(var box:boxes)volume+=box.getXsize()*box.getYsize()*box.getZsize();
            h.assertTrue(Math.abs(volume-volumes[k])<.00001,"Step's empty space is filled by collision: "+kinds[k]);
            h.assertTrue(state.canOcclude(),"Terrain still disables occlusion");
            if(k==0) {
                h.assertTrue(state.getLightBlock(level,root)==15&&!state.propagatesSkylightDown(level,root),"Full rock leaks skylight");
                level.setBlock(root.east(),state,3);
                h.assertTrue(!Block.shouldRenderFace(state,level,root,Direction.EAST,root.east()),"Joined full-rock face not culled");
                level.setBlock(root.east(),Blocks.AIR.defaultBlockState(),3);
                h.assertTrue(Block.shouldRenderFace(state,level,root,Direction.EAST,root.east()),"Exposed rock face disappeared");
            } else h.assertTrue(state.getLightBlock(level,root)==0,"Partial rock blocks light through open space");
            h.assertTrue(new ItemStack(Items.IRON_PICKAXE).getDestroySpeed(state)>1,"Pickaxe not effective on rock");
            level.destroyBlock(root,true);
            var drops=level.getEntitiesOfClass(ItemEntity.class,area,e->e.getItem().is(block.asItem()));
            h.assertTrue(drops.stream().mapToInt(e->e.getItem().getCount()).sum()==1,"Rock duplicated/lost on break");
            h.assertTrue(PortItemData.get(com.stardew.craft.port.PortJava.getFirst(drops).getItem(), DataComponents.BLOCK_STATE).properties().get("variant")
                    .equals(Integer.toString(variant)),"Dropped rock lost reviewed pattern");
        }
        h.succeed();
    }
}
