package com.stardew.craft.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * CarpenterMenu geometry in canvas units, relative to the original xPositionOnScreen /
 * yPositionOnScreen: building viewer (drawTextureBox at -24,-4, 128×144, clipped 3 inside),
 * name scroll centred over the description box, description box (widened from 120 to 160
 * because text is drawn at scale 1), and the button row at +144. An optional column of text
 * buttons stands right of the description box for actions the original has no icon for.
 */
public final class SdvCarpenterFrame {
    public static final int VIEW_X = -24, VIEW_Y = -4, VIEW_W = 128, VIEW_H = 144,
            DESC_X = 108, DESC_Y = 20, DESC_W = 160, DESC_H = 120,
            ROW_Y = 144, BACK_X = 4, FORWARD_X = 64, COLUMN_GAP = 6, COLUMN_W = 100,
            BUTTON_STEP = 19;

    private SdvCarpenterFrame() {}

    /** Overall width (viewer left edge to description right edge, plus the optional column). */
    public static int width(boolean column) {
        return DESC_X + DESC_W - VIEW_X + (column ? COLUMN_GAP + COLUMN_W : 0);
    }

    public static final int HEIGHT = ROW_Y + 18;

    /** Origin x for a frame centred on the canvas. */
    public static int originX(int canvasWidth, boolean column) {
        return (canvasWidth - width(column)) / 2 - VIEW_X;
    }

    public static int originY(int canvasHeight) {
        return (canvasHeight - HEIGHT) / 2 + 2;
    }

    public static int descTextX(int x) {
        return x + DESC_X + 8;
    }

    public static int descTextWidth() {
        return DESC_W - 16;
    }

    public static int descRight(int x) {
        return x + DESC_X + DESC_W;
    }

    public static int columnX(int x) {
        return descRight(x) + COLUMN_GAP;
    }

    /** n-th icon button from the right end of the bottom row. */
    public static int rowButtonX(int x, int indexFromRight) {
        return descRight(x) - 18 - indexFromRight * BUTTON_STEP;
    }

    public static void paintViewer(GuiGraphics g, int x, int y, String artId) {
        SdvFarmArt.textureBox(g, x + VIEW_X, y + VIEW_Y, VIEW_W, VIEW_H);
        if (artId != null)
            SdvFarmArt.building(g, artId, x + VIEW_X + 3, y + VIEW_Y + 3, VIEW_W - 6, VIEW_H - 6);
    }

    public static void paintDescription(GuiGraphics g, int x, int y, Component title) {
        SdvFarmArt.textureBox(g, x + DESC_X, y + DESC_Y, DESC_W, DESC_H);
        if (title != null) SdvFarmArt.scrollTitleCentered(g, title, x + DESC_X + DESC_W / 2, y, DESC_W + 40);
    }

    /** "page / pages" between the arrows under the viewer. */
    public static void paintPage(GuiGraphics g, int x, int y, int page, int pages) {
        if (pages <= 1) return;
        Component text = Component.literal((page + 1) + " / " + pages);
        int tw = SdvFarmArt.font().width(text);
        SdvFarmArt.text(g, text, x + (BACK_X + FORWARD_X + 12) / 2 - tw / 2, y + ROW_Y + 2, SdvFarmArt.TEXT);
    }
}
