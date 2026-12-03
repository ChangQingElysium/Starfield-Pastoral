package com.stardew.craft.client.gui.common;

import com.stardew.craft.client.font.StardewFonts;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * SDV menu-texture tooltip in smallFont with screen-edge clamping. Text is drawn at an integer pose scale
 * (native size, or the nearest whole multiple of Stardew's source size on GUI scale 1); long text wraps to the
 * screen instead of the box shrinking.
 */
public final class SdvTooltipRenderer {
    private static final int TEXT_COLOR = 0xFF5B3A1A;

    private SdvTooltipRenderer() {
    }

    /** {@code font} is kept for call compatibility; the tooltip always uses the Stardew smallFont. */
    public static void draw(GuiGraphics graphics, Font font, Component text,
                            int mouseX, int mouseY, int screenWidth, int screenHeight,
                            float guiScale, String languageCode) {
        Font small = StardewFonts.small();
        int textScale = Math.max(1, Math.round(3.0F / Math.max(1.0F, guiScale)));
        int padding = Math.max(6, Math.round(16.0F / guiScale));
        int availableWidth = Math.max(1, screenWidth - 8 - padding * 2);
        int wrapGui = Math.min(availableWidth, Math.max(80, Math.round(320.0F / guiScale)));
        int lineStep = StardewFonts.lineHeight(small) * textScale;
        List<FormattedCharSequence> lines = small.split(text, Math.max(1, wrapGui / textScale));
        while (lines.size() * lineStep + padding * 2 > screenHeight - 8 && wrapGui < availableWidth) {
            wrapGui = Math.min(availableWidth, wrapGui * 2);
            lines = small.split(text, Math.max(1, wrapGui / textScale));
        }

        int textWidth = 0;
        for (FormattedCharSequence line : lines) {
            textWidth = Math.max(textWidth, small.width(line) * textScale);
        }
        int boxWidth = textWidth + padding * 2;
        int boxHeight = Math.max(lineStep, lines.size() * lineStep) + padding * 2;

        int offset = Math.max(8, Math.round(32.0F / guiScale));
        int x = Math.max(4, Math.min(mouseX + offset, screenWidth - 4 - boxWidth));
        int y = Math.max(4, Math.min(mouseY + offset, screenHeight - 4 - boxHeight));
        CommonGuiTextures.drawMenuTextureBox(
            graphics, x, y, boxWidth, boxHeight, 1.0F / guiScale, true);
        int textY = y + padding;
        for (FormattedCharSequence line : lines) {
            graphics.pose().pushPose();
            graphics.pose().translate(x + padding, textY, 0.0F);
            graphics.pose().scale(textScale, textScale, 1.0F);
            graphics.drawString(small, line, 0, 0, TEXT_COLOR, false);
            graphics.pose().popPose();
            textY += lineStep;
        }
    }
}
