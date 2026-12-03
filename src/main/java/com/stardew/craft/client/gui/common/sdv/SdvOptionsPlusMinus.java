package com.stardew.craft.client.gui.common.sdv;

import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/** OptionsPlusMinus: Cursors (177,345,7,8) minus and (184,345,7,8) plus around the dialogueFont value. */
public class SdvOptionsPlusMinus extends SdvOption {
    private final List<Component> display;
    private final IntSupplier selected;
    private final IntConsumer select;
    private Component minusTooltip, plusTooltip;

    public SdvOptionsPlusMinus(Component label, List<Component> display, IntSupplier selected, IntConsumer select) {
        super(label);
        this.display = List.copyOf(display);
        this.selected = selected;
        this.select = select;
        Font font = SdvUi.dialogue();
        int text = 0;
        for (Component option : this.display) text = Math.max(text, font.width(option) + 7);
        // bounds = (x, y, 56 + txtSize, 32); minus (x, 16, 28, 32); plus (Right - 32, 16, 28, 32).
        bw = 14 + text;
        bh = 8;
    }

    public SdvOptionsPlusMinus buttonTooltips(Component minus, Component plus) {
        minusTooltip = minus;
        plusTooltip = plus;
        return this;
    }

    private int minusX() { return bx; }
    private int plusX() { return bx + bw - 8; }

    private void change(int delta) {
        if (greyedOut || display.isEmpty()) return;
        int current = selected.getAsInt();
        int next = Math.max(0, Math.min(display.size() - 1, current + delta));
        if (next != current) {
            SdvUi.play(ModSounds.DRUMKIT6.get());
            select.accept(next);
        }
    }

    @Override
    public void click(int lx, int ly) {
        if (lx >= minusX() && lx < minusX() + 7 && ly >= 4 && ly < 12) change(-1);
        else if (lx >= plusX() && lx < plusX() + 7 && ly >= 4 && ly < 12) change(1);
    }

    @Override
    public boolean key(int keyCode) {
        if (keyCode == 262 || keyCode == 263) {
            change(keyCode == 262 ? 1 : -1);
            return true;
        }
        return false;
    }

    @Override
    public Component tooltipAt(int lx, int ly) {
        if (minusTooltip != null && lx >= minusX() && lx < minusX() + 7 && ly >= 4 && ly < 12) return minusTooltip;
        if (plusTooltip != null && lx >= plusX() && lx < plusX() + 7 && ly >= 4 && ly < 12) return plusTooltip;
        return super.tooltipAt(lx, ly);
    }

    @Override
    public void draw(GuiGraphics g, int slotX, int slotY, Context context) {
        float alpha = greyedOut ? SdvUi.GREYED : 1.0F;
        int index = selected.getAsInt();
        SdvUi.cursors(g, slotX + minusX(), slotY + 4, 177, 345, 7, 8, alpha * (index == 0 ? 0.5F : 1.0F));
        if (index >= 0 && index < display.size()) {
            g.drawString(SdvUi.dialogue(), display.get(index), slotX + minusX() + 8, slotY + 4, SdvUi.TEXT, false);
        }
        SdvUi.cursors(g, slotX + plusX(), slotY + 4, 184, 345, 7, 8,
                alpha * (index == display.size() - 1 ? 0.5F : 1.0F));
        super.draw(g, slotX, slotY, context);
    }
}
