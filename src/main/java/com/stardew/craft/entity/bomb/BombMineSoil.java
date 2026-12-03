package com.stardew.craft.entity.bomb;

import com.stardew.craft.block.ModBlocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import javax.annotation.Nullable;

/** MineShaft.checkForBuriedItem: mine soil keeps its palette and a solid floor. */
final class BombMineSoil {
    @Nullable
    static BlockState tilled(BlockState state) {
        Block soil = state.getBlock();
        Block loose = soil == ModBlocks.MINE_EARTH_SOIL.get() ? ModBlocks.MINE_EARTH_LOOSE_SOIL.get()
                : soil == ModBlocks.MINE_FROST_SOIL.get() ? ModBlocks.MINE_FROST_LOOSE_SOIL.get()
                : soil == ModBlocks.MINE_LAVA_SOIL.get() ? ModBlocks.MINE_LAVA_LOOSE_SOIL.get()
                : soil == ModBlocks.MINE_DESERT_SOIL.get() ? ModBlocks.MINE_DESERT_LOOSE_SOIL.get()
                : soil == ModBlocks.MINE_EARTH_DARK_SOIL.get() ? ModBlocks.MINE_EARTH_DARK_LOOSE_SOIL.get()
                : soil == ModBlocks.MINE_FROST_DARK_SOIL.get() ? ModBlocks.MINE_FROST_DARK_LOOSE_SOIL.get()
                : soil == ModBlocks.MINE_LAVA_DARK_SOIL.get() ? ModBlocks.MINE_LAVA_DARK_LOOSE_SOIL.get()
                : soil == ModBlocks.MINE_DESERT_DARK_SOIL.get() ? ModBlocks.MINE_DESERT_DARK_LOOSE_SOIL.get() : null;
        return loose == null ? null : loose.defaultBlockState();
    }

    private BombMineSoil() {}
}
