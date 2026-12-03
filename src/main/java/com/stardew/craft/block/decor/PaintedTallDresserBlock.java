package com.stardew.craft.block.decor;

import com.stardew.craft.blockentity.FurnitureStorageBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.port.PortBlockInteraction;

/** A tall cabinet with a single inventory shared by its upper and lower cells. */
public final class PaintedTallDresserBlock extends PaintedBookcaseBlock implements EntityBlock, FurnitureStorageBlockEntity.Cabinet, PortBlockInteraction {
    public PaintedTallDresserBlock(Properties properties, String model, VoxelShape shape) {
        super(properties, model, shape);
    }

    @Override
    public int menuRows() {
        return 6;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN ? new FurnitureStorageBlockEntity(pos, state) : null;
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockPos root = findMainPos(level, pos, state);
        if (root == null) return InteractionResult.PASS;
        return FurnitureStorageBlockEntity.open(level, root, level.getBlockState(root), player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!state.is(replacement.getBlock()) && !moving && state.getValue(PART) == Part.MAIN
                && level.getBlockEntity(pos) instanceof FurnitureStorageBlockEntity storage) {
            storage.dropAllContents(level, pos);
        }
        super.onRemove(state, level, pos, replacement, moving);
    }
}
