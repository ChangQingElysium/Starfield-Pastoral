package com.stardew.craft.block.utility;

import com.stardew.craft.block.decor.PaintedCounterPropBlock;
import com.stardew.craft.block.decor.BookPileBlock;
import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import com.stardew.craft.port.net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import com.stardew.craft.port.PortBlockInteraction;

/** One placeable counter, with connected edges and one real item on each worktop. */
public final class JojaCounterBlock extends Block implements EntityBlock, PortBlockInteraction {
    public static final IntegerProperty CONNECTIONS = IntegerProperty.create("connections", 0, 15);

    public JojaCounterBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CONNECTIONS, 0));
    }

    public static int connectionBit(Direction direction) {
        return switch (direction) {
            case NORTH -> 1;
            case EAST -> 2;
            case SOUTH -> 4;
            case WEST -> 8;
            default -> 0;
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CONNECTIONS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        int mask = 0;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (context.getLevel().getBlockState(context.getClickedPos().relative(direction)).is(this)) {
                mask |= connectionBit(direction);
            }
        }
        return defaultBlockState().setValue(CONNECTIONS, mask);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        int bit = connectionBit(direction);
        int mask = state.getValue(CONNECTIONS);
        return state.setValue(CONNECTIONS, neighborState.is(this) ? mask | bit : mask & ~bit);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        int mask = 0;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if ((state.getValue(CONNECTIONS) & connectionBit(direction)) != 0) {
                mask |= connectionBit(rotation.rotate(direction));
            }
        }
        return state.setValue(CONNECTIONS, mask);
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        int mask = 0;
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if ((state.getValue(CONNECTIONS) & connectionBit(direction)) != 0) {
                mask |= connectionBit(mirror.mirror(direction));
            }
        }
        return state.setValue(CONNECTIONS, mask);
    }

    @Override
    public boolean canBeReplaced(BlockState state, Fluid fluid) {
        return false;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TableDisplayBlockEntity(pos, state);
    }

    // PORT(1.20.1): replay the 1.21 useItemOn/useWithoutItem dispatch.
    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        return PortBlockInteraction.dispatch(this, state, level, pos, player, hand, hit);
    }

    @Override
    public ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        // Native tabletop props occupy the space above the worktop, rather than a miniature display slot.
        if (stack.is(com.stardew.craft.item.ModItems.DESK_STATIONERY.get())
                || stack.is(com.stardew.craft.item.ModItems.COMPUTER.get())
                || (stack.getItem() instanceof BlockItem item && (item.getBlock() instanceof PaintedCounterPropBlock
                    || item.getBlock() instanceof BookPileBlock))
                || stack.is(com.stardew.craft.item.ModItems.WHITE_TEACUP.get())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        // Leave side clicks and sneak clicks available for assembling the counter or placing props.
        if (hit.getDirection() != Direction.UP || player.isShiftKeyDown() || stack.isEmpty()
                || !(level.getBlockEntity(pos) instanceof TableDisplayBlockEntity display)
                || display.hasDisplayItem() || !level.isEmptyBlock(pos.above())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            display.setDisplayItem(stack, Direction.fromYRot(player.getYRot()).toYRot());
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.7f, 1.0f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (hit.getDirection() != Direction.UP || player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()
                || !(level.getBlockEntity(pos) instanceof TableDisplayBlockEntity display)
                || !display.hasDisplayItem()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            ItemStack removed = display.removeDisplayItem();
            if (!player.addItem(removed)) {
                player.drop(removed, false);
            }
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7f, 1.0f);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!state.is(replacement.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof TableDisplayBlockEntity display
                && display.hasDisplayItem()) {
            popResource(level, pos, display.removeDisplayItem());
        }
        super.onRemove(state, level, pos, replacement, moving);
    }
}
