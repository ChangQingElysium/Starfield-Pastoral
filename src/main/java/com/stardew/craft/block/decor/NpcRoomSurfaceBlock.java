package com.stardew.craft.block.decor;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Map-owned finish. The four wall bands run from the skirting to the crown.
 * Floors use the four quadrants of a repeating 2 × 2 patch. No BlockItem is registered. */
public final class NpcRoomSurfaceBlock extends Block {
    public static final int WALL_HEIGHT = 4;
    public static final IntegerProperty PANEL = IntegerProperty.create("panel", 0, WALL_HEIGHT - 1);

    public NpcRoomSurfaceBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(PANEL, 0));
    }

    public BlockState panel(int index) {
        return defaultBlockState().setValue(PANEL, index);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PANEL);
    }
}
