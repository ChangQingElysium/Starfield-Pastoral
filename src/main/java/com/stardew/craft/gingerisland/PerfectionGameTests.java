package com.stardew.craft.gingerisland;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Arrays;
import java.util.List;

@GameTestHolder("stardewcraft_qi_props")
@PrefixGameTestTemplate(false)
public final class PerfectionGameTests {
    private PerfectionGameTests() {}

    @GameTest(templateNamespace = "stardewcraft_qi_props", template = "empty")
    public static void keepsFractionalWeightsBeforeRounding(GameTestHelper helper) {
        var complete = Arrays.stream(PerfectionProgress.Entry.values())
                .map(metric -> new PerfectionProgress.Row(metric, 1, 1, null)).toList();
        helper.assertTrue(new PerfectionProgress.Report(complete).naturalPercent() == 100.0,
                "The original completion weights must add up to 100");
        var near = new PerfectionProgress.Report(List.of(
                new PerfectionProgress.Row(PerfectionProgress.Entry.SHIPPING, 144, 145, null),
                new PerfectionProgress.Row(PerfectionProgress.Entry.WALNUTS, 129, 130, null)));
        double expected = 15.0 * 144 / 145 + 5.0 * 129 / 130;
        // Utility.percentGameComplete sums float weights, so compare at float precision.
        helper.assertTrue(Math.abs(near.naturalPercent() - expected) < 1e-4 && near.percentShown() == 19,
                "The natural score rounds only after weighting all rows");
        var capped = new PerfectionProgress.Row(PerfectionProgress.Entry.WALNUTS, 131, 130, null);
        helper.assertTrue(capped.complete() && capped.contribution() == 5,
                "Legacy discovery totals above 130 are capped for this report");
        helper.succeed();
    }

    @GameTest(templateNamespace = "stardewcraft_qi_props", template = "empty")
    public static void readsUnloadedLandmarkFromPackedNegativeSection(GameTestHelper helper) {
        var pos = new BlockPos(-19, -17, -7);
        var main = state("main");
        var extension = state("extension");
        var palette = new ListTag();
        for (int i = 0; i < 33; i++) {
            var filler = new CompoundTag();
            filler.putString("Name", "minecraft:air");
            palette.add(filler);
        }
        palette.add(main);
        palette.add(extension);
        var packed = new long[(4096 + 9) / 10];
        int coordinate = (pos.getY() & 15) * 256 + (pos.getZ() & 15) * 16 + (pos.getX() & 15);
        packed[coordinate / 10] |= 33L << (coordinate % 10) * 6;
        packed[(coordinate + 1) / 10] |= 34L << ((coordinate + 1) % 10) * 6;
        var blocks = new CompoundTag();
        blocks.put("palette", palette);
        blocks.putLongArray("data", packed);
        var section = new CompoundTag();
        section.putByte("Y", (byte) -2);
        section.put("block_states", blocks);
        var sections = new ListTag();
        sections.add(section);
        var chunk = new CompoundTag();
        chunk.put("sections", sections);

        helper.assertTrue(PerfectionBuildings.storedBlock(chunk, pos).equals("stardewcraft:water_obelisk"),
                "Unloaded multi-word palette lost the landmark's main block");
        helper.assertTrue(PerfectionBuildings.storedBlock(chunk, pos.east()).isEmpty(),
                "The model's extension must not count as another landmark");
        helper.succeed();
    }

    private static CompoundTag state(String part) {
        var properties = new CompoundTag();
        properties.putString("part", part);
        var tag = new CompoundTag();
        tag.putString("Name", "stardewcraft:water_obelisk");
        tag.put("Properties", properties);
        return tag;
    }
}
