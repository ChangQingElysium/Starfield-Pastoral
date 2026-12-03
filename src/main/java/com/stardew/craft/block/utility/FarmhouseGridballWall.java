package com.stardew.craft.block.utility;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Fixed spouse-room map artwork. The two prints, their matching rails and the wainscot share a wall. */
public final class FarmhouseGridballWall extends Block {
    public static final IntegerProperty FINISH = IntegerProperty.create("finish", 0, 10);

    public FarmhouseGridballWall(Properties properties) {
        super(properties);
    }

    @Override
    public String getDescriptionId() {
        return "block.stardewcraft.wallpaper_block";
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FINISH);
    }
}
