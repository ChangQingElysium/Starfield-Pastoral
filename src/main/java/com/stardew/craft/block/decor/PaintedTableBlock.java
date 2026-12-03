package com.stardew.craft.block.decor;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootParams;

import static com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY;

public final class PaintedTableBlock extends WinterDiningTableBlock implements PaintedFurniture {
    public PaintedTableBlock(String model, Properties properties, int topHeight) {
        this(model, 2, 1, properties, topHeight);
    }

    public PaintedTableBlock(String model, int width, int depth, Properties properties, int topHeight) {
        super(model, width, depth, properties, topHeight);
        registerDefaultState(defaultBlockState().setValue(UPHOLSTERY, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(UPHOLSTERY);
    }

    @Override
    public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        return packed(state);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN ? List.of(packed(state)) : List.of();
    }

    @Override
    protected ItemStack extensionRemovalDrop(Level level, BlockPos mainPos) {
        return packed(level.getBlockState(mainPos));
    }
}
