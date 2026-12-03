package com.stardew.craft.port;

import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Real loot loading and component-to-NBT conversion, not just a JSON projection. */
@GameTestHolder("stardewcraft_ginger_aliases")
@PrefixGameTestTemplate(false)
public final class PortLootComponentGameTests {
    private PortLootComponentGameTests() {}

    @GameTest(templateNamespace = "stardewcraft_ginger_collision", template = "empty", timeoutTicks = 100)
    public static void convertedLootRetainsCanonicalItemAndExactVariant(GameTestHelper h) {
        var location = h.absolutePos(new BlockPos(6, 2, 6));
        var mapOnly = GingerIslandBlocks.get("ginger_island_sand_starfish").defaultBlockState();
        h.assertTrue(Block.getDrops(mapOnly, h.getLevel(), location, null).isEmpty(),
                "A map-only starfish should not drop a player item");
        var state = GingerIslandBlocks.get("ginger_palm_wall_ornament_right").defaultBlockState();
        var drops = Block.getDrops(state, h.getLevel(), location, null);
        h.assertTrue(drops.size() == 1 && drops.get(0).getCount() == 1
                        && drops.get(0).is(GingerIslandBlocks.get("ginger_palm_wall_ornament_left").asItem()),
                "Converted loot did not produce one canonical item: ginger_palm_wall_ornament_right");
        var component = PortItemData.get(drops.get(0), DataComponents.BLOCK_STATE);
        h.assertTrue(component != null && component.properties().equals(java.util.Map.of("variant", "1")),
                "Converted loot lost its exact appearance variant: ginger_palm_wall_ornament_right");
        var extension = state.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
        h.assertTrue(Block.getDrops(extension, h.getLevel(), h.absolutePos(new BlockPos(6, 3, 6)), null).isEmpty(),
                "An extension produced a duplicate canonical drop: ginger_palm_wall_ornament_right");
        h.succeed();
    }
}
