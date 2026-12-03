package com.stardew.craft.communitycenter.restore;

import com.google.gson.Gson;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

public final class AbandonedJojaInterior {
    private record Change(String before, String after, int[][] positions) {}
    private record Layout(String corner, String previousCorner, Change[] changes) {}
    private static final Layout LAYOUT = load();
    private static final BlockState PREVIOUS = state(LAYOUT.previousCorner());
    private static final BlockState CORNER = state(LAYOUT.corner());

    private AbandonedJojaInterior() {}

    public static void update(ServerLevel level, BlockPos origin) {
        if (level.getBlockState(origin) != PREVIOUS) return;
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
        for (var change : LAYOUT.changes()) {
            var previous = state(change.before());
            var next = state(change.after());
            for (var xyz : change.positions()) {
                var pos = origin.offset(xyz[0], xyz[1], xyz[2]);
                var actual = level.getBlockState(pos);
                // Vanilla may have joined two authored straight stairs into a corner.
                if (actual.getBlock() == previous.getBlock() && actual.getBlock() instanceof StairBlock)
                    actual = actual.setValue(StairBlock.SHAPE, previous.getValue(StairBlock.SHAPE));
                if (actual == previous) level.setBlock(pos, next, flags);
            }
        }
        level.setBlock(origin, CORNER, flags);
    }

    private static Layout load() {
        var stream = AbandonedJojaInterior.class.getResourceAsStream("/data/stardewcraft/communitycenter/abandoned_interior_upgrade.json");
        try (var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Layout.class);
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot read abandoned JojaMart interior upgrade", ex);
        }
    }

    private static BlockState state(String id) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), id, false).blockState();
        } catch (CommandSyntaxException ex) {
            throw new IllegalStateException("Invalid abandoned JojaMart block " + id, ex);
        }
    }
}
