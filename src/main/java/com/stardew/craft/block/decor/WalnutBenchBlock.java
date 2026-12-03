package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.Shapes;

import java.util.List;

public final class WalnutBenchBlock extends FixedSeatFurnitureBlock implements WoodFinishFurniture {
    // Zero is the walnut used by old saves and Penny's pirate bedroom.
    public static final IntegerProperty FINISH = IntegerProperty.create("variant", 0, 2);

    public WalnutBenchBlock() {
        super("stardewcraft:block/decor/penny/walnut_bench/0", 2, 9,
                Shapes.or(box(.5,0,.5,31.5,9,15.5), box(1,9,13,31,25,15)));
        registerDefaultState(defaultBlockState().setValue(FINISH, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FINISH);
    }

    @Override
    public IntegerProperty woodFinishProperty() {
        return FINISH;
    }

    @Override
    public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        return FurnitureStyle.stack(this, state.getValue(FINISH));
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN ? List.of(FurnitureStyle.stack(this, state.getValue(FINISH))) : List.of();
    }

    @Override
    protected ItemStack extensionRemovalDrop(Level level, BlockPos root) {
        return FurnitureStyle.stack(this, level.getBlockState(root).getValue(FINISH));
    }
}
