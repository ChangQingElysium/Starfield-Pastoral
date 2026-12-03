package com.stardew.craft.gametest;

import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

@GameTestHolder("stardewcraft_iridium_anchor")
@PrefixGameTestTemplate(false)
public final class IridiumWallAnchorGameTests {
    @GameTest(templateNamespace = "stardewcraft_iridium_anchor", template = "empty")
    public static void chainHangsAcrossWaterlineAndDropsOnce(GameTestHelper h) {
        var level = h.getLevel();
        var block = ModBlocks.IRIDIUM_WALL_ANCHOR.get();
        var player = PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);
        BlockPos top = h.absolutePos(new BlockPos(2, 4, 2));
        BlockPos bottom = top.below();
        for (Direction face : Direction.Plane.HORIZONTAL) {
            BlockPos wall = top.relative(face.getOpposite());
            level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(bottom, Blocks.STONE.defaultBlockState());
            var stack = new ItemStack(block, 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var hit = new BlockHitResult(Vec3.atCenterOf(wall).relative(face, .5), face, wall, false);
            var use = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(!stack.useOn(use).consumesAction() && stack.getCount() == 2 && level.isEmptyBlock(top),
                    "Blocked anchor consumed the chain cell or an item");
            level.setBlockAndUpdate(bottom, Blocks.WATER.defaultBlockState());
            h.assertTrue(stack.useOn(use).consumesAction() && stack.getCount() == 1, "Wall placement failed");
            var chain = level.getBlockState(top);
            var anchor = level.getBlockState(bottom);
            h.assertTrue(chain.is(block) && chain.getValue(DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER
                    && chain.getValue(HORIZONTAL_FACING) == face && !chain.getValue(WATERLOGGED)
                    && anchor.is(block) && anchor.getValue(WATERLOGGED)
                    && anchor.getValue(DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER, "Bad facing, halves or waterline");
            if (face == Direction.EAST) level.destroyBlock(bottom, true);
            else if (face == Direction.WEST) level.destroyBlock(top, true);
            else level.removeBlock(wall, false);
            h.assertTrue(level.isEmptyBlock(top) && level.getBlockState(bottom).is(Blocks.WATER),
                    "Removal left an orphan or drained water");
            var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(bottom).inflate(2),
                    item -> item.getItem().is(block.asItem()));
            h.assertTrue(drops.stream().mapToInt(item -> item.getItem().getCount()).sum() == 1, "Expected one complete anchor");
            drops.forEach(ItemEntity::discard);
            level.removeBlock(wall, false);
        }
        h.succeed();
    }
}
