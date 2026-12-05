package com.stardew.craft.block.tv;

import com.stardew.craft.block.decor.PaintedFurniture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

import static com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY;

/** The receiver and its painted stand move together and share the normal TV channels. */
public final class BudgetTVBlock extends TVBlock implements PaintedFurniture {
    private static final VoxelShape SHAPE = Shapes.or(
            box(1, 0, 2, 15, 1, 15), box(0, 1, 2, 16, 6, 16),
            box(0, 6, 1, 16, 7, 16), box(2, 2, 1, 14, 5, 2), box(6, 3, 0, 10, 4, 1),
            box(1.875, 7, 2.75, 14.125, 7.875, 9.75),
            box(1, 7.875, 1.875, 15, 19.25, 5.375), box(1.875, 7.875, 5.375, 14.125, 18.375, 9.75),
            box(2.75, 10, 9.75, 13.25, 16, 12.125));

    public BudgetTVBlock(Properties properties) {
        super(properties, "stardewcraft:block/budget_tv/original");
        registerDefaultState(defaultBlockState().setValue(UPHOLSTERY, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(UPHOLSTERY);
    }

    @Override
    protected VoxelShape canonicalShape() {
        return SHAPE;
    }

    private static boolean supported(LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        return supported(level, pos) && level.getFluidState(pos).isEmpty() && level.getFluidState(pos.above()).isEmpty()
                && super.canPlaceAtFacing(level, pos, facing, context);
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return state.getValue(PART) == Part.MAIN ? supported(level, pos) : super.canSurvive(state, level, pos);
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
    protected ItemStack extensionRemovalDrop(Level level, BlockPos root) {
        return packed(level.getBlockState(root));
    }
}
