package com.stardew.craft.block.decor;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.VoxelShape;

import static com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY;

/** One floor item keeps its brush finish when picked or broken. */
public class PaintedFloorClutterBlock extends FloorClutterBlock implements PaintedFurniture {
    public PaintedFloorClutterBlock(Properties properties, String model, VoxelShape outline) {
        this(properties, model, outline, false);
    }

    public PaintedFloorClutterBlock(Properties properties, String model, VoxelShape outline, boolean solid) {
        super(properties, model, outline, solid);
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
