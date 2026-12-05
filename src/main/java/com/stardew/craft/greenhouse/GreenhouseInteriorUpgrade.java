package com.stardew.craft.greenhouse;

import com.google.gson.Gson;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.stardew.craft.blockentity.DecorBlockEntity;
import com.stardew.craft.building.runtime.BuildingProtection;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Apply the authored delta once per existing interior, retaining custom soil, objects and finishes. */
public final class GreenhouseInteriorUpgrade {
    private record Change(String before, String after, int[] cells) {}
    private static final Change[] ORIGINAL = load("interior_upgrade");
    private static final Change[] LOW_WINDOWS = load("clerestory_upgrade");

    private static final Change[] HIGH_WINDOWS = load("finish_upgrade");

    private static final Change[] PERIMETER = load("glazing_upgrade");

    private GreenhouseInteriorUpgrade() {}

    public static void apply(ServerLevel level, BlockPos origin, int previous) {
        Change[] changes = switch (previous) {
            case 1 -> LOW_WINDOWS;
            case 2 -> HIGH_WINDOWS;
            case 3 -> PERIMETER;
            default -> ORIGINAL;
        };
        BuildingProtection.internal(() -> {
            for (var change : changes) {
                var before = state(change.before);
                var after = state(change.after);
                for (int cell : change.cells) {
                    var pos = origin.offset(cell % 19, cell / 380, cell / 19 % 20);
                    if (level.getBlockState(pos) != before) continue;
                    if (level.getBlockEntity(pos) instanceof DecorBlockEntity decor) {
                        String style = change.before.contains("wallpaper_block") ? "MoreWalls:20" : "42";
                        if (!style.equals(decor.getStyleId())) continue;
                    } else if (level.getBlockEntity(pos) != null) continue;
                    level.setBlock(pos, after, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
                }
            }
        });
    }

    private static Change[] load(String name) {
        var stream = GreenhouseInteriorUpgrade.class.getResourceAsStream("/data/stardewcraft/greenhouse/" + name + ".json");
        try (var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, Change[].class);
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot read greenhouse interior upgrade", ex);
        }
    }

    private static BlockState state(String id) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), id, false).blockState();
        } catch (CommandSyntaxException ex) {
            throw new IllegalStateException("Invalid greenhouse interior state " + id, ex);
        }
    }
}
