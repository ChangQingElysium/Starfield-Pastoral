package com.stardew.craft.menu;

import com.stardew.craft.festival.SpiritEveMazeChest;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** An overflow award is an entitlement in player NBT. The first cell is only its preview. */
public final class SpiritEveRewardMenu extends AbstractContainerMenu {
    private final int year;
    private final Inventory owner;

    public SpiritEveRewardMenu(int id, Inventory inventory) {
        this(id, inventory, 0);
    }

    public SpiritEveRewardMenu(int id, Inventory inventory, int year) {
        super(ModMenuTypes.SPIRIT_EVE_REWARD.get(), id);
        this.year = year;
        this.owner = inventory;
        var preview = new SimpleContainer(1);
        if (year > 0) preview.setItem(0, SpiritEveMazeChest.reward(year));
        addSlot(new Slot(preview, 0, 0, 0) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) { return false; }
        });
        for (int i = 0; i < 36; i++) {
            addSlot(new Slot(inventory, (i + 9) % 36, 0, 0));
        }
    }

    @Override public boolean stillValid(Player player) {
        return player == owner.player && (!(player instanceof ServerPlayer server)
            || SpiritEveMazeChest.pendingYear(server) == year);
    }

    @Override public void clicked(int slot, int button, ClickType type, Player player) {
        if (slot == 0) {
            if ((type == ClickType.PICKUP || type == ClickType.QUICK_MOVE) && getCarried().isEmpty()
                    && player instanceof ServerPlayer server && stillValid(player)) {
                SpiritEveMazeChest.collect(server, year);
            }
            return;
        }
        super.clicked(slot, button, type, player);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
