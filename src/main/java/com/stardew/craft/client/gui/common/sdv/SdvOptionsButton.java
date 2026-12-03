package com.stardew.craft.client.gui.common.sdv;

import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** OptionsButton: Cursors (432,439,9,9) texture box with shadow, dialogueFont label centered. */
public class SdvOptionsButton extends SdvOption {
    private final Runnable action;

    public SdvOptionsButton(Component label, Runnable action) {
        super(label);
        this.action = action;
        bx = 8;
        by = 0;
        bw = SdvUi.dialogue().width(this.label) + 16;
        bh = 17;
    }

    /** Clamp to the slot so long translations never leave the page. */
    public void fitWidth(int slotWidth) {
        bw = Math.min(bw, Math.max(24, slotWidth - bx - 8));
    }

    @Override
    public void click(int lx, int ly) {
        if (greyedOut || action == null) return;
        SdvUi.play(ModSounds.BIG_SELECT.get());
        action.run();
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
    public boolean sideLabel() { return false; }

    @Override
    public boolean labelTruncated(int x, Context context) {
        return SdvUi.dialogue().width(label) > bw - 8;
    }

    @Override
    public void draw(GuiGraphics g, int slotX, int slotY, Context context) {
        float alpha = greyedOut ? SdvUi.GREYED : 1.0F;
        SdvUi.textureBox(g, 432, 439, 9, slotX + bx, slotY + by, bw, bh, true, alpha);
        Font font = SdvUi.dialogue();
        Component shown = com.stardew.craft.client.gui.common.GuiText.ellipsize(font, label, Math.max(1, bw - 8));
        int tx = slotX + bx + bw / 2 - font.width(shown) / 2;
        int ty = slotY + by + bh / 2 - SdvUi.line(font) / 2;
        SdvUi.shadowed(g, font, shown.getVisualOrderText(), tx, ty, SdvUi.alpha(SdvUi.TEXT, alpha), 1.0F);
    }
}
