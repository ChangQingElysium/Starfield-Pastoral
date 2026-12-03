package com.stardew.craft.block.tree;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** A visual state on the existing tree parts, retained in chunks and ordinary block updates. */
public final class TreeMoss {
    public static final BooleanProperty MOSSY = BooleanProperty.create("mossy");

    private TreeMoss() {}

    public static boolean supports(String species) {
        return species.equals("oak") || species.equals("maple") || species.equals("pine")
                || species.equals("green_rain_tree_10") || species.equals("green_rain_tree_11");
    }

    public static boolean changedOnlyAppearance(BlockState before, BlockState after) {
        if (!before.is(after.getBlock()) || !before.hasProperty(MOSSY)) return false;
        var comparable = before.setValue(MOSSY, after.getValue(MOSSY));
        var root = com.stardew.craft.weather.ecology.GreenRainTreeBlocks.DeciduousRoot.BARE;
        var log = com.stardew.craft.weather.ecology.GreenRainTreeBlocks.DeciduousLog.PART;
        if (before.hasProperty(root)) comparable = comparable.setValue(root, after.getValue(root));
        if (before.hasProperty(log)) comparable = comparable.setValue(log, after.getValue(log));
        return comparable == after;
    }

    public static class Root extends NewTreePartBlock {
        public Root(Properties properties) {
            super(properties, true);
            registerDefaultState(defaultBlockState().setValue(MOSSY, false));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(MOSSY);
        }
    }

    public static class Log extends NewTreeLogBlock {
        public Log(Properties properties) {
            super(properties);
            registerDefaultState(defaultBlockState().setValue(MOSSY, false));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(MOSSY);
        }
    }
}
