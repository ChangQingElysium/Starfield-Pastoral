package com.stardew.craft.client.gui;

import com.stardew.craft.client.gui.common.SdvItemGrabArt;
import com.stardew.craft.client.gui.common.SdvItemGrabScreen;
import com.stardew.craft.menu.SdvItemGrabLayout;
import com.stardew.craft.menu.ShippingBinMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * ItemGrabMenu.initializeShippingBin: only the player inventory, snapped to the bottom of the
 * screen, with the lastShippedHolder (Cursors 293,360,24,24 and its 325,448 / 325,452 posts) above.
 * Our deposit slot sits inside the holder, so dropping a stack there still ships it server-side.
 */
@SuppressWarnings("null")
public class ShippingBinScreen extends SdvItemGrabScreen<ShippingBinMenu> {
    /** Holder: xPositionOnScreen + width / 2 - 48, inventory box top - 68px. */
    private static final int HOLDER = 24;
    private static final int TOP_SPACE = 20;

    public ShippingBinScreen(ShippingBinMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, SdvItemGrabLayout.inventoryOnly(TOP_SPACE));
    }

    @Override protected int containerSlots() { return 1; }

    private int holderX() { return layout.inventoryBoxX() + SdvItemGrabLayout.MENU_WIDTH / 2 - HOLDER / 2 + 5; }
    private int holderY() { return layout.inventoryBoxY() - 17; }

    @Override
    protected void init() {
        super.init();
        // snapToBottom: the menu's lower edge rests spaceToClearTopBorder below the viewport bottom.
        topPos = Math.max(0, height - 8 - imageHeight);
    }

    @Override
    protected void placeSlots() {
        super.placeSlots();
        var slot = menu.slots.get(0);
        slot.x = holderX() + 4;
        slot.y = holderY() + 4;
    }

    @Override public int minimumCanvasHeight() { return imageHeight + 8; }

    @Override
    protected void renderExtras(GuiGraphics g, int mouseX, int mouseY) {
        int x = leftPos + holderX(), y = topPos + holderY();
        SdvItemGrabArt.cursors(g, x, y, 293, 360, HOLDER, HOLDER);
        SdvItemGrabArt.cursors(g, x - 2, y + HOLDER - 25, 325, 448, 5, 14);
        SdvItemGrabArt.cursors(g, x + 21, y + HOLDER - 25, 325, 448, 5, 14);
        SdvItemGrabArt.cursors(g, x - 2, y + HOLDER - 11, 325, 452, 5, 13);
        SdvItemGrabArt.cursors(g, x + 21, y + HOLDER - 11, 325, 452, 5, 13);
    }

    @Override protected SdvItemGrabArt.Source receiveSource() { return null; }
}
