package com.stardew.craft.block.decor;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootParams;

import static com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY;

/** Single-cell map props retain their existing placement rules and keep their brush finish. */
public final class PaintedMapPropBlock extends MapDecorStaticBlock implements PaintedFurniture {
    public PaintedMapPropBlock(Properties properties, String model) {
        super(properties, model);
        registerDefaultState(defaultBlockState().setValue(UPHOLSTERY, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(UPHOLSTERY);
    }

    @Override public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        return packed(state);
    }

    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN ? List.of(packed(state)) : List.of();
    }
}
