package com.stardew.craft.client.gui.common.sdv;

import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The slot list of StardewValley.Menus.OptionsPage: seven option slots inside the menu bounds, up/down arrows
 * (421,459)/(421,472) and the (435,463) scroll thumb on its (403,383) runner, all right of the menu.
 * <p>Kept from our screens: wheel and PgUp/PgDn scrolling, keyboard focus (Up/Down to move, Enter/Space and
 * Left/Right to operate), and full-label tooltips when a translation has to be shortened.</p>
 */
public final class SdvOptionsList {
    public static final int SLOTS = 7;
    private final List<SdvOption> options = new ArrayList<>();
    private int menuX, menuY, menuW, menuH, canvasH;
    private int index;
    private int focus = -1;
    private boolean keyboardFocus;
    private SdvOption pressed;
    private int pressedSlot = -1;
    private boolean draggingThumb;

    public List<SdvOption> options() { return options; }

    public void clear() {
        options.clear();
        index = 0;
        focus = -1;
        pressed = null;
    }

    public void add(SdvOption option) { options.add(option); }

    public void layout(int menuX, int menuY, int menuW, int menuH, int canvasHeight) {
        this.menuX = menuX;
        this.menuY = menuY;
        this.menuW = menuW;
        this.menuH = menuH;
        this.canvasH = canvasHeight;
        for (SdvOption option : options) {
            if (option instanceof SdvOptionsButton button) button.fitWidth(slotW());
            if (option instanceof SdvOptionsDropDown drop) drop.fitWidth(slotW() / 2);
            if (option instanceof SdvOptionsTextEntry entry) entry.fitWidth(slotW() / 2);
        }
        index = Math.max(0, Math.min(index, maxIndex()));
    }

    /** optionSlots: (x + 16, y + 100 + i * ((height - 128) / 7), width - 32, (height - 128) / 7 + 4). */
    public int slotX() { return menuX + 4; }
    public int slotY(int i) { return menuY + 25 + i * rowH(); }
    public int slotW() { return menuW - 8; }
    public int rowH() { return Math.max(1, (menuH - 32) / SLOTS); }
    private int slotH() { return rowH() + 1; }

    private int maxIndex() { return Math.max(0, options.size() - SLOTS); }
    public int scrollIndex() { return index; }
    public void setScrollIndex(int value) { index = Math.max(0, Math.min(maxIndex(), value)); }

    // upArrow (x + width + 16, y + 64, 44, 48); downArrow (x + width + 16, y + height - 64).
    private int arrowX() { return menuX + menuW + 4; }
    private int upY() { return menuY + 16; }
    private int downY() { return menuY + menuH - 16; }
    private int runnerX() { return arrowX() + 3; }
    private int runnerY() { return upY() + 12 + 1; }
    private int runnerH() { return Math.max(10, menuH - 32 - 12 - 2); }
    private int thumbY() {
        int max = maxIndex();
        return max == 0 ? runnerY() : runnerY() + (runnerH() - 10) * index / max;
    }

    private SdvOption.Context context() { return new SdvOption.Context(menuX, menuW, canvasH); }

    private boolean uniformLabels;

    /**
     * When one side label must fall back to smallFont, draw every side label of the list in smallFont so a
     * wrapped long label does not sit between large single-line ones (farm permissions: "Default Permission
     * Level" beside player names).
     */
    public SdvOptionsList uniformLabels(boolean uniform) { uniformLabels = uniform; return this; }

    private void applyUniformLabels(SdvOption.Context context) {
        boolean small = false;
        if (uniformLabels) {
            for (SdvOption option : options) {
                if (option.sideLabel() && option.labelOverflowsDialogue(
                        slotX() + option.boundsX() + option.boundsWidth() + 2, context)) {
                    small = true;
                    break;
                }
            }
        }
        for (SdvOption option : options) option.setSmallLabel(small);
    }

    private SdvOption openOverlay() {
        for (SdvOption option : options) if (option.overlayOpen()) return option;
        return null;
    }

    private int slotOf(SdvOption option) {
        int i = options.indexOf(option) - index;
        return i >= 0 && i < SLOTS ? i : -1;
    }

    /** Draws the slots, arrows/scrollbar and any open drop-down. Returns the hovered tooltip, if any. */
    public Component render(GuiGraphics g, int mouseX, int mouseY) {
        SdvOption.Context context = context();
        applyUniformLabels(context);
        Component tooltip = null;
        SdvOption overlay = openOverlay();
        for (int i = 0; i < SLOTS && index + i < options.size(); i++) {
            SdvOption option = options.get(index + i);
            int sx = slotX(), sy = slotY(i);
            if (keyboardFocus && focus == index + i && option.interactive()) {
                com.stardew.craft.client.gui.common.CommonGuiTextures.drawOptionHighlightBox(g, sx, sy, slotW(), slotH(), 1.0F);
            }
            option.hover(mouseX - sx, mouseY - sy);
            option.draw(g, sx, sy, context);
            if (overlay == null && SdvUi.inside(mouseX, mouseY, sx, sy, slotW(), slotH())) {
                Component at = option.tooltipAt(mouseX - sx, mouseY - sy);
                if (option.labelTruncated(sx + option.boundsX() + option.boundsWidth() + 2, context)) {
                    at = at == null ? option.label() : option.label().copy().append("\n").append(at);
                }
                if (at != null) tooltip = at;
            }
        }
        if (options.size() > SLOTS) {
            SdvUi.cursors(g, arrowX(), upY(), 421, 459, 11, 12, index > 0 ? 1.0F : 0.5F);
            SdvUi.cursors(g, arrowX(), downY(), 421, 472, 11, 12, index < maxIndex() ? 1.0F : 0.5F);
            SdvUi.textureBox(g, 403, 383, 6, runnerX(), runnerY(), 6, runnerH(), false, 1.0F);
            SdvUi.cursors(g, runnerX(), thumbY(), 435, 463, 6, 10);
        }
        if (overlay != null) {
            int slot = slotOf(overlay);
            if (slot >= 0) overlay.drawOverlay(g, slotX(), slotY(slot), context);
        }
        return tooltip;
    }

    public boolean mouseClicked(double mx, double my) {
        int x = (int) Math.floor(mx), y = (int) Math.floor(my);
        SdvOption overlay = openOverlay();
        if (overlay != null) {
            int slot = slotOf(overlay);
            if (slot >= 0) {
                pressed = overlay;
                pressedSlot = slot;
                overlay.click(x - slotX(), y - slotY(slot));
            } else if (overlay instanceof SdvOptionsDropDown drop) {
                drop.close(true);
            }
            return true;
        }
        unfocusEntries(null);
        if (options.size() > SLOTS) {
            if (SdvUi.inside(mx, my, arrowX(), upY(), 11, 12)) { scroll(-1); return true; }
            if (SdvUi.inside(mx, my, arrowX(), downY(), 11, 12)) { scroll(1); return true; }
            if (SdvUi.inside(mx, my, runnerX(), runnerY(), 6, runnerH())) {
                draggingThumb = true;
                dragThumb(y);
                return true;
            }
        }
        for (int i = 0; i < SLOTS && index + i < options.size(); i++) {
            SdvOption option = options.get(index + i);
            int lx = x - slotX(), ly = y - slotY(i);
            if (lx < 0 || lx >= slotW() || ly < 0 || ly >= slotH()) continue;
            if (option.hit(lx, ly, slotW(), slotH())) {
                focus = index + i;
                keyboardFocus = false;
                pressed = option;
                pressedSlot = i;
                if (option instanceof SdvOptionsTextEntry entry) unfocusEntries(entry);
                option.click(lx, ly);
                return true;
            }
        }
        return false;
    }

    private void unfocusEntries(SdvOptionsTextEntry keep) {
        for (SdvOption option : options) {
            if (option instanceof SdvOptionsTextEntry entry && entry != keep) entry.box().setFocused(false);
        }
    }

    public boolean mouseDragged(double mx, double my) {
        if (draggingThumb) {
            dragThumb((int) my);
            return true;
        }
        if (pressed != null && pressedSlot >= 0) {
            pressed.held((int) Math.floor(mx) - slotX(), (int) Math.floor(my) - slotY(pressedSlot));
            return true;
        }
        return false;
    }

    public boolean mouseReleased(double mx, double my) {
        draggingThumb = false;
        if (pressed == null) return false;
        SdvOption option = pressed;
        int slot = pressedSlot;
        pressed = null;
        pressedSlot = -1;
        option.released((int) Math.floor(mx) - slotX(), (int) Math.floor(my) - slotY(slot));
        return true;
    }

    private void dragThumb(int y) {
        int max = maxIndex();
        if (max == 0) return;
        int before = index;
        index = Math.max(0, Math.min(max, Math.round((y - runnerY() - 5) * max / (float) Math.max(1, runnerH() - 10))));
        if (before != index) SdvUi.play(ModSounds.SHINY4.get());
    }

    public boolean contains(double mx, double my) {
        return SdvUi.inside(mx, my, menuX, menuY, menuW + 20, menuH);
    }

    public boolean mouseScrolled(double mx, double my, double dy) {
        if (openOverlay() != null || !contains(mx, my) || dy == 0) return false;
        scroll(dy > 0 ? -1 : 1);
        return true;
    }

    private void scroll(int delta) {
        int before = index;
        index = Math.max(0, Math.min(maxIndex(), index + delta));
        if (before != index) SdvUi.play(ModSounds.SHWIP.get());
    }

    private SdvOptionsTextEntry focusedEntry() {
        for (SdvOption option : options) {
            if (option instanceof SdvOptionsTextEntry entry && entry.box().isFocused()) return entry;
        }
        return null;
    }

    public boolean charTyped(char c, int modifiers) {
        SdvOptionsTextEntry entry = focusedEntry();
        return entry != null && entry.box().charTyped(c, modifiers);
    }

    /** Handles list navigation; ESC is left to the screen unless it closes an open drop-down. */
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        SdvOptionsTextEntry entry = focusedEntry();
        if (entry != null) {
            if (keyCode == 256 || keyCode == 257 || keyCode == 335 || keyCode == 258) {
                entry.box().setFocused(false);
                return keyCode != 256;
            }
            return entry.box().keyPressed(keyCode, scanCode, modifiers);
        }
        SdvOption overlay = openOverlay();
        if (overlay != null) return overlay.key(keyCode) || keyCode == 256;
        if (keyCode == 266 || keyCode == 267) {
            scroll(keyCode == 266 ? -SLOTS : SLOTS);
            return true;
        }
        if (keyCode == 264 || keyCode == 265 || keyCode == 258) {
            moveFocus(keyCode == 265 ? -1 : 1);
            return true;
        }
        if (focus >= 0 && focus < options.size()) {
            SdvOption option = options.get(focus);
            if (option instanceof SdvOptionsTextEntry text && (keyCode == 257 || keyCode == 335 || keyCode == 32)) {
                text.box().setFocused(true);
                return true;
            }
            return option.key(keyCode);
        }
        return false;
    }

    private void moveFocus(int delta) {
        keyboardFocus = true;
        int start = focus < 0 ? (delta > 0 ? index - 1 : index + SLOTS) : focus;
        int next = start;
        do {
            next += delta;
        } while (next >= 0 && next < options.size() && !options.get(next).interactive());
        if (next < 0 || next >= options.size()) return;
        focus = next;
        if (focus < index) index = focus;
        if (focus >= index + SLOTS) index = focus - SLOTS + 1;
        index = Math.max(0, Math.min(maxIndex(), index));
        SdvUi.play(ModSounds.SHINY4.get());
    }

    public void closeOverlays() {
        for (SdvOption option : options) if (option instanceof SdvOptionsDropDown drop) drop.close(true);
        unfocusEntries(null);
    }
}
