package com.stardew.craft.communitycenter.restore;

import com.google.gson.Gson;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/** Reuses the Community Center fixtures in the permanent warehouse setting. */
public final class JojaWarehouseFinish {
    private JojaWarehouseFinish() {}

    private record Edit(String before, String after, int[][] cells) {}

    public static void apply(ServerLevel level, BlockPos origin, boolean oldRoom) {
        if (oldRoom) updateSurfaces(level, origin, "warehouse_finish");
        var south = Direction.SOUTH;
        var north = Direction.NORTH;
        fixture(level, origin, ModBlocks.COMMUNITY_FIREPLACE.get(), 34, 1, 8, south);
        fixture(level, origin, ModBlocks.CC_BOARDED_WINDOW.get(), 24, 3, 7, south);
        fixture(level, origin, ModBlocks.CC_BOARDED_WINDOW.get(), 41, 3, 7, south);
        fixture(level, origin, ModBlocks.CC_BOARDED_WINDOW.get(), 6, 2, 4, south);
        fixture(level, origin, ModBlocks.CC_BOARDED_WINDOW.get(), 48, 2, 4, south);
        fixture(level, origin, ModBlocks.CC_ROUND_VENT.get(), 8, 2, 4, south);
        fixture(level, origin, ModBlocks.CC_WALL_PHOTO.get(), 54, 2, 11, south);
        fixture(level, origin, ModBlocks.CC_ROUND_VENT.get(), 65, 2, 13, south);
        fixture(level, origin, ModBlocks.CC_FLOOR_PLANKS.get(), 65, 1, 13, south);
        fixture(level, origin, ModBlocks.CC_PIPE_THICK_FLANGE.get(), 65, 1, 16, north);
        fixture(level, origin, ModBlocks.CC_PIPE_THICK_STRAIGHT.get(), 65, 1, 17, north);
        fixture(level, origin, ModBlocks.CC_PIPE_THICK_BRANCH.get(), 65, 1, 18, north);
        fixture(level, origin, ModBlocks.CC_PIPE_THICK_STRAIGHT.get(), 66, 1, 18, Direction.EAST);
        fixture(level, origin, ModBlocks.CC_PIPE_THICK_CAP.get(), 65, 1, 19, south);
    }

    private static void fixture(ServerLevel level, BlockPos origin, Block block, int x, int y, int z, Direction facing) {
        CommunityCenterRuinsLayout.place(level, origin, block.defaultBlockState(), x, y, z, facing);
    }

    public static void updateColdRoom(ServerLevel level, BlockPos origin) {
        updateSurfaces(level, origin, "warehouse_cold_room");
    }

    private static void updateSurfaces(ServerLevel level, BlockPos origin, String resource) {
        var stream = JojaWarehouseFinish.class.getResourceAsStream("/data/stardewcraft/communitycenter/" + resource + ".json");
        try (var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            var edits = new Gson().fromJson(reader, Edit[].class);
            MapDecorStaticBlock.runWithDropsSuppressed(() -> {
                for (var edit : edits) {
                    var before = state(edit.before);
                    var after = state(edit.after);
                    for (var xyz : edit.cells) {
                        var pos = origin.offset(xyz[0], xyz[1], xyz[2]);
                        if (level.getBlockState(pos) == before) level.setBlock(pos, after, 2 | 16 | 32);
                    }
                }
            });
        } catch (IOException e) {
            throw new IllegalStateException("Cannot read warehouse layout changes", e);
        }
    }

    private static BlockState state(String definition) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), definition, false).blockState();
        } catch (CommandSyntaxException e) {
            throw new IllegalArgumentException("Invalid warehouse state " + definition, e);
        }
    }
}
