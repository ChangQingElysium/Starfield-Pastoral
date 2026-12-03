package com.stardew.craft.client.gui.common.sdv;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** OptionsSlider: 48x6 track from Cursors (403,383,6,6) with the (420,441,10,6) knob; value 0..100. */
public class SdvOptionsSlider extends SdvOption {
    private final IntSupplier getter;
    private final IntConsumer setter;

    public SdvOptionsSlider(Component label, IntSupplier getter, IntConsumer setter) {
        super(label);
        this.getter = getter;
        this.setter = setter;
        bw = 48;
        bh = 6;
    }

    @Override
    public void held(int lx, int ly) {
        if (greyedOut) return;
        int value;
        if (lx < bx) value = 0;
        else if (lx > bx + bw - 10) value = 100;
        else value = (int) ((lx - bx) / (float) (bw - 10) * 100F);
        if (value != getter.getAsInt()) setter.accept(value);
    }

    @Override
    public void click(int lx, int ly) { held(lx, ly); }

    @Override
    public boolean key(int keyCode) {
        if (greyedOut) return false;
        if (keyCode == 262 || keyCode == 263) {
            setter.accept(Math.max(0, Math.min(100, getter.getAsInt() + (keyCode == 262 ? 10 : -10))));
            return true;
        }
        return false;
    }

    @Override
    public void draw(GuiGraphics g, int slotX, int slotY, Context context) {
        super.draw(g, slotX, slotY, context);
        float alpha = greyedOut ? SdvUi.GREYED : 1.0F;
        SdvUi.textureBox(g, 403, 383, 6, slotX + bx, slotY + by, bw, bh, false, alpha);
        int value = Math.max(0, Math.min(100, getter.getAsInt()));
        SdvUi.cursors(g, slotX + bx + (bw - 10) * value / 100, slotY + by, 420, 441, 10, 6, alpha);
    }
}
