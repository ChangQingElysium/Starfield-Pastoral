package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

import static com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY;

/** Keeps the original book covers when the wooden case is painted. */
public class PaintedBookcaseBlock extends FestivalDisplayFurnitureBlock implements PaintedFurniture {
    public PaintedBookcaseBlock(Properties properties, String model, VoxelShape shape) {
        super(properties, model, false, shape);
        registerDefaultState(defaultBlockState().setValue(UPHOLSTERY, 0));
    }

    /** The three-wide floor case occupies nine cells. Older shelves keep their six-value state. */
    public static final class Large extends PaintedBookcaseBlock {
        private static final IntegerProperty LARGE_CELL = IntegerProperty.create("cell", 0, 8);

        public Large(Properties properties, String model, VoxelShape shape) {
            super(properties, model, shape);
        }

        @Override
        protected IntegerProperty cellProperty() {
            return LARGE_CELL;
        }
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
