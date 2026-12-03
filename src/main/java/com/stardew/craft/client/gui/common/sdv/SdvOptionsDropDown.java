package com.stardew.craft.client.gui.common.sdv;

import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * OptionsDropDown: Cursors (433,451,3,3) box with smallFont text and the (437,450,10,11) button; when open the
 * list grows downward with a Color.Wheat row behind the hovered option.
 * <p>Press-drag-release works as in the original. A plain click (release without moving) leaves the list open
 * until the next click, which suits a mouse better.</p>
 */
public class SdvOptionsDropDown extends SdvOption {
    private static final int WHEAT = 0xFFF5DEB3;
    private final List<Component> display;
    private final IntSupplier selected;
    private final IntConsumer select;
    private boolean clicked, sticky;
    private int hovered, starting, pressY, dropY, recentSlotY;

    public SdvOptionsDropDown(Component label, List<Component> display, IntSupplier selected, IntConsumer select) {
        super(label);
        this.display = List.copyOf(display);
        this.selected = selected;
        this.select = select;
        Font small = SdvUi.small();
        // width = smallFont("Windowed Borderless Mode   ") + 48, widened for longer options (RecalculateBounds).
        bw = small.width("Windowed Borderless Mode   ") + 12;
        for (Component option : this.display) {
            int w = small.width(option);
            if (w >= bw - 12) bw = w + 16;
        }
        bh = 11;
    }

    /** Never wider than the page; longer options are ellipsized. */
    public void fitWidth(int maxWidth) { bw = Math.min(bw, Math.max(40, maxWidth)); }

    @Override public boolean overlayOpen() { return clicked; }

    private int listHeight() { return bh * display.size(); }

    private int optionAt(int ly) {
        return Math.max(0, Math.min(display.size() - 1, Math.floorDiv(ly - dropY, bh)));
    }

    @Override
    public boolean overlayContains(int lx, int ly) {
        return clicked && lx >= bx && lx < bx + bw - 12 && ly >= dropY && ly < dropY + listHeight();
    }

    @Override
    public void click(int lx, int ly) {
        if (greyedOut || display.isEmpty()) return;
        if (clicked && sticky) {
            if (overlayContains(lx, ly)) commit(optionAt(ly));
            else close(false);
            return;
        }
        starting = selected.getAsInt();
        hovered = starting;
        clicked = true;
        sticky = false;
        pressY = ly;
        SdvUi.play(ModSounds.SHWIP.get());
    }

    @Override
    public void held(int lx, int ly) {
        if (clicked) hovered = optionAt(ly);
    }

    @Override
    public void hover(int lx, int ly) {
        if (clicked && sticky && overlayContains(lx, ly)) hovered = optionAt(ly);
    }

    @Override
    public void released(int lx, int ly) {
        if (!clicked || sticky) return;
        if (Math.abs(ly - pressY) < 2 && contains(lx, ly)) {
            sticky = true;
            return;
        }
        if (overlayContains(lx, ly)) commit(optionAt(ly));
        else close(false);
    }

    private void commit(int index) {
        SdvUi.play(ModSounds.DRUMKIT6.get());
        clicked = false;
        sticky = false;
        if (index != selected.getAsInt()) select.accept(index);
    }

    /** Closes without choosing (focus lost, page changed). */
    public void close(boolean silent) {
        clicked = false;
        sticky = false;
        hovered = selected.getAsInt();
    }

    @Override
    public boolean key(int keyCode) {
        if (greyedOut || display.isEmpty()) return false;
        int current = clicked ? hovered : selected.getAsInt();
        if (keyCode == 262 || keyCode == 263 || (clicked && (keyCode == 264 || keyCode == 265))) {
            int delta = keyCode == 262 || keyCode == 264 ? 1 : -1;
            int next = Math.floorMod(current + delta, display.size());
            if (clicked) {
                hovered = next;
                SdvUi.play(ModSounds.SHINY4.get());
            } else {
                select.accept(next);
            }
            return true;
        }
        if (keyCode == 257 || keyCode == 335 || keyCode == 32) {
            if (clicked) commit(hovered);
            else { click(bx, by); sticky = true; }
            return true;
        }
        if (keyCode == 256 && clicked) {
            close(false);
            return true;
        }
        return false;
    }

    @Override
    public void draw(GuiGraphics g, int slotX, int slotY, Context context) {
        recentSlotY = slotY;
        dropY = Math.min(by, context.canvasHeight() - listHeight() - slotY);
        super.draw(g, slotX, slotY, context);
        if (clicked) return;
        float alpha = greyedOut ? SdvUi.GREYED : 1.0F;
        SdvUi.textureBox(g, 433, 451, 3, slotX + bx, slotY + by, bw - 12, bh, false, alpha);
        int index = selected.getAsInt();
        if (index >= 0 && index < display.size()) {
            Font small = SdvUi.small();
            Component shown = com.stardew.craft.client.gui.common.GuiText.ellipsize(small, display.get(index), bw - 14);
            g.drawString(small, shown, slotX + bx + 1, slotY + by + 2, SdvUi.alpha(SdvUi.TEXT, alpha), false);
        }
        SdvUi.cursors(g, slotX + bx + bw - 12, slotY + by, 437, 450, 10, 11, alpha);
    }

    @Override
    public void drawOverlay(GuiGraphics g, int slotX, int slotY, Context context) {
        if (!clicked) return;
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        int x = slotX + bx, y = slotY + dropY, w = bw - 12;
        SdvUi.textureBox(g, 433, 451, 3, x, y, w, listHeight(), false, 1.0F);
        Font small = SdvUi.small();
        for (int i = 0; i < display.size(); i++) {
            if (i == hovered) g.fill(x, y + i * bh, x + w, y + (i + 1) * bh, WHEAT);
            Component shown = com.stardew.craft.client.gui.common.GuiText.ellipsize(small, display.get(i), w - 2);
            g.drawString(small, shown, x + 1, y + 2 + bh * i, SdvUi.TEXT, false);
        }
        SdvUi.cursorsTint(g, slotX + bx + bw - 12, slotY + by, 437, 450, 10, 11, WHEAT);
        g.pose().popPose();
    }

    @Override
    public boolean labelTruncated(int x, Context context) { return super.labelTruncated(x, context); }
}
