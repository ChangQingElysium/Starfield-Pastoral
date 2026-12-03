package com.stardew.craft.block.crop;

import com.stardew.craft.manager.CropGrowthManager;
import com.stardew.craft.item.crop.FlowerColorPalette;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.function.Supplier;

/**
 * 玩家手持彩色花物品右键，将成熟阶段的作物方块直接放到耕地上。
 * 放置后立即从 CropGrowthManager 移除，避免季节变换时枯萎。
 */
public final class FlowerPlacement {

    private FlowerPlacement() {}

    public static InteractionResult place(UseOnContext context, Supplier<? extends Block> flowerBlockSupplier) {
        if (context.getClickedFace() != Direction.UP) {
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockPos basePos = context.getClickedPos();
        BlockState baseState = level.getBlockState(basePos);
        if (!StardewCropBlock.isNaturalSoil(baseState)) {
            return InteractionResult.PASS;
        }

        BlockPos lowerPos = basePos.above();
        BlockState lowerExisting = level.getBlockState(lowerPos);
        if (!lowerExisting.canBeReplaced()) {
            return InteractionResult.PASS;
        }

        Block flowerBlock = flowerBlockSupplier.get();
        BlockState defaultState = flowerBlock.defaultBlockState();
        if (!defaultState.hasProperty(StardewCropBlock.AGE)) {
            return InteractionResult.PASS;
        }

        BlockState matureState = defaultState.setValue(StardewCropBlock.AGE, StardewCropBlock.MAX_AGE);
        if (matureState.hasProperty(StardewCropBlock.PLACED_BY_PLAYER)) {
            matureState = matureState.setValue(StardewCropBlock.PLACED_BY_PLAYER, Boolean.TRUE);
        }
        ItemStack stack = context.getItemInHand();
        matureState = applyFlowerColor(matureState, stack, flowerBlock);

        boolean isDouble = matureState.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF);
        BlockPos upperPos = lowerPos.above();
        if (isDouble) {
            BlockState upperExisting = level.getBlockState(upperPos);
            if (!upperExisting.canBeReplaced()) {
                return InteractionResult.PASS;
            }
        }

        if (level.isClientSide()) {
            return InteractionResult.sidedSuccess(true);
        }

        BlockState placedLower = isDouble
                ? matureState.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER)
                : matureState;
        level.setBlock(lowerPos, placedLower, Block.UPDATE_ALL);
        if (isDouble) {
            BlockState placedUpper = matureState.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER);
            level.setBlock(upperPos, placedUpper, Block.UPDATE_ALL);
        }

        // 玩家放置的花不参与日常生长与季节枯萎：放置完立即从管理器移除。
        if (level instanceof ServerLevel serverLevel) {
            CropGrowthManager manager = CropGrowthManager.get(serverLevel);
            manager.removeCrop(serverLevel, lowerPos);
            if (isDouble) {
                manager.removeCrop(serverLevel, upperPos);
            }
        }

        Player player = context.getPlayer();
    Entity soundContext = player != null
        ? player
        : new ItemEntity(level, lowerPos.getX() + 0.5D, lowerPos.getY() + 0.5D, lowerPos.getZ() + 0.5D, ItemStack.EMPTY);
    SoundType soundType = placedLower.getBlock().getSoundType(placedLower, level, lowerPos, soundContext);
        level.playSound(null, lowerPos, soundType.getPlaceSound(), SoundSource.BLOCKS,
            (soundType.getVolume() + 1f) / 2f, soundType.getPitch() * 0.8f);

        if (player == null || !player.getAbilities().instabuild) {
            stack.shrink(1);
        }

        return InteractionResult.sidedSuccess(false);
    }

    private static BlockState applyFlowerColor(BlockState state, ItemStack stack, Block flowerBlock) {
        var palette = FlowerColorPalette.forItem(stack.getItem());
        if (palette == null || !(flowerBlock instanceof StardewCropBlock crop)) return state;
        var property = crop.getColorVariantProperty();
        if (property == null) return state;
        Integer color = palette.storedColor(stack);
        return state.setValue(property, palette.blockColor(color == null ? 0 : color));
    }
}
