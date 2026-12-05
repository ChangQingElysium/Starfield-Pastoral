package com.stardew.craft.block.utility;

import com.stardew.craft.blockentity.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Town scenery never acquires a player owner. Only the museum's old display has contents. */
public final class TownMailboxBlock extends MapUtilityStaticBlock implements EntityBlock {
    public static final BlockPos MUSEUM = new BlockPos(112, 64, 45);

    public TownMailboxBlock(Properties properties) {
        super(properties, "stardewcraft:block/utility/mailbox", true);
    }

    @Override public String getDescriptionId() { return "block.stardewcraft.mailbox"; }

    @Override public Display newBlockEntity(BlockPos pos, BlockState state) {
        return MUSEUM.equals(pos) && state.getValue(PART) == Part.MAIN ? new Display(pos, state) : null;
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                        Player player, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof Display display) {
            if (!level.isClientSide) player.openMenu(display);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!level.isClientSide && !next.is(this) && level.getBlockEntity(pos) instanceof Display display)
            Containers.dropContents(level, pos, display);
        super.onRemove(state, level, pos, next, moving);
    }

    public static final class Display extends BaseContainerBlockEntity {
        private NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);

        public Display(BlockPos pos, BlockState state) { super(ModBlockEntities.TOWN_MAILBOX.get(), pos, state); }
        @Override protected Component getDefaultName() { return getBlockState().getBlock().getName(); }
        @Override public int getContainerSize() { return 27; }
        @Override protected NonNullList<ItemStack> getItems() { return items; }
        @Override protected void setItems(NonNullList<ItemStack> value) { items = value; }
        @Override protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
            return ChestMenu.threeRows(id, inventory, this);
        }
        @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            items.clear();
            ContainerHelper.loadAllItems(tag, items, registries);
        }
        @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            ContainerHelper.saveAllItems(tag, items, registries);
        }
    }
}
