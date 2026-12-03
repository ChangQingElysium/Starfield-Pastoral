package com.stardew.craft.gametest;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.WallPanelBlock;
import com.stardew.craft.item.WallPanelItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_surface_floor")
@PrefixGameTestTemplate(false)
public final class WallPanelGameTests {
    @GameTest(templateNamespace = "stardewcraft_surface_floor", template = "ring_utilities")
    public static void oneMissingSupportSeparatesAdjacentLogPanels(GameTestHelper helper) {
        var level = helper.getLevel();
        var center = helper.absolutePos(new BlockPos(3, 3, 3));
        var plain = ModBlocks.WALL_PANEL.get().defaultBlockState()
                .setValue(WallPanelBlock.FACING, Direction.NORTH).setValue(WallPanelBlock.STYLE, 1);
        for (int dy = -1; dy <= 1; dy++) {
            var pos = center.above(dy);
            level.setBlockAndUpdate(pos.south(), Blocks.BIRCH_PLANKS.defaultBlockState());
            level.setBlockAndUpdate(pos, dy == 0 ? plain.setValue(WallPanelBlock.STYLE, 2) : plain);
        }
        helper.assertTrue(level.getBlockState(center).getValue(WallPanelBlock.CELL) == WallPanelBlock.MIDDLE,
                "Flower panel must connect the two plain logs");
        level.removeBlock(center.south(), false);
        helper.assertTrue(level.isEmptyBlock(center), "Unsupported panel did not fall");
        helper.assertTrue(level.getBlockState(center.above()) == plain && level.getBlockState(center.below()) == plain,
                "Both supported neighbors should remain and regain end caps");
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(center).inflate(1),
                item -> item.getItem().is(WallPanelItem.stack(2).getItem()));
        helper.assertTrue(drops.size() == 1 && com.stardew.craft.port.PortJava.getFirst(drops).getItem().getCount() == 1,
                "Only the removed flower panel should drop");
        helper.succeed();
    }
}
