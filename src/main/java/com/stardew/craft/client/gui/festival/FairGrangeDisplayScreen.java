package com.stardew.craft.client.gui.festival;

import com.stardew.craft.client.gui.common.SdvItemGrabArt;
import com.stardew.craft.client.gui.common.SdvItemGrabScreen;
import com.stardew.craft.menu.FairGrangeDisplayMenu;
import com.stardew.craft.menu.SdvItemGrabLayout;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** StorageContainer(grangeDisplay, 9, 3): a 3 x 3 grid box above the inventory, trash and OK. */
@SuppressWarnings("null")
public class FairGrangeDisplayScreen extends SdvItemGrabScreen<FairGrangeDisplayMenu> {

    public FairGrangeDisplayScreen(FairGrangeDisplayMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title,
                SdvItemGrabLayout.grid(FairGrangeDisplayMenu.COLS, FairGrangeDisplayMenu.ROWS));
    }

    @Override protected int containerSlots() { return FairGrangeDisplayMenu.DISPLAY_SIZE; }
    @Override protected SdvItemGrabArt.Source receiveSource() { return null; }
}
