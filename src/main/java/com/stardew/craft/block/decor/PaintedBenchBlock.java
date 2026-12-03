package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

import static com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY;

/** Original finish at zero. The model marks the faces that take the chosen paint. */
public final class PaintedBenchBlock extends FixedSeatFurnitureBlock implements PaintedFurniture {
    public PaintedBenchBlock(Properties properties, String model, int seatHeight, VoxelShape shape) {
        this(properties, model, 2, seatHeight, shape);
    }

    public static PaintedBenchBlock desertChair() {
        return new PaintedBenchBlock(Properties.of().noOcclusion().strength(.6F).sound(net.minecraft.world.level.block.SoundType.WOOD),
                "desert_chair/desert_chair_0_0_0", 1, 9, chairShape());
    }

    private PaintedBenchBlock(Properties properties, String model, int width, int seatHeight, VoxelShape shape) {
        super(properties, model, width, seatHeight, shape);
        registerDefaultState(defaultBlockState().setValue(UPHOLSTERY, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(UPHOLSTERY);
    }

    @Override public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) { return packed(state); }

    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return state.getValue(PART) == Part.MAIN ? List.of(packed(state)) : List.of();
    }

    @Override protected ItemStack extensionRemovalDrop(Level level, BlockPos root) { return packed(level.getBlockState(root)); }
}
