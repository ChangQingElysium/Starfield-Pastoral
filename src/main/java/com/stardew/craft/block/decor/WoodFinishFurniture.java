package com.stardew.craft.block.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public interface WoodFinishFurniture {
    IntegerProperty woodFinishProperty();

    default InteractionResult brushWood(Level level, BlockPos pos, BlockState clicked, Player player) {
        var decor = (MapDecorStaticBlock) clicked.getBlock();
        BlockPos root = decor.findMainPos(level, pos, clicked);
        if (root == null) return InteractionResult.FAIL;
        if (player instanceof ServerPlayer painter) {
            var main = level.getBlockState(root);
            var cells = decor.placementPositions(root, main.getValue(MapDecorStaticBlock.FACING));
            if (!decor.canPaintFurniture(painter, root)) return InteractionResult.FAIL;
            var finish = woodFinishProperty();
            int next = main.cycle(finish).getValue(finish);
            for (var cell : cells)
                level.setBlock(cell, level.getBlockState(cell).setValue(finish, next), Block.UPDATE_CLIENTS);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
