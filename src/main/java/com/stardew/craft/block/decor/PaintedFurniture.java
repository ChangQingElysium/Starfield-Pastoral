package com.stardew.craft.block.decor;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.block.utility.WoodenChestColorPalette;
import com.stardew.craft.network.payload.OpenSofaColorScreenPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.Collection;

import static com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY;

/** Applies one painted finish to every cell of a placed furniture item. */
public interface PaintedFurniture {
    @Nullable BlockPos findMainPos(BlockGetter level, BlockPos pos, BlockState state);
    Collection<BlockPos> placementPositions(BlockPos root, Direction facing);
    boolean canPaintFurniture(ServerPlayer player, BlockPos root);
    BlockState displayStateAt(BlockState main, BlockPos offset);

    default InteractionResult openPalette(Level level, BlockPos pos, BlockState clicked, Player player) {
        var root = findMainPos(level, pos, clicked);
        if (root == null) return InteractionResult.FAIL;
        if (player instanceof ServerPlayer painter) {
            if (!canPaintFurniture(painter, root)) return InteractionResult.FAIL;
            var main = level.getBlockState(root);
            PacketDistributor.sendToPlayer(painter, new OpenSofaColorScreenPayload(root, main.getValue(UPHOLSTERY) - 1));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    default void paint(ServerPlayer painter, BlockPos pos, BlockState clicked, int selection) {
        var level = painter.serverLevel();
        var root = findMainPos(level, pos, clicked);
        if (root == null || selection < -1 || selection >= WoodenChestColorPalette.size() || !canPaintFurniture(painter, root)) return;
        for (var cell : placementPositions(root, level.getBlockState(root).getValue(BlockStateProperties.HORIZONTAL_FACING))) {
            level.setBlock(cell, level.getBlockState(cell).setValue(UPHOLSTERY, selection + 1), Block.UPDATE_CLIENTS);
        }
    }

    default ItemStack packed(BlockState state) {
        var stack = new ItemStack(state.getBlock());
        if (state.getValue(UPHOLSTERY) != 0)
            PortItemData.set(stack, DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(UPHOLSTERY, state));
        return stack;
    }
}
