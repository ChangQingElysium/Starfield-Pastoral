package com.stardew.craft.block.decor;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;

import java.util.List;

/** Venue fixtures from the event map have no inventory counterpart. */
public final class ConcertPropBlock extends MapDecorStaticBlock {
    public ConcertPropBlock(Properties properties, String model) {
        super(properties, model);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of();
    }
}
