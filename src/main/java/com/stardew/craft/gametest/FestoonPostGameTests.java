package com.stardew.craft.gametest;

import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.FestoonPostBlock;
import com.stardew.craft.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_festoon")
@PrefixGameTestTemplate(false)
public final class FestoonPostGameTests {
    private static void place(GameTestHelper h, BlockPos root) {
        var level = h.getLevel();
        var player = PortGameTests.makeMockPlayer(h, net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(root.getX() + 2, root.getY(), root.getZ() + 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.DESERT_FESTOON_POST.get()));
        level.setBlockAndUpdate(root.below(), Blocks.SANDSTONE.defaultBlockState());
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(root), Direction.UP, root.below(), false);
        var context = new UseOnContext(player, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(player.getMainHandItem().useOn(context).consumesAction(), "Post item placement failed at " + root + ", column: " + java.util.stream.IntStream.range(0, 7)
                .mapToObj(y -> level.getBlockState(root.above(y)).toString()).toList());
        h.assertTrue(level.getBlockEntity(root) instanceof FestoonPostBlock.Anchor, "Missing span anchor");
        for (int dy = 0; dy < 7; dy++) {
            var state = level.getBlockState(root.above(dy));
            h.assertTrue(state.is(ModBlocks.DESERT_FESTOON_POST.get()) && state.getValue(FestoonPostBlock.SECTION) == dy,
                    "Incomplete post at section " + dy);
        }
    }

    @GameTest(templateNamespace = "stardewcraft_festoon", template = "avenue", timeoutTicks = 100)
    public static void connectedPostsLightTheWalkAndExtinguishOnDisconnect(GameTestHelper h) {
        var level = h.getLevel();
        var left = h.absolutePos(new BlockPos(2, 1, 2));
        var right = left.east(8);
        var midway = left.east(4).above(5);
        place(h, left);
        place(h, right);
        h.runAtTickTime(32, () -> {
            h.assertTrue(level.getBlockState(left.above(5)).getLightEmission(level, left.above(5)) == 15,
                    "Connected pole does not emit at the wire");
            h.assertTrue(level.isEmptyBlock(midway) && level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, midway) >= 10,
                    "Connected bulbs leave the span dark or reserve an air cell");
            level.destroyBlock(right, false);
        });
        h.runAtTickTime(66, () -> {
            h.assertTrue(level.getBlockState(left.above(5)).getLightEmission(level, left.above(5)) == 0,
                    "Disconnected pole retains its light");
            h.succeed();
        });
    }

    @GameTest(templateNamespace = "stardewcraft_festoon", template = "avenue")
    public static void playerCanCrossBuildAndRewire(GameTestHelper h) {
        var level = h.getLevel();
        var left = h.absolutePos(new BlockPos(2, 1, 2));
        var right = left.east(9);
        place(h, left);
        place(h, right);
        h.assertTrue(FestoonPostBlock.span(level, left, Direction.EAST) == 9, "Missing nine-block span");
        var walk = new AABB(left.getX()+1, left.getY(), left.getZ()+.2,
                right.getX(), left.getY()+1.8, left.getZ()+.8);
        h.assertTrue(level.noCollision(walk), "Player-sized corridor obstructed");
        for (int dx=1; dx<9; dx++) for (int y=0; y<7; y++) {
            h.assertTrue(level.isEmptyBlock(left.east(dx).above(y)), "Visual span reserved a world cell");
        }
        var middle = left.east(6);
        var decor = left.east(4);
        level.setBlockAndUpdate(decor, Blocks.BARREL.defaultBlockState());
        h.assertTrue(FestoonPostBlock.span(level, left, Direction.EAST)==9, "Ground decoration interrupted the lights");
        place(h, middle);
        place(h, middle.south(6));
        h.assertTrue(FestoonPostBlock.span(level,left,Direction.EAST)==6
                && FestoonPostBlock.span(level,middle,Direction.EAST)==3
                && FestoonPostBlock.span(level,middle,Direction.SOUTH)==6, "Nearest-post branch did not update");
        level.destroyBlock(middle.above(2), false);
        for (int dy=0; dy<7; dy++) h.assertTrue(level.isEmptyBlock(middle.above(dy)), "Broken post left an extension");
        h.assertTrue(FestoonPostBlock.span(level,left,Direction.EAST)==9, "Adjacent span did not reconnect");
        h.assertTrue(level.getBlockState(decor).is(Blocks.BARREL), "Removing post affected the road");
        level.destroyBlock(right,false);
        h.assertTrue(FestoonPostBlock.span(level,left,Direction.EAST)==0, "Removed endpoint left a span");
        h.succeed();
    }
}
