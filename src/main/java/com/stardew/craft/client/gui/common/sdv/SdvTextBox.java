package com.stardew.craft.client.gui.common.sdv;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.StardewCraft;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Visual port of StardewValley.Menus.TextBox. Minecraft's EditBox still owns input (caret movement, selection,
 * clipboard, IME), so the original look keeps our editing improvements.
 * <ul>
 *   <li>{@link Style#TEXTURED}: LooseSprites/textBox with smallFont (NumberSelectionMenu, OptionsTextEntry).</li>
 *   <li>{@link Style#DIALOGUE}: null texture — a dialogue box behind dialogueFont text (NamingMenu).</li>
 * </ul>
 * The widget bounds are the TextBox's X/Y/Width/Height, so clicking anywhere in them focuses the box.
 */
public class SdvTextBox extends EditBox {
    public enum Style { TEXTURED, DIALOGUE }

    private static final ResourceLocation TEXT_BOX = ResourceLocation.fromNamespaceAndPath(
            StardewCraft.MODID, "textures/gui/textbox_frame.png");
    private final Style style;
    private final Font textFont;
    private int textColor = SdvUi.TEXT;
    private int displayPos;
    private boolean drawShadow = true;
    private boolean greyed;

    public SdvTextBox(Style style, int x, int y, int width, Component narration) {
        this(style, x, y, width, style == Style.TEXTURED ? 12 : 48, narration);
    }

    public SdvTextBox(Style style, int x, int y, int width, int height, Component narration) {
        super(style == Style.TEXTURED ? SdvUi.small() : SdvUi.dialogue(), x, y, width, height, narration);
        this.style = style;
        this.textFont = style == Style.TEXTURED ? SdvUi.small() : SdvUi.dialogue();
        setBordered(false);
        setTextShadow(false);
    }

    public SdvTextBox color(int argb) { textColor = argb; return this; }
    public SdvTextBox shadow(boolean shadow) { drawShadow = shadow; return this; }
    public void setGreyed(boolean greyed) { this.greyed = greyed; }
    public Font textFont() { return textFont; }

    /** TextBox draws text 16 SDV px (4 units) in; 12 px down when textured, 8 px otherwise. */
    public int textX() { return getX() + 4; }
    public int textY() { return getY() + (style == Style.TEXTURED ? 3 : 2); }
    private int innerWidth() { return Math.max(1, getWidth() - 8); }

    /** Frame rectangle actually painted (the dialogue box extends above the input bounds, as in TextBox.Draw). */
    public int frameX() { return style == Style.TEXTURED ? getX() : getX() - 8; }
    public int frameY() { return style == Style.TEXTURED ? getY() : getY() - 10; }
    public int frameWidth() { return style == Style.TEXTURED ? getWidth() : getWidth() + 20; }
    public int frameHeight() { return style == Style.TEXTURED ? getHeight() : getHeight() - 16; }

    private void scrollToCursor() {
        String value = getValue();
        int cursor = Mth.clamp(getCursorPosition(), 0, value.length());
        displayPos = Mth.clamp(displayPos, 0, value.length());
        if (cursor < displayPos) displayPos = cursor;
        while (displayPos < cursor && textFont.width(value.substring(displayPos, cursor)) > innerWidth()) {
            displayPos += Character.charCount(value.codePointAt(displayPos));
        }
        // Like TextBox.Draw, keep the tail visible: pull the window back while text before it still fits.
        while (displayPos > 0 && textFont.width(value.substring(displayPos - 1)) <= innerWidth()) displayPos--;
    }

    @Override
    public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (!isVisible()) return;
        float alpha = greyed ? SdvUi.GREYED : 1.0F;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (style == Style.TEXTURED) {
            g.setColor(1, 1, 1, alpha);
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            g.blit(TEXT_BOX, x, y, 4, h, 0, 0, 16, 48, 192, 48);
            g.blit(TEXT_BOX, x + 4, y, Math.max(0, w - 8), h, 16, 0, 4, 48, 192, 48);
            g.blit(TEXT_BOX, x + w - 4, y, 4, h, 176, 0, 16, 48, 192, 48);
            g.setColor(1, 1, 1, 1);
        } else {
            // TextBox.Draw: drawDialogueBox(X - 32, Y - 102, Width + 80, Height) — visible from Y - 38.
            SdvUi.dialogueBox(g, getX() - 8, getY() - 26, getWidth() + 20, getHeight());
        }
        scrollToCursor();
        String value = getValue();
        String shown = textFont.plainSubstrByWidth(value.substring(displayPos), innerWidth());
        int color = SdvUi.alpha(textColor, alpha);
        int tx = textX(), ty = textY();
        if (!shown.isEmpty()) {
            if (drawShadow) SdvUi.shadowed(g, textFont, Component.literal(shown).getVisualOrderText(), tx, ty, color, 1.0F);
            else g.drawString(textFont, shown, tx, ty, color, false);
        }
        int cursor = Mth.clamp(getCursorPosition() - displayPos, 0, shown.length());
        int caretX = tx + textFont.width(shown.substring(0, cursor));
        String highlighted = getHighlighted();
        if (!highlighted.isEmpty()) {
            int start = getCursorPosition();
            int other = value.startsWith(highlighted, start) ? start + highlighted.length() : start - highlighted.length();
            int o = Mth.clamp(other - displayPos, 0, shown.length());
            int x0 = Math.min(caretX, tx + textFont.width(shown.substring(0, o)));
            int x1 = Math.max(caretX, tx + textFont.width(shown.substring(0, o)));
            g.fill(RenderType.guiTextHighlight(), x0, ty, x1, ty + SdvUi.line(textFont), 0xFF0000FF);
        }
        // TextBox caret: a 4x32 px stamina-rect bar two pixels after the text, blinking each 500 ms.
        if (isFocused() && Util.getMillis() % 1000L >= 500L) {
            int top = style == Style.TEXTURED ? getY() + 2 : ty;
            g.fill(caretX + 1, top, caretX + 2, top + 8, color);
        }
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        scrollToCursor();
        String shown = textFont.plainSubstrByWidth(getValue().substring(displayPos), innerWidth());
        int local = Mth.floor(mouseX) - textX();
        moveCursorTo(textFont.plainSubstrByWidth(shown, Math.max(0, local)).length() + displayPos, Screen.hasShiftDown());
    }
}
