package com.stardew.craft.gingerisland;

import com.stardew.craft.menu.ModMenuTypes;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;

/** SDV opens an ItemGrabMenu for only the remainder and drops anything left on close. */
public class ParcelOverflowMenu extends ChestMenu {
    public ParcelOverflowMenu(int id, Inventory inventory) { this(id, inventory, ItemStack.EMPTY); }
    public ParcelOverflowMenu(int id, Inventory inventory, ItemStack remainder) {
        super(ModMenuTypes.PARCEL_OVERFLOW.get(), id, inventory, new SimpleContainer(36), 4);
        getContainer().setItem(0, remainder);
    }
    @Override public ItemStack quickMoveStack(Player player, int slot) {
        return slot < 36 ? super.quickMoveStack(player, slot) : ItemStack.EMPTY;
    }
    @Override public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide) {
            var grid = getContainer();
            for (int i = 0; i < grid.getContainerSize(); i++) {
                var leftover = grid.removeItemNoUpdate(i);
                if (!leftover.isEmpty()) player.drop(leftover, false);
            }
        }
    }
}
