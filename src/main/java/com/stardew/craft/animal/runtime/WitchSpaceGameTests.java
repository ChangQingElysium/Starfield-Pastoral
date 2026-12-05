package com.stardew.craft.animal.runtime;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.utility.AbstractTwoBlockUtilityBlock;
import com.stardew.craft.building.runtime.BuildingBounds;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_slime_corner")
@PrefixGameTestTemplate(false)
public final class WitchSpaceGameTests {
    @GameTest(template = "flight_room")
    public static void countObjectsOnce(GameTestHelper h) {
        var level = h.getLevel();
        var pos = h.absolutePos(new BlockPos(2, 1, 2));
        var room = new BuildingBounds(pos, pos.offset(3, 2, 1));
        var press = ModBlocks.SLIME_EGG_PRESS.get().defaultBlockState();
        level.setBlock(pos, press.setValue(AbstractTwoBlockUtilityBlock.PART, AbstractTwoBlockUtilityBlock.Part.MAIN), 2);
        level.setBlock(pos.above(), press.setValue(AbstractTwoBlockUtilityBlock.PART, AbstractTwoBlockUtilityBlock.Part.EXTENSION), 2);
        level.setBlock(pos.east(), ModBlocks.WOOD_FENCE.get().defaultBlockState(), 2);
        level.setBlock(pos.east(2), ModBlocks.SPRINKLER.get().defaultBlockState(), 2);
        h.assertTrue(LivestockHomes.belowWitchLimit(level, room, 46), "Machine extension counted twice");
        h.assertTrue(!LivestockHomes.belowWitchLimit(level, room, 47), "Coop with 50 objects admitted");
        h.succeed();
    }
}
