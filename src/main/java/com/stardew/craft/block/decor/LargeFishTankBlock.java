package com.stardew.craft.block.decor;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.aquarium.AquariumRules;
import com.stardew.craft.blockentity.AquariumBlockEntity;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import com.stardew.craft.port.net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** Freestanding aquariums with one shared inventory across all occupied cells. */
public class LargeFishTankBlock extends MapDecorStaticBlock implements EntityBlock {
    public enum Design {
        JUNGLE("jungle_fish_tank", 4, 40, 2), MODERN("modern_fish_tank", 2, 38, 1), SMALL("small_fish_tank", 2, 32, 1), LARGE("large_fish_tank", 4, 40, 2),
        DELUXE("deluxe_fish_tank", 5, 40, 2), SANCTUARY("aquatic_sanctuary", 7, 41, 2);

        public final String model;
        public final int width;
        public final int height;

        public final int depth;

        Design(String model, int width, int height, int depth) {
            this.depth = depth;
            this.model = model;
            this.width = width;
            this.height = height;
        }
    }

    public final Design design;
    public LargeFishTankBlock(Properties properties) { this(properties, Design.LARGE); }
    public LargeFishTankBlock(Properties properties, Design design) {
        super(properties, "stardewcraft:block/" + design.model);
        this.design = design;
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        // The modern porthole faces north in the model. The older tanks present their south face.
        var facing = design == Design.MODERN ? context.getHorizontalDirection().getOpposite()
                : context.getHorizontalDirection();
        return canPlaceAtFacing(context.getLevel(), context.getClickedPos(), facing, context)
                ? defaultBlockState().setValue(PART, Part.MAIN).setValue(FACING, facing) : null;
    }
    @Override protected VoxelShape canonicalShape() { return Block.box(0, 0, 0, design.width * 16, design.height, design.depth * 16); }
    @Override protected boolean canPlaceAtFacing(Level level, BlockPos pos, Direction facing, BlockPlaceContext context) {
        if (!super.canPlaceAtFacing(level, pos, facing, context)) return false;
        for (CellOffset cell : occupiedOffsets(facing)) {
            BlockPos target = pos.offset(cell.dx(), cell.dy(), cell.dz());
            if (!level.hasChunkAt(target) || level.isOutsideBuildHeight(target) || !level.getWorldBorder().isWithinBounds(target)) return false;
            if (cell.dy() == 0 && !Block.canSupportCenter(level, target.below(), Direction.UP)) return false;
            if (context.getPlayer() != null && !context.getPlayer().mayUseItemAt(target, context.getClickedFace(), context.getItemInHand())) return false;
        }
        return level.isUnobstructed(defaultBlockState().setValue(FACING, facing), pos,
                context.getPlayer() == null ? CollisionContext.empty() : CollisionContext.of(context.getPlayer()));
    }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.MAIN ? new AquariumBlockEntity(pos, state) : null;
    }
    @Override public ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        interact(held, state, level, pos, player);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        interact(ItemStack.EMPTY, state, level, pos, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    private void interact(ItemStack held, BlockState state, Level level, BlockPos pos, Player player) {
        if (level.isClientSide || !player.mayBuild()) return;
        BlockPos main = findMainPos(level, pos, state);
        if (main == null || !(level.getBlockEntity(main) instanceof AquariumBlockEntity tank)) return;
        if (!player.isShiftKeyDown() && AquariumRules.kind(held) != AquariumRules.Kind.INVALID) {
            if (tank.insert(held) >= 0) {
                com.stardew.craft.port.PortItemStacks.consume(held, 1, player);
                level.playSound(null, main, ModSounds.DROP_ITEM_IN_WATER.get(), SoundSource.BLOCKS, .65f, 1);
            } else player.displayClientMessage(Component.translatable("stardewcraft.aquarium.full"), true);
        } else player.openMenu(tank);
    }
    protected ItemStack packed(AquariumBlockEntity tank) {
        var stack = this instanceof PaintedFurniture painted ? painted.packed(tank.getBlockState()) : new ItemStack(this);
        if (!tank.isEmpty()) {
            // BlockItem restores these components on placement; no custom packet or item-ID conversion.
            var data = tank.saveWithoutMetadata();
            data.putString("id", "stardewcraft:large_fish_tank");
            PortItemData.set(stack, DataComponents.BLOCK_ENTITY_DATA, CustomData.of(data));
        }
        return stack;
    }
    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) { return List.of(); }
    @Override protected ItemStack extensionRemovalDrop(Level level, BlockPos mainPos) { return ItemStack.EMPTY; }
    @Override public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos main = findMainPos(level, pos, state);
        if (main != null && level.getBlockEntity(main) instanceof AquariumBlockEntity tank)
            tank.discardEmptyOnRemoval = player.isCreative();
        super.playerWillDestroy(level, pos, state, player);
    }
    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide && !dropsSuppressed()
                && level.getBlockEntity(pos) instanceof AquariumBlockEntity tank) {
            if (!tank.discardEmptyOnRemoval || !tank.isEmpty()) Block.popResource(level, pos, packed(tank));
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
