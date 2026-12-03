package com.stardew.craft.client.gui.auction;

import com.stardew.craft.client.gui.SdvFarmArt;
import com.stardew.craft.client.gui.common.sdv.SdvMenuParts;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Original Stardew parts for the auction screens (no auction-specific art): the dialogue box frame,
 * ShopMenu item slot (Cursors 384,373 frame), OptionsButton buttons, LooseSprites/textBox fields, the
 * small partition and the Billboard calendar "today" box for the chosen date.
 */
final class AuctionUi {
    /** Game1.textColor family used by the farm menus. */
    static final int INK = SdvFarmArt.TEXT, BODY = SdvFarmArt.TEXT, MUTED = SdvFarmArt.MUTED;
    static final int GOLD = SdvFarmArt.TEXT, ERROR = SdvFarmArt.RED, CREAM = SdvFarmArt.TEXT;
    private AuctionUi() { }

    /** Game1.drawDialogueBox frame around the whole screen. */
    static void frame(GuiGraphics g, int x, int y, int w, int h) {
        SdvFarmArt.dialogueBox(g, x, y, w, h);
    }

    /** IClickableMenu.drawHorizontalPartition (small). */
    static void rule(GuiGraphics g, int x, int y, int w) {
        SdvMenuParts.partition(g, x - 4, y - 7, w + 8);
    }

    /** OptionsButton frame with the option highlight when hot. */
    static void button(GuiGraphics g, int x, int y, int w, int h, boolean active, boolean hot) {
        SdvMenuParts.button(g, x, y, w, h, active, hot);
    }

    /** LooseSprites/textBox, 12 units high, vertically centred in the given band. */
    static void field(GuiGraphics g, int x, int y, int w, int h) {
        SdvFarmArt.textBox(g, x, y + (h - 12) / 2, w);
    }

    /** ShopMenu / ItemGrab item frame (Cursors 384,373,18,18). */
    static void slot(GuiGraphics g, int x, int y, int w, int h) {
        SdvFarmArt.itemBox(g, x, y, w, h, false);
    }

    /** Billboard calendar: the red box drawn around the current day. */
    static void chosen(GuiGraphics g, int x, int y, int w, int h) {
        SdvMenuParts.today(g, x, y, w, h, 1);
    }

    static void highlight(GuiGraphics g, int x, int y, int w, int h) {
        SdvFarmArt.highlight(g, x, y, w, h);
    }
}
