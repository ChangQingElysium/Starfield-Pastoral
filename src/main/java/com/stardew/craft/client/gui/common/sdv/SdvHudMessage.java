package com.stardew.craft.client.gui.common.sdv;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.StardewCraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

/**
 * HUDMessage.draw art on the art-pixel grid: the Cursors (293, 360) / expensive (163, 399) 26x24 item box, the
 * (319, 360) 1px middle stretched to the text width, and the (323, 360) 6x24 right cap, sampled from the local
 * hud_message.png copy. Text sits where HUDMessage puts it (16 + 51 + 32 px from the box edge).
 */
public final class SdvHudMessage {
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            StardewCraft.MODID, "textures/gui/hud_message.png");
    private static final ResourceLocation DIGITS = ResourceLocation.fromNamespaceAndPath(
            StardewCraft.MODID, "textures/gui/hud_message_digits.png");
    private static final int TEX = 64;
    public static final int BOX_W = 26, HEIGHT = 24, CAP_W = 6;
    /** One message plus HUDMessage's 112 px row = 28 art pixels. */
    public static final int STEP = 28;
    /** Item / icon slot origin inside the box (16 px) and text origin (16 + 51 + 32 px). */
    public static final int ICON_X = 4, ICON_Y = 4, TEXT_X = 25;

    private SdvHudMessage() { }

    public static int width(int textWidth) {
        return BOX_W + Math.max(0, textWidth) + CAP_W;
    }

    public static void box(GuiGraphics g, int x, int y, int textWidth, boolean expensive, float alpha) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1, 1, 1, alpha);
        g.blit(TEXTURE, x, y, expensive ? 33 : 0, 0, BOX_W, HEIGHT, TEX, TEX);
        if (textWidth > 0) g.blit(TEXTURE, x + BOX_W, y, textWidth, HEIGHT, 26, 0, 1, HEIGHT, TEX, TEX);
        g.blit(TEXTURE, x + BOX_W + Math.max(0, textWidth), y, 27, 0, CAP_W, HEIGHT, TEX, TEX);
        g.setColor(1, 1, 1, 1);
    }

    /** Utility.drawTextWithShadow(smallFont, Game1.textColor * transparency) centred on the box row. */
    public static void text(GuiGraphics g, Font font, FormattedCharSequence text, int x, int y, float alpha) {
        int line = SdvUi.line(font);
        SdvUi.shadowed(g, font, text, x + TEXT_X, y + (HEIGHT - line) / 2, SdvUi.alpha(SdvUi.TEXT, alpha), alpha);
    }

    /** HUDMessage error icon (Cursors 268, 470, 16x16) in the item slot. */
    public static void errorIcon(GuiGraphics g, int x, int y, float alpha) {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1, 1, 1, alpha);
        g.blit(TEXTURE, x + ICON_X, y + ICON_Y, 0, 24, 16, 16, TEX, TEX);
        g.setColor(1, 1, 1, 1);
    }

    /** Utility.drawTinyDigits, one art pixel per digit pixel, right-aligned to the item slot's corner. */
    public static void tinyDigits(GuiGraphics g, int number, int x, int y, float alpha) {
        String text = Integer.toString(Math.max(0, number));
        int width = text.length() * 5 + text.length() - 1;
        int cursor = x + ICON_X + 16 + 1 - width;
        int top = y + ICON_Y + 16 - 7 + 1;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1, 1, 1, alpha);
        for (int i = 0; i < text.length(); i++) {
            int digit = text.charAt(i) - '0';
            g.blit(DIGITS, cursor, top, 0, digit * 7, 5, 7, 5, 70);
            cursor += 6;
        }
        g.setColor(1, 1, 1, 1);
    }
}
