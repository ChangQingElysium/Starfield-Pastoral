package com.stardew.craft.block.decor;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** One portable decoration, with a fixed version for the shared Pam house. */
public final class VesselSignBlock extends MapDecorStaticBlock {
    public static final BooleanProperty FIXED = BooleanProperty.create("fixed");
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(2, 0, 3, 14, 5, 13),
            Block.box(6, 5, 6.75, 10, 10.75, 9.75),
            Block.box(1.75, 10.75, 6.75, 14.25, 15, 9.75));

    public VesselSignBlock(Properties properties) {
        super(properties, "stardewcraft:block/decor/sign_of_the_vessel");
        registerDefaultState(defaultBlockState().setValue(FIXED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FIXED);
    }

    @Override
    protected VoxelShape canonicalShape() {
        return SHAPE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        if (!context.getLevel().getFluidState(context.getClickedPos()).isEmpty()) return null;
        return super.getStateForPlacement(context);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return super.canSurvive(state, level, pos)
                && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return state.getValue(FIXED) ? 0 : super.getDestroyProgress(state, player, level, pos);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder loot) {
        return state.getValue(FIXED) ? List.of() : super.getDrops(state, loot);
    }
}
