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

import java.util.List;

public final class WoodSquareTableBlock extends WinterDiningTableBlock implements WoodFinishFurniture {
    // Zero preserves each model's base finish, including the walnut in old bedrooms.
    public static final IntegerProperty FINISH = IntegerProperty.create("variant", 0, 3);

    public WoodSquareTableBlock() {
        this("stardewcraft:block/decor/penny/walnut_table/0", 16);
    }

    public WoodSquareTableBlock(String model, int surfaceHeight) {
        this(model, 2, surfaceHeight);
    }

    public WoodSquareTableBlock(String model, int width, int surfaceHeight) {
        super(model, width, width, Properties.of().noOcclusion().strength(.6F).sound(net.minecraft.world.level.block.SoundType.WOOD), surfaceHeight);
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
