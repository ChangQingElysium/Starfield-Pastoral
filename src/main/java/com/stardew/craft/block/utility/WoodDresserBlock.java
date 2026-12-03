package com.stardew.craft.block.utility;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.FurnitureStyle;
import com.stardew.craft.block.decor.WoodFinishFurniture;
import com.stardew.craft.block.decor.WoodSquareTableBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/** Finish zero is the original stain of each registered dresser, including legacy blocks. */
public final class WoodDresserBlock extends FurnitureStorageBlock implements WoodFinishFurniture {
    private static final IntegerProperty FINISH = WoodSquareTableBlock.FINISH;

    public WoodDresserBlock(Properties properties) {
        super(properties, 2, 6);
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
    public InteractionResult brushWood(Level level, BlockPos pos, BlockState clicked, Player player) {
        BlockPos main = mainPos(pos, clicked);
        BlockState root = level.getBlockState(main);
        if (!root.is(this) || root.getValue(PART) != Part.MAIN) return InteractionResult.FAIL;
        if (player instanceof ServerPlayer painter) {
            if (!canPaintFurniture(painter, main)) return InteractionResult.FAIL;
            var cells = placementCells(main, root);
            int next = root.cycle(FINISH).getValue(FINISH);
            for (var cell : cells)
                level.setBlock(cell, level.getBlockState(cell).setValue(FINISH, next), Block.UPDATE_CLIENTS);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected ItemStack furnitureStack(BlockState state) {
        int finish = state.getValue(FINISH);
        if (this == ModBlocks.OAK_DRESSER.get() || this == ModBlocks.WALNUT_DRESSER.get()) {
            int stain = (finish + (this == ModBlocks.WALNUT_DRESSER.get() ? 1 : 0)) % 4;
            return stain == 1 ? new ItemStack(ModBlocks.WALNUT_DRESSER.get())
                    : FurnitureStyle.stack(ModBlocks.OAK_DRESSER.get(), stain);
        }
        return FurnitureStyle.stack(this, finish);
    }

    @Override
    public ItemStack getCloneItemStack(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state) {
        return furnitureStack(state);
    }
}
