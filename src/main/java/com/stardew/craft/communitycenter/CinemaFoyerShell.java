package com.stardew.craft.communitycenter;

import com.google.gson.Gson;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Objects;
import java.util.HashSet;

/** Upgrade only the old template's own cells, leaving edited walls and containers in place. */
final class CinemaFoyerShell {
    private record Change(String before, String after, int[] cells, String family, String[] alternatives, boolean optional) {}
    private record Placement(BlockPos pos, BlockState state, String family) {}

    static void upgrade(ServerLevel level, BlockPos origin, String template) {
        apply(level, origin, template + "_shell", false);
    }

    static boolean relocate(ServerLevel level, BlockPos origin, String template) {
        return apply(level, origin, template + "_layout", true);
    }

    private static boolean apply(ServerLevel level, BlockPos origin, String resource, boolean relocate) {
        String path = "/data/stardewcraft/cinema/" + resource + ".json";
        try (var stream = Objects.requireNonNull(CinemaFoyerShell.class.getResourceAsStream(path), path);
             var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            var placements = new ArrayList<Placement>();
            var blocked = new HashSet<String>();
            for (Change row : new Gson().fromJson(reader, Change[].class)) {
                BlockState before = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), row.before, false).blockState();
                BlockState after = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), row.after, false).blockState();
                var accepted = new HashSet<BlockState>();
                accepted.add(before);
                if (row.alternatives != null) {
                    for (String variant : row.alternatives)
                        accepted.add(BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), variant, false).blockState());
                }
                for (int cell : row.cells) {
                    var pos = origin.offset(cell % 18, cell / (18 * 16), cell / 18 % 16);
                    var current = level.getBlockState(pos);
                    if (relocate && current == after) continue;
                    var entity = level.getBlockEntity(pos);
                    boolean untouched = entity == null;
                    if (relocate && entity != null && current == before && current.getBlock() instanceof net.minecraft.world.level.block.EntityBlock factory) {
                        var original = factory.newBlockEntity(pos, current);
                        untouched = original != null && original.saveWithoutMetadata(level.registryAccess())
                                .equals(entity.saveWithoutMetadata(level.registryAccess()));
                    }
                    if (accepted.contains(current) && untouched) {
                        placements.add(new Placement(pos, after, row.family));
                    } else if (relocate && !row.optional) {
                        // The counter, its actors and the playable crane change location together.
                        return false;
                    } else if (row.family != null && current != after) {
                        blocked.add(row.family);
                    }
                }
            }
            for (var placement : placements) {
                if (!blocked.contains(placement.family)) {
                    MapDecorStaticBlock.replaceStructureCell(level, placement.pos, placement.state,
                            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
            return true;
        } catch (IOException | CommandSyntaxException e) {
            throw new IllegalStateException("Cannot load cinema wall upgrade " + path, e);
        }
    }

    private CinemaFoyerShell() {}
}
