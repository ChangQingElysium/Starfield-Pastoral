package com.stardew.craft.client.gui.common.sdv;

import com.stardew.craft.client.font.StardewFonts;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * Port of StardewValley.Menus.OptionsElement. Bounds are relative to the option slot, in canvas units
 * (the original's default (32, 16, 36, 36) becomes (8, 4, 9, 9)). Elements are plain draw/hit objects, like the
 * original, so they can live in a screen or inside another page (the game menu).
 */
public class SdvOption {
    /** Where the option is drawn; mirrors the IClickableMenu context the original passes to draw(). */
    public record Context(int menuX, int menuWidth, int canvasHeight) { }

    protected final Component label;
    protected int bx = 8, by = 4, bw = 9, bh = 9;
    protected boolean header;
    protected boolean optionLabel;
    protected Component tooltip;
    public boolean greyedOut;
    /** Set by {@link SdvOptionsList#uniformLabels}: draw the side label in smallFont like its neighbours. */
    protected boolean smallLabel;

    public void setSmallLabel(boolean small) { smallLabel = small; }

    /** True for rows whose label is drawn beside the control by {@link #drawLabel}. */
    public boolean sideLabel() { return !header && !optionLabel && !label.getString().isEmpty(); }

    /** Whether {@link #drawLabel} at {@code x} would leave dialogueFont for smallFont. */
    public boolean labelOverflowsDialogue(int x, Context context) {
        return x + SdvUi.dialogue().width(label) > context.menuX() + context.menuWidth() - 16;
    }

    public SdvOption(Component label) {
        this.label = label == null ? Component.empty() : label;
    }

    /** whichOption == -1: a SpriteText section heading. */
    public static SdvOption header(Component label) {
        SdvOption option = new SdvOption(label);
        option.header = true;
        return option;
    }

    /** Style.OptionLabel: plain dialogueFont text with shadow. */
    public static SdvOption text(Component label) {
        SdvOption option = new SdvOption(label);
        option.optionLabel = true;
        option.bx = 8;
        option.by = 4;
        return option;
    }

    public SdvOption tooltip(Component tooltip) { this.tooltip = tooltip; return this; }

    public Component label() { return label; }
    public boolean interactive() { return !header && !optionLabel; }

    public int boundsX() { return bx; }
    public int boundsY() { return by; }
    public int boundsWidth() { return bw; }
    public int boundsHeight() { return bh; }

    public boolean contains(int lx, int ly) {
        return lx >= bx && lx < bx + bw && ly >= by && ly < by + bh;
    }

    /** Area that activates the element; our rows also accept clicks on the label beside small controls. */
    public boolean hit(int lx, int ly, int slotWidth, int slotHeight) {
        return contains(lx, ly);
    }

    public void click(int lx, int ly) { }
    public void held(int lx, int ly) { }
    public void released(int lx, int ly) { }
    public void hover(int lx, int ly) { }
    /** Keyboard: Enter/Space activate, Left/Right step. Returns true when handled. */
    public boolean key(int keyCode) { return false; }
    /** Drawn above every slot (an open drop-down). */
    public boolean overlayOpen() { return false; }
    public void drawOverlay(GuiGraphics g, int slotX, int slotY, Context context) { }
    public boolean overlayContains(int lx, int ly) { return false; }

    public Component tooltipAt(int lx, int ly) { return tooltip; }

    public void draw(GuiGraphics g, int slotX, int slotY, Context context) {
        float alpha = greyedOut ? SdvUi.GREYED : 1.0F;
        if (optionLabel) {
            SdvUi.shadowed(g, SdvUi.dialogue(), label.getVisualOrderText(), slotX + bx, slotY + by + 3,
                    SdvUi.alpha(SdvUi.TEXT, alpha), 1.0F);
            return;
        }
        if (header) {
            Font font = Minecraft.getInstance().font;
            int maxW = Math.max(1, context.menuX() + context.menuWidth() - 16 - slotX - bx);
            Component sprite = StardewFonts.bannerTitle(label);
            if (font.width(sprite) <= maxW) {
                // SpriteText.drawString(y + 56 - getHeightOfString): the heading sits on the slot's text baseline.
                int spriteLine = (int) Math.ceil(StardewFonts.lineHeight(StardewFonts.Role.SPRITE_TEXT));
                g.drawString(font, sprite, slotX + bx, slotY + by + 14 - spriteLine, 0xFFFFFFFF, false);
                return;
            }
            // Long headings (e.g. English "Starfield Pastoral Settings") keep their full text at native size in
            // dialogueFont, then smallFont, on the same baseline instead of an ellipsized SpriteText.
            Font fallback = SdvUi.fitting(label, maxW, SdvUi.dialogue(), SdvUi.small());
            Component shown = fallback.width(label) <= maxW ? label
                    : com.stardew.craft.client.gui.common.GuiText.ellipsize(fallback, label, maxW);
            SdvUi.shadowed(g, fallback, shown, slotX + bx, slotY + by + 14 - SdvUi.line(fallback), SdvUi.TEXT);
            return;
        }
        drawLabel(g, slotX + bx + bw + 2, slotY + by, context, alpha);
    }

    /** OptionsElement.draw label branch: dialogueFont, falling back to wrapped smallFont when it would overflow. */
    protected void drawLabel(GuiGraphics g, int x, int y, Context context, float alpha) {
        if (label.getString().isEmpty()) return;
        Font font = SdvUi.dialogue();
        int maxRight = context.menuX() + context.menuWidth() - 16;
        List<FormattedCharSequence> lines;
        if (smallLabel || x + font.width(label) > maxRight) {
            font = SdvUi.small();
            lines = font.split(label, Math.max(1, maxRight - x));
            if (lines.size() > 2) lines = List.of(lines.get(0), lines.get(1));
            y -= (lines.size() * SdvUi.line(font) - SdvUi.line(font)) / 2;
        } else {
            lines = List.of(label.getVisualOrderText());
        }
        int color = SdvUi.alpha(SdvUi.TEXT, alpha);
        for (FormattedCharSequence line : lines) {
            SdvUi.shadowed(g, font, line, x, y, color, 1.0F);
            y += SdvUi.line(font);
        }
    }

    /** True when {@link #drawLabel} had to drop lines; the list then shows the full label as a tooltip. */
    public boolean labelTruncated(int x, Context context) {
        Font dialogue = SdvUi.dialogue();
        int maxRight = context.menuX() + context.menuWidth() - 16;
        if (x + dialogue.width(label) <= maxRight) return false;
        return SdvUi.small().split(label, Math.max(1, maxRight - x)).size() > 2;
    }
}
