package com.stardew.craft.client.gui.specialorder;

import com.stardew.craft.client.gui.common.SdvItemGrabScreen;
import com.stardew.craft.menu.SdvItemGrabLayout;
import com.stardew.craft.menu.SpecialOrderDropBoxMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * QuestContainerMenu: the donation grid in its own dialogue box above the inventory, OK button only
 * (no trash, no receive arrows). Donation filtering, Qi sessions and commit stay in the menu.
 */
@SuppressWarnings("null")
public class SpecialOrderDropBoxScreen extends SdvItemGrabScreen<SpecialOrderDropBoxMenu> {

    public SpecialOrderDropBoxScreen(SpecialOrderDropBoxMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title,
                SdvItemGrabLayout.grid(SpecialOrderDropBoxMenu.COLS, SpecialOrderDropBoxMenu.ROWS));
    }

    @Override protected int containerSlots() { return SpecialOrderDropBoxMenu.DROPBOX_SIZE; }
    @Override protected boolean hasTrash() { return false; }
    @Override protected com.stardew.craft.client.gui.common.SdvItemGrabArt.Source receiveSource() { return null; }
}
