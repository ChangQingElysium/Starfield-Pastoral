package com.stardew.craft.gametest;

import com.stardew.craft.port.PortGameTests;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.FurnitureStyle;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.decor.MapDecorWallThinBlock;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.StyledFurnitureBlockItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Kitchen style variants survive placement, breaking and pick-block, and stay one cell. */
@GameTestHolder("stardewcraft_furniture_style")
@PrefixGameTestTemplate(false)
public final class FurnitureStyleGameTests {
    private FurnitureStyleGameTests() {}

    private static BlockPos prepare(GameTestHelper helper) {
        BlockPos center = helper.absolutePos(new BlockPos(8, 2, 8));
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-3, -1, -3), center.offset(3, 3, 3))) {
            helper.getLevel().setBlock(pos, pos.getY() == center.getY() - 1
                    ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
        }
        return center;
    }

    private static String nameKey(ItemStack stack) {
        return stack.getHoverName().getContents() instanceof TranslatableContents t ? t.getKey() : "";
    }

    private static boolean place(GameTestHelper helper, ItemStack stack, BlockHitResult hit) {
        var player = PortGameTests.makeMockPlayer(helper, GameType.SURVIVAL);
        player.setPos(hit.getLocation().add(0, 0, 3));
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var context = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, hit);
        return ((BlockItem) stack.getItem()).place(context).consumesAction();
    }

    private static void assertKeeps(GameTestHelper helper, BlockPos pos, Block block, int style) {
        var level = helper.getLevel();
        var state = level.getBlockState(pos);
        helper.assertTrue(state.is(block), "Placement failed for " + block);
        helper.assertTrue(state.getValue(FurnitureStyle.STYLE) == style, "Placed style lost: " + state);
        var drops = Block.getDrops(state, level, pos, level.getBlockEntity(pos));
        helper.assertTrue(drops.size() == 1 && FurnitureStyle.of(drops.get(0)) == style, "Drop lost style: " + drops);
        helper.assertTrue(FurnitureStyle.of(block.getCloneItemStack(level, pos, state)) == style, "Pick-block lost style");
        var shape = state.getShape(level, pos, CollisionContext.empty());
        helper.assertTrue(!shape.isEmpty() && shape.max(Direction.Axis.Y) <= 1.0 + 1e-6, "Shape leaves its cell: " + shape.bounds());
        helper.assertTrue(level.getBlockState(pos.above()).isAir(), "Furniture claimed the cell above");
    }

    @GameTest(templateNamespace = "stardewcraft_furniture_style", template = "ring_utilities", timeoutTicks = 100)
    public static void kitchenStylesSurvivePlacementDropsAndPickBlock(GameTestHelper helper) {
        BlockPos pos = prepare(helper);
        var counterItem = (StyledFurnitureBlockItem) ModItems.KITCHEN_COUNTER.get();
        var cabinetItem = (StyledFurnitureBlockItem) ModItems.WALL_KITCHEN_CABINET.get();
        helper.assertTrue(counterItem.styleStacks().size() == 2 && cabinetItem.styleStacks().size() == 2, "Catalog must list both styles");
        helper.assertTrue(!counterItem.styleStacks().get(0).hasTag(), "Style 0 must stay the plain stack");
        helper.assertTrue(nameKey(counterItem.styleStacks().get(1)).endsWith(".style.drawers"), "Drawer stack is unnamed");
        helper.assertTrue(nameKey(cabinetItem.styleStacks().get(0)).endsWith(".style.tins"), "Tin stack is unnamed");

        for (int style = 0; style < 2; style++) {
            BlockPos counter = pos.offset(style * 2 - 1, 0, 0);
            var floor = new BlockHitResult(Vec3.atCenterOf(counter.below()).add(0, .5, 0), Direction.UP, counter.below(), false);
            helper.assertTrue(place(helper, FurnitureStyle.stack(counterItem, style), floor), "Counter placement refused");
            helper.assertTrue(helper.getLevel().getBlockState(counter).getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN, "Counter is not its own main cell");
            assertKeeps(helper, counter, ModBlocks.KITCHEN_COUNTER.get(), style);
        }

        var sinkState = ModBlocks.SINK_4.get().defaultBlockState();
        helper.getLevel().setBlock(pos.north(2), sinkState, 3);
        var sinkShape = sinkState.getShape(helper.getLevel(), pos.north(2), CollisionContext.empty());
        helper.assertTrue(sinkShape.max(Direction.Axis.Y) <= 1.0 + 1e-6, "Sink is still taller than one cell");

        for (int style = 0; style < 2; style++) {
            BlockPos cabinet = pos.offset(style * 2 - 1, 1, 2);
            helper.getLevel().setBlock(cabinet.south(), Blocks.STONE.defaultBlockState(), 3);
            var wall = new BlockHitResult(Vec3.atCenterOf(cabinet.south()).add(0, 0, -.5), Direction.NORTH, cabinet.south(), false);
            helper.assertTrue(place(helper, FurnitureStyle.stack(cabinetItem, style), wall), "Cabinet placement refused");
            helper.assertTrue(helper.getLevel().getBlockState(cabinet).getValue(MapDecorWallThinBlock.FACING) == Direction.NORTH, "Cabinet not hung on the wall");
            assertKeeps(helper, cabinet, ModBlocks.WALL_KITCHEN_CABINET.get(), style);
        }
        helper.succeed();
    }
}
