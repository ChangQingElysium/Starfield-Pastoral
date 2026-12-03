package com.stardew.craft.client.gui.common.sdv;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * OptionsTextEntry: a textured TextBox the width of a drop-down, label to the right. The EditBox is not a screen
 * widget; the hosting list forwards keys and characters while it has focus.
 */
public class SdvOptionsTextEntry extends SdvOption {
    private final SdvTextBox box;

    public SdvOptionsTextEntry(Component label, SdvTextBox box) {
        super(label);
        this.box = box;
        bw = SdvUi.small().width("Windowed Borderless Mode   ") + 12;
        bh = 11;
        box.setWidth(bw);
    }

    public SdvTextBox box() { return box; }

    public void fitWidth(int maxWidth) {
        bw = Math.min(bw, Math.max(40, maxWidth));
        box.setWidth(bw);
    }

    @Override
    public void click(int lx, int ly) {
        box.setFocused(true);
        box.mouseClicked(box.getX() + lx - (bx - 2), box.getY() + ly - by, 0);
    }

    @Override
    public void draw(GuiGraphics g, int slotX, int slotY, Context context) {
        // textBox.X = slotX + bounds.Left - 8, Y = slotY + bounds.Top.
        box.setX(slotX + bx - 2);
        box.setY(slotY + by);
        box.render(g, -1, -1, 0);
        super.draw(g, slotX, slotY, context);
    }
}
