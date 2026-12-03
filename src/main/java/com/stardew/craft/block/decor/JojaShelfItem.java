package com.stardew.craft.block.decor;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.item.StardewBlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;

/** Both historical IDs place the same modern rack; the second is a hidden compatibility item. */
public final class JojaShelfItem extends StardewBlockItem {
    public JojaShelfItem(boolean legacy,Properties properties){super(legacy?ModBlocks.SUPERMARKET_SHELF_2.get():ModBlocks.SUPERMARKET_SHELF_1.get(),legacy?"stardewcraft.type.hidden":"stardewcraft.type.furniture",-1,"block.stardewcraft.supermarket_shelf_1.desc",properties);}
    @Override protected BlockState getPlacementState(BlockPlaceContext c){var s=ModBlocks.SUPERMARKET_SHELF_1.get().getStateForPlacement(c);if(s==null||!canPlace(c,s))return null;return s;}
}
