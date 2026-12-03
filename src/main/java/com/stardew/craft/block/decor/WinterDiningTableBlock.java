package com.stardew.craft.block.decor;

import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import com.stardew.craft.core.ModTags;
import com.stardew.craft.event.FarmAreaProtectionEvents;
import com.stardew.craft.item.WallpaperBlockItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import com.stardew.craft.port.net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import com.stardew.craft.port.PortBlockInteraction;

/** Winter furniture shares one display slot per table, including multi-cell dining tables. */
public class WinterDiningTableBlock extends DesertPrizeFurniture implements EntityBlock, PortBlockInteraction {
    private final int displayColumn;
    private final int topHeight;
    private final double centerAcross, centerInward;

    public WinterDiningTableBlock(String model, int width, int depth) {
        this(model, width, depth, Properties.of().noOcclusion().strength(.6F).sound(SoundType.WOOD), 16);
    }

    protected WinterDiningTableBlock(String model, int width, int depth, Properties properties, int topHeight) {
        super(properties, model.contains(":") ? model : "stardewcraft:block/ice_festival/" + model, width, 1, depth, Mount.FLOOR,
                0, 0, 0, width * 16, topHeight, depth * 16);
        this.topHeight = topHeight;
        this.displayColumn = width / 2;
        this.centerAcross = (width - 1) * .5 - displayColumn;
        this.centerInward = (depth - 1) * .5;
    }

    public BlockPos displayPosition(BlockPos main, Direction facing) {
        return main.relative(facing.getClockWise(), displayColumn);
    }

    public Vec3 displayCenter(Direction facing) {
        Direction across = facing.getClockWise(), inward = facing.getOpposite();
        return new Vec3(.5 + across.getStepX() * centerAcross + inward.getStepX() * centerInward,
                topHeight / 16.0, .5 + across.getStepZ() * centerAcross + inward.getStepZ() * centerInward);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(CELL) == displayColumn ? new TableDisplayBlockEntity(pos, state) : null;
    }

    private @Nullable TableDisplayBlockEntity display(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos main = findMainPos(level, pos, state);
        if (main == null || level instanceof ServerLevel server && player instanceof ServerPlayer farmer
                && !FarmAreaProtectionEvents.canModifyDecorationAt(farmer, server, main)) return null;
        BlockPos middle = displayPosition(main, state.getValue(FACING));
        return level.getBlockEntity(middle) instanceof TableDisplayBlockEntity table ? table : null;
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
        if (stack.isEmpty() || player.isShiftKeyDown()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (stack.is(ModTags.Items.BIG_CRAFTABLES) || stack.is(ModTags.Items.TOOLS) || stack.isDamageableItem()
                || stack.getItem() instanceof WallpaperBlockItem
                || stack.getItem() instanceof BlockItem item && item.getBlock() instanceof MapDecorStaticBlock decor
                && decor.localOccupiedOffsets().stream().anyMatch(cell -> cell.dx() != 0 || cell.dz() != 0)) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        TableDisplayBlockEntity table = display(level, pos, state, player);
        if (table == null || table.hasDisplayItem()) return ItemInteractionResult.FAIL;
        if (!level.isClientSide) {
            table.setDisplayItem(stack, player.getDirection().toYRot());
            com.stardew.craft.port.PortItemStacks.consume(stack, 1, player);
            level.playSound(null, table.getBlockPos(), SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, .7F, 1);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        TableDisplayBlockEntity table = display(level, pos, state, player);
        if (player.isShiftKeyDown() || table == null || !table.hasDisplayItem()) return InteractionResult.PASS;
        if (!level.isClientSide) {
            ItemStack item = table.removeDisplayItem();
            if (!player.addItem(item)) player.drop(item, false);
            level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, .7F, 1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                && super.canSurvive(state, level, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof TableDisplayBlockEntity table && table.hasDisplayItem()) {
            popResource(level, pos, table.removeDisplayItem());
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
