package com.stardew.craft.client.gui;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Base for screens laid out on the CarpenterMenu frame ({@link SdvCarpenterFrame}). */
public abstract class SdvCarpenterScreen extends SdvFarmMenuScreen {
    protected SdvCarpenterScreen(Component title, Screen parent) {
        super(title, parent);
    }

    /** Whether the text-button column right of the description box is used. */
    protected boolean column() {
        return false;
    }

    @Override
    protected final int preferredWidth() {
        return SdvCarpenterFrame.width(column());
    }

    @Override
    protected final int preferredHeight() {
        return SdvCarpenterFrame.HEIGHT + 4;
    }

    @Override
    protected int marginX() {
        return 16;
    }

    @Override
    protected int marginY() {
        return 16;
    }

    /** CarpenterMenu xPositionOnScreen in canvas units. */
    protected final int ox() {
        return x - SdvCarpenterFrame.VIEW_X;
    }

    /** CarpenterMenu yPositionOnScreen in canvas units. */
    protected final int oy() {
        return y + 4;
    }

    /** Text button in the side column, slot 0 at the top of the description box. */
    protected final net.minecraft.client.gui.components.Button columnButton(Component label, int slot, Runnable action) {
        return textButton(label, SdvCarpenterFrame.columnX(ox()), oy() + SdvCarpenterFrame.DESC_Y + slot * 20,
                SdvCarpenterFrame.COLUMN_W, 16, action);
    }

    /** Icon button in the bottom row, counted from the right edge of the description box. */
    protected final net.minecraft.client.gui.components.Button rowButton(Component tooltip, int indexFromRight,
                                                                        SdvFarmArt.Sprite sprite, Runnable action) {
        return iconButton(tooltip, SdvCarpenterFrame.rowButtonX(ox(), indexFromRight),
                oy() + SdvCarpenterFrame.ROW_Y, sprite, action);
    }
}
