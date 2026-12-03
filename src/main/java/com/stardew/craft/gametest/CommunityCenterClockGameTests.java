package com.stardew.craft.gametest;

import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.communitycenter.block.CommunityCenterClockBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_facade_clock")
@PrefixGameTestTemplate(false)
public final class CommunityCenterClockGameTests {
    @GameTest(templateNamespace = "stardewcraft_facade_clock", template = "empty")
    public static void clockMountsCenteredOnEachWallAndComesOffInOnePiece(GameTestHelper h) {
        var level = h.getLevel();
        var center = h.absolutePos(new BlockPos(5, 4, 5));
        var block = ModBlocks.COMMUNITY_CENTER_CLOCK.get();
        var player = PortGameTests.makeMockPlayer(h, GameType.SURVIVAL);
        for (Direction face : Direction.Plane.HORIZONTAL) {
            BlockPos wall = center.relative(face.getOpposite());
            BlockPos corner = center.above().relative(face.getClockWise());
            level.setBlockAndUpdate(wall, Blocks.STONE.defaultBlockState());
            level.setBlockAndUpdate(corner, Blocks.STONE.defaultBlockState());
            player.setPos(Vec3.atCenterOf(center.relative(face, 4)));
            player.setYRot(face.getClockWise().toYRot());
            var stack = new ItemStack(block, 2);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var hit = new BlockHitResult(Vec3.atCenterOf(wall).add(Vec3.atLowerCornerOf(face.getNormal()).scale(.5)), face, wall, false);
            var use = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(!stack.useOn(use).consumesAction() && stack.getCount() == 2 && level.isEmptyBlock(center),
                    "Occupied corner was overwritten: " + face);
            level.removeBlock(corner, false);
            h.assertTrue(stack.useOn(use).consumesAction() && stack.getCount() == 1, "Wall placement failed: " + face);
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) {
                var cell = center.relative(face.getClockWise(), dx).above(dy);
                var state = level.getBlockState(cell);
                h.assertTrue(state.is(block) && state.getValue(CommunityCenterClockBlock.FACING) == face
                        && center.equals(block.findMainPos(level, cell, state)), "Broken footprint: " + cell);
                h.assertTrue((level.getBlockEntity(cell) instanceof CommunityCenterClockBlock.Movement) == cell.equals(center),
                        "Clock movement must exist only at center");
            }
            if (face.getAxis() == Direction.Axis.X) level.destroyBlock(corner, true);
            else level.removeBlock(wall, false);
            for (var cell : block.placementPositions(center, face)) h.assertTrue(level.isEmptyBlock(cell), "Orphaned clock part");
            level.removeBlock(wall, false);
        }
        h.succeed();
    }
}
