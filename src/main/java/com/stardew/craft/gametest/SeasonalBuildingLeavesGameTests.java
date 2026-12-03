package com.stardew.craft.gametest;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.tree.StardewLeavesBlock;
import com.stardew.craft.item.catalog.StardewCatalogTab;
import com.stardew.craft.item.catalog.StardewItemCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_seasonal_building")
@PrefixGameTestTemplate(false)
public final class SeasonalBuildingLeavesGameTests {
    private SeasonalBuildingLeavesGameTests() {}
    @GameTest(templateNamespace="stardewcraft_seasonal_building",template="empty",timeoutTicks=100)
    public static void builderLeavesPlaceWaterlogStayPersistentAndDropOneIdentity(GameTestHelper h) {
        var level=h.getLevel(); var block=ModBlocks.SEASONAL_BLOSSOM_LEAVES.get();
        var player=FakePlayerFactory.getMinecraft(level);player.setGameMode(GameType.SURVIVAL);
        var stack=new ItemStack(block,8);player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var base=h.absolutePos(new BlockPos(8,3,8));player.setPos(Vec3.atBottomCenterOf(base.north(4)));
        h.assertTrue(StardewItemCatalog.tabForItem(block.asItem())==StardewCatalogTab.NATURE,"Missing Nature catalog entry");
        int index=0;
        for(Direction direction:Direction.Plane.HORIZONTAL) {
            var pos=base.offset(index++*2,0,0);level.setBlock(pos.below(),Blocks.STONE.defaultBlockState(),3);
            boolean wet=index%2==0;if(wet)level.setBlock(pos,Blocks.WATER.defaultBlockState(),3);
            player.setYRot(direction.toYRot());
            stack.useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos.below()).add(0,.5,0),Direction.UP,pos.below(),false)));
            var state=level.getBlockState(pos);
            h.assertTrue(state.is(block)&&state.getValue(LeavesBlock.PERSISTENT),"Hand-placed foliage decays or was not placed");
            h.assertTrue(state.getFluidState().is(Fluids.WATER)==wet,"Waterlogged placement differs from source water");
            h.assertTrue(state.is(BlockTags.LEAVES)&&state.is(BlockTags.MINEABLE_WITH_HOE),"Leaf/tool tags missing");
            h.assertTrue(!StardewLeavesBlock.losesLeavesInWinter(state),"Winter canopy disappears");
            h.assertTrue(state.getCollisionShape(level,pos).bounds().getSize()==1.0,"Expected one full building cube");
            h.assertTrue(state.getDestroySpeed(level,pos)==.2F,"Leaf hardness changed");
            h.assertTrue(state.getFlammability(level,pos,Direction.UP)==(wet?0:60),"Leaf fire properties missing");
            int count=Block.getDrops(state,level,pos,null).stream().filter(s->s.is(block.asItem())).mapToInt(ItemStack::getCount).sum();
            h.assertTrue(count==1,"Ordinary mining must return one building leaf");
            level.removeBlock(pos.below(),false);
            state.randomTick(level,pos,RandomSource.create(42));
            h.assertTrue(level.getBlockState(pos).is(block),"Unsupported builder foliage decayed");
        }
        h.assertTrue(stack.getCount()==4,"Placement did not consume one item each");
        player.getInventory().clearContent();h.succeed();
    }
}
