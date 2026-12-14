package com.stardew.craft.forest;

import it.unimi.dsi.fastutil.shorts.ShortOpenHashSet;
import it.unimi.dsi.fastutil.shorts.ShortSet;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.state.BlockState;

/** Sparse edits to the shipped forest building. The repaired view uses the live world's blocks and block entities. */
public enum RaccoonStumpLayout {
    STANDING, STANDING_WINTER, FALLEN, REPAIRED;

    private record Cell(BlockState original, BlockState fallen, BlockState standing) {}
    private static final Map<BlockPos, Cell> cells = new HashMap<>();
    static final Map<SectionPos, ShortSet> sections = new HashMap<>();

    static {
        try (var in = Objects.requireNonNull(RaccoonStumpLayout.class.getResourceAsStream(
                "/data/stardewcraft/forest/raccoon_stump.nbt"))) {
            var tag = com.stardew.craft.port.PortNbtIo.readCompressed(in, NbtAccounter.UNLIMITED);
            var palette = tag.getList("palette", Tag.TAG_COMPOUND);
            var states = new BlockState[palette.size()];
            for (int i = 0; i < states.length; i++)
                states[i] = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), palette.getCompound(i));
            var base = tag.getIntArray("origin");
            var rows = tag.getList("cells", Tag.TAG_INT_ARRAY);
            for (int i = 0; i < rows.size(); i++) {
                var row = rows.getIntArray(i);
                var pos = new BlockPos(base[0] + row[0], base[1] + row[1], base[2] + row[2]);
                cells.put(pos, new Cell(states[row[3]], states[row[4]], states[row[5]]));
                sections.computeIfAbsent(SectionPos.of(pos), k -> new ShortOpenHashSet()).add(SectionPos.sectionRelativePos(pos));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not read the forest stump building", e);
        }
    }

    public BlockState project(BlockPos pos, BlockState actual) {
        if (this == REPAIRED) return actual;
        var cell = cells.get(pos);
        if (cell == null || cell.original != actual) return actual;
        if (this == FALLEN) return cell.fallen;
        return this == STANDING_WINTER
                ? com.stardew.craft.block.tree.StardewLeavesBlock.seasonalState(cell.standing, true) : cell.standing;
    }
}
