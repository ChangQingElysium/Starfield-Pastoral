package com.stardew.craft.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.client.gui.common.StardewGuiContentSize;
import com.stardew.craft.sound.ModSounds;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import com.stardew.craft.port.PortEditBox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Shared shell for the farm-animal and building screens, drawn with the original Stardew
 * menu art on the integer design canvas (no extra zoom, text at scale 1).
 * Subclasses own their layout and server actions; this class only offers original-styled
 * widgets: Cursors icon buttons with hover text, OptionsButton text buttons, the textBox
 * field, arrows and the hover-text box.
 */
public abstract class SdvFarmMenuScreen extends Screen implements com.stardew.craft.port.PortScreen, StardewGuiContentSize {
    public static final int TEXT = SdvFarmArt.TEXT, MUTED = SdvFarmArt.MUTED, RED = SdvFarmArt.RED,
            GREEN = SdvFarmArt.GREEN;
    protected final Screen parent;
    /** Menu rectangle in canvas units. */
    protected int x, y, w, h;
    protected int mouseX, mouseY;
    private Component hover;
    private Button keyboardHint;
    private ItemStack hoverItem = ItemStack.EMPTY;
    private final Map<Button, Component> disabledReasons = new IdentityHashMap<>();

    protected SdvFarmMenuScreen(Component title, Screen parent) {
        super(title);
        this.parent = parent;
    }

    public static Component ui(String key, Object... args) {
        return FarmFolioScreen.ui(key, args);
    }

    /** Parent link for screens that walk back to an owner (works for both shells). */
    public static Screen parentOf(Screen screen) {
        if (screen instanceof SdvFarmMenuScreen sdv) return sdv.parent;
        if (screen instanceof FarmFolioScreen folio) return folio.parentScreen();
        return null;
    }

    public final Screen parentScreen() {
        return parent;
    }

    protected abstract int preferredWidth();

    protected abstract int preferredHeight();

    /** Space kept around the menu for scroll titles, side buttons and hover scrolls. */
    protected int marginX() {
        return 32;
    }

    protected int marginY() {
        return 32;
    }

    /** Horizontal offset of the menu rectangle from the centred position (for side columns). */
    protected int offsetX() {
        return 0;
    }

    protected int offsetY() {
        return 0;
    }

    /** Question dialogues sit at the bottom of the screen like Game1's DialogueBox. */
    protected boolean bottomAligned() {
        return false;
    }

    @Override
    public int minimumCanvasWidth() {
        return preferredWidth() + marginX() * 2 + Math.abs(offsetX()) * 2;
    }

    @Override
    public int minimumCanvasHeight() {
        return preferredHeight() + marginY() * 2 + Math.abs(offsetY()) * 2;
    }

    @Override
    protected final void init() {
        clearWidgets();
        disabledReasons.clear();
        font = SdvFarmArt.font();
        w = preferredWidth();
        h = preferredHeight();
        x = (width - w) / 2 + offsetX();
        y = bottomAligned() ? Math.max(4, height - h - 16) : (height - h) / 2 + offsetY();
        layout();
    }

    protected final void relayout() {
        init();
    }

    protected abstract void layout();

    protected abstract void paint(GuiGraphics g);

    /** Drawn above widgets (confirmation overlays, hover scrolls). */
    protected void overlay(GuiGraphics g) {}

    @Override
    public final void renderBackground(GuiGraphics g, int mx, int my, float tick) {}

    @Override
    public void render(GuiGraphics g, int mx, int my, float tick) {
        mouseX = mx;
        mouseY = my;
        hover = null;
        keyboardHint = null;
        hoverItem = ItemStack.EMPTY;
        g.fill(0, 0, width, height, 0xBF000000);
        paint(g);
        for (var child : children())
            if (child instanceof AbstractWidget widget) widget.render(g, mx, my, tick);
        overlay(g);
        if (!hoverItem.isEmpty()) g.renderTooltip(minecraft.font, hoverItem, mx, my);
        else if (hover != null) hoverText(g, hover, mx, my);
        else if (keyboardHint != null && getChildAt(mx, my).isEmpty()) {
            hoverText(g, tooltipOf(keyboardHint, keyboardHint.getMessage()),
                    keyboardHint.getX(), keyboardHint.getY() + keyboardHint.getHeight());
        }
    }

    /** IClickableMenu.drawHoverText: menu texture box, text at scale 1, kept on the canvas. */
    protected final void hoverText(GuiGraphics g, Component text, int mx, int my) {
        List<FormattedCharSequence> lines = font.split(text, Math.min(160, width - 32));
        int lh = SdvFarmArt.lineHeight(), tw = 0;
        for (var line : lines) tw = Math.max(tw, font.width(line));
        int bw = tw + 16, bh = lines.size() * lh + 14;
        int bx = Math.max(2, Math.min(mx + 8, width - bw - 2)), by = Math.max(2, Math.min(my + 8, height - bh - 2));
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        SdvFarmArt.textureBox(g, bx, by, bw, bh);
        int ty = by + 7;
        for (var line : lines) {
            g.drawString(font, line, bx + 8, ty, TEXT, false);
            ty += lh;
        }
        g.pose().popPose();
    }

    protected final void setHover(Component text) {
        hover = text;
    }

    protected final void setHoverItem(ItemStack stack) {
        hoverItem = stack;
    }

    protected final boolean inside(int px, int py, int pw, int ph) {
        return mouseX >= px && mouseX < px + pw && mouseY >= py && mouseY < py + ph;
    }

    // ── Text ────────────────────────────────────────────────────────────────

    protected final int lineHeight() {
        return SdvFarmArt.lineHeight();
    }

    /** One line with shadow; ellipsized with the full text as hover. */
    protected final void label(GuiGraphics g, Component value, int px, int py, int maxWidth, int color) {
        if (maxWidth <= 0) return;
        Component shown = SdvFarmArt.ellipsize(value, maxWidth);
        SdvFarmArt.text(g, shown, px, py, color);
        if (shown != value && inside(px, py, maxWidth, lineHeight())) hover = value;
    }

    protected final void centered(GuiGraphics g, Component value, int centerX, int py, int maxWidth, int color) {
        Component shown = SdvFarmArt.ellipsize(value, maxWidth);
        int tw = font.width(shown);
        SdvFarmArt.text(g, shown, centerX - tw / 2, py, color);
        if (shown != value && inside(centerX - maxWidth / 2, py, maxWidth, lineHeight())) hover = value;
    }

    /** Wrapped text; lines that do not fit above {@code bottom} become hover text. Returns the next y. */
    protected final int paragraph(GuiGraphics g, Component value, int px, int py, int pw, int bottom, int color) {
        int cy = py, lh = lineHeight();
        for (var line : font.split(value, Math.max(16, pw))) {
            if (cy + lh > bottom) {
                if (inside(px, py, pw, Math.max(lh, bottom - py))) hover = value;
                break;
            }
            if (color == TEXT || color == MUTED) g.drawString(font, line, px - 1, cy + 1, SdvFarmArt.SHADOW, false);
            g.drawString(font, line, px, cy, color, false);
            cy += lh;
        }
        return cy;
    }

    /** Height a wrapped paragraph needs at the given width. */
    public static int wrappedHeight(Component value, int pw) {
        return SdvFarmArt.font().split(value, Math.max(16, pw)).size() * SdvFarmArt.lineHeight();
    }

    protected final void item(GuiGraphics g, ItemStack stack, int px, int py) {
        if (stack.isEmpty()) return;
        g.renderItem(stack, px, py);
        if (inside(px, py, 16, 16)) hoverItem = stack;
    }

    protected final void itemWithCount(GuiGraphics g, ItemStack stack, int px, int py) {
        item(g, stack, px, py);
        if (!stack.isEmpty()) g.renderItemDecorations(minecraft.font, stack, px, py);
    }

    // ── Widgets ─────────────────────────────────────────────────────────────

    protected final void disabledReason(Button button, Component reason) {
        if (reason == null) disabledReasons.remove(button);
        else disabledReasons.put(button, reason);
    }

    private void buttonHint(Button button) {
        if (button.isHovered()) hover = tooltipOf(button, button.getMessage());
        else if (button.isFocused() && minecraft.getLastInputType().isKeyboard()) keyboardHint = button;
    }

    private Component tooltipOf(Button button, Component fallback) {
        return !button.active ? disabledReasons.getOrDefault(button, fallback) : fallback;
    }

    /** ClickableTextureComponent: a Cursors sprite with hover text; disabled draws Color.Gray * 0.8. */
    protected final Button iconButton(Component tooltip, int px, int py, SdvFarmArt.Sprite sprite, Runnable action) {
        return addRenderableWidget(new SdvButton(px, py, sprite.drawWidth(), sprite.drawHeight(), tooltip, action) {
            @Override
            protected void renderWidget(GuiGraphics g, int mx, int my, float tick) {
                if (active) sprite.draw(g, getX(), getY());
                else sprite.draw(g, getX(), getY(), 0.5F, 0.5F, 0.5F, 0.8F);
                if (isFocused() && !isHovered()) SdvFarmArt.highlight(g, getX() - 2, getY() - 2, getWidth() + 4, getHeight() + 4);
                buttonHint(this);
            }
        });
    }

    /** OptionsButton: Cursors (432,439,9,9) frame with a centred label; hover uses the answer highlight. */
    protected final Button textButton(Component label, int px, int py, int pw, int ph, Runnable action) {
        return addRenderableWidget(new SdvButton(px, py, pw, ph, label, action) {
            @Override
            protected void renderWidget(GuiGraphics g, int mx, int my, float tick) {
                SdvFarmArt.buttonBox(g, getX(), getY(), getWidth(), getHeight(), active ? 1F : 0.7F);
                if (active && isHoveredOrFocused()) SdvFarmArt.highlight(g, getX() + 2, getY() + 2, getWidth() - 4, getHeight() - 4);
                Component shown = SdvFarmArt.ellipsize(getMessage(), getWidth() - 8);
                int tw = font.width(shown);
                int ty = getY() + (getHeight() - lineHeight()) / 2 + 1;
                g.drawString(font, shown, getX() + (getWidth() - tw) / 2, ty, active ? TEXT : MUTED, false);
                if (!active || shown != getMessage()) buttonHint(this);
            }
        });
    }

    /** Width a text button needs for its label. */
    protected final int buttonWidth(Component label) {
        return SdvFarmArt.font().width(label) + 14;
    }

    /** OptionsCheckbox: (227,425)/(236,425) box followed by its label. */
    protected final Button checkbox(Component label, int px, int py, int maxWidth, boolean checked, Runnable action) {
        Component shown = SdvFarmArt.ellipsize(label, maxWidth - 13);
        int bw = 13 + font.width(shown);
        return addRenderableWidget(new SdvButton(px, py, bw, Math.max(9, lineHeight()), label, action) {
            @Override
            protected void renderWidget(GuiGraphics g, int mx, int my, float tick) {
                (checked ? SdvFarmArt.CHECKBOX_ON : SdvFarmArt.CHECKBOX_OFF).draw(g, getX(), getY());
                SdvFarmArt.text(g, shown, getX() + 13, getY() + 1, active ? TEXT : MUTED);
                if (isFocused()) SdvFarmArt.highlight(g, getX() - 2, getY() - 2, getWidth() + 4, getHeight() + 4);
                if (!active || shown != getMessage()) buttonHint(this);
            }
        });
    }

    /** CarpenterMenu back / forward arrows (12×11); hidden-looking when disabled. */
    protected final Button arrow(boolean next, int px, int py, boolean enabled, Runnable action) {
        var button = iconButton(ui(next ? "next" : "previous"), px, py, next ? SdvFarmArt.FORWARD : SdvFarmArt.BACK, action);
        button.active = enabled;
        return button;
    }

    /** ShopMenu / PurchaseAnimalsMenu scroll arrows (11×12). */
    protected final Button scrollArrow(boolean down, int px, int py, boolean enabled, Runnable action) {
        var button = iconButton(ui(down ? "next" : "previous"), px, py, down ? SdvFarmArt.DOWN : SdvFarmArt.UP, action);
        button.active = enabled;
        return button;
    }

    /** Free-form clickable area painted by the caller (list rows, catalog icons). */
    protected final Button tile(Component description, int px, int py, int pw, int ph, Runnable action,
                                BiConsumer<GuiGraphics, Button> painter) {
        return addRenderableWidget(new SdvButton(px, py, pw, ph, description, action) {
            @Override
            protected void renderWidget(GuiGraphics g, int mx, int my, float tick) {
                painter.accept(g, this);
                if (isFocused() && !isHovered()) SdvFarmArt.highlight(g, getX(), getY(), getWidth(), getHeight());
            }
        });
    }

    /** TextBox drawn with LooseSprites/textBox (12 units high); the EditBox keeps input and focus. */
    protected final PortEditBox field(Component label, String value, int px, int py, int pw, int maxLength) {
        PortEditBox field = new PortEditBox(font, px + 5, py + 2, pw - 10, 9, label) {
            private boolean selecting;

            @Override
            protected void onDrag(double mx, double my, double dx, double dy) {
                // Reuse EditBox's scrolled glyph hit test, keeping the original selection anchor.
                selecting = true;
                try {
                    super.onClick(mx, my);
                } finally {
                    selecting = false;
                }
            }

            @Override
            public void moveCursorTo(int position) {
                if (selecting) super.moveCursorTo(position, true);
                else super.moveCursorTo(position);
            }

            @Override
            protected boolean clicked(double mx, double my) {
                return isMouseOver(mx, my);
            }

            @Override
            public boolean isMouseOver(double mx, double my) {
                return active && visible && mx >= getX() - 5 && mx < getX() + getWidth() + 5
                        && my >= getY() - 2 && my < getY() + 10;
            }

            @Override
            public void renderWidget(GuiGraphics g, int mx, int my, float tick) {
                SdvFarmArt.textBox(g, getX() - 5, getY() - 2, getWidth() + 10);
                g.enableScissor(getX(), getY() - 2, getX() + getWidth(), getY() + getHeight() + 2);
                super.renderWidget(g, mx, my, tick);
                g.disableScissor();
            }
        };
        field.setBordered(false);
        field.setTextColor(TEXT);
        field.setTextColorUneditable(MUTED);
        field.setMaxLength(maxLength);
        field.setValue(value);
        return addRenderableWidget(field);
    }

    private abstract static class SdvButton extends Button {
        SdvButton(int px, int py, int pw, int ph, Component message, Runnable action) {
            super(px, py, pw, ph, message, b -> action.run(), s -> s.get());
        }

        @Override
        public void playDownSound(SoundManager manager) {
            manager.play(SimpleSoundInstance.forUI(ModSounds.SMALL_SELECT.get(), 1f, .25f));
        }
    }

    protected static void enableBlend() {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    @Override
    public void onClose() {
        if (minecraft != null) minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
