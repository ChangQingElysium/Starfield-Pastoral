package com.stardew.craft.block.decor;

import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import com.stardew.craft.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;
import java.util.List;

/** Keeps the existing computer ID and part/facing states; the pad shares its occupied cell. */
public final class DesktopComputerBlock extends MapDecorStaticBlock {
    public static final BooleanProperty MOUSEPAD = BooleanProperty.create("mousepad");

    public DesktopComputerBlock(Properties properties) {
        super(properties, "stardewcraft:decor/common/computer_1", 0, 0, 1, 15, 11, 14);
        registerDefaultState(defaultBlockState().setValue(MOUSEPAD, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MOUSEPAD);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        if (!context.getLevel().getFluidState(context.getClickedPos()).isEmpty()) return null;
        return super.getStateForPlacement(context);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(PART) != Part.MAIN) return super.canSurvive(state, level, pos);
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                && (!(level.getBlockEntity(pos.below()) instanceof TableDisplayBlockEntity display)
                    || !display.hasDisplayItem());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                             Player player, InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(PART) == Part.MAIN && stack.is(ModItems.DESK_MOUSEPAD.get())) {
            if (state.getValue(MOUSEPAD)) return ItemInteractionResult.CONSUME;
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(MOUSEPAD, true), 3);
                if (!player.getAbilities().instabuild) stack.shrink(1);
                level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, .7f, 1);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (state.getValue(PART) == Part.MAIN && state.getValue(MOUSEPAD)
                && player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
            if (!level.isClientSide) {
                level.setBlock(pos, state.setValue(MOUSEPAD, false), 3);
                ItemStack pad = new ItemStack(ModItems.DESK_MOUSEPAD.get());
                if (!player.addItem(pad)) player.drop(pad, false);
                level.playSound(null, pos, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, .7f, 1);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (dropsSuppressed() || state.getValue(PART) == Part.EXTENSION) return List.of();
        return state.getValue(MOUSEPAD)
                ? List.of(new ItemStack(this), new ItemStack(ModItems.DESK_MOUSEPAD.get()))
                : List.of(new ItemStack(this));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // Creative removes the furniture body without a drop, but returns its installed accessory.
        if (!level.isClientSide && !dropsSuppressed() && player.isCreative()
                && state.getValue(PART) == Part.MAIN && state.getValue(MOUSEPAD)) {
            popResource(level, pos, new ItemStack(ModItems.DESK_MOUSEPAD.get()));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
