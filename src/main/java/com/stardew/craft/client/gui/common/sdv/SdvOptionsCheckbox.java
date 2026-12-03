package com.stardew.craft.client.gui.common.sdv;

import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** OptionsCheckbox: Cursors (227,425,9,9) unchecked / (236,425,9,9) checked at zoom 4, label to the right. */
public class SdvOptionsCheckbox extends SdvOption {
    private final BooleanSupplier getter;
    private final Consumer<Boolean> setter;

    public SdvOptionsCheckbox(Component label, BooleanSupplier getter, Consumer<Boolean> setter) {
        super(label);
        this.getter = getter;
        this.setter = setter;
    }

    public boolean checked() { return getter.getAsBoolean(); }

    /** Our settings rows toggle from the whole slot, not only the 9x9 box. */
    @Override
    public boolean hit(int lx, int ly, int slotWidth, int slotHeight) {
        return lx >= 0 && lx < slotWidth && ly >= 0 && ly < slotHeight;
    }

    @Override
    public void click(int lx, int ly) {
        if (greyedOut) return;
        SdvUi.play(ModSounds.DRUMKIT6.get());
        setter.accept(!getter.getAsBoolean());
    }

    @Override
    public boolean key(int keyCode) {
        if (keyCode == 257 || keyCode == 335 || keyCode == 32) {
            click(bx, by);
            return true;
        }
        return false;
    }

    @Override
    public void draw(GuiGraphics g, int slotX, int slotY, Context context) {
        SdvUi.cursors(g, slotX + bx, slotY + by, checked() ? 236 : 227, 425, 9, 9, greyedOut ? SdvUi.GREYED : 1.0F);
        super.draw(g, slotX, slotY, context);
    }
}
