package com.stardew.craft.client.hud;

import com.stardew.craft.Config;
import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.sdv.SdvHoverText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/**
 * Shared screen-space presentation for nearby world interaction hints, drawn as the original
 * IClickableMenu.drawHoverText box so it reads on any background. The hint's accent colour inks the action.
 */
public final class InteractionHintHud {
    private static final int MAX_TEXT_WIDTH = 220;
    private static final int SCREEN_MARGIN = 8;
    private static final int LINE_GAP = 1;

    private InteractionHintHud() {
    }

    public static void render(
            GuiGraphics graphics,
            Font font,
            Component action,
            Component destination,
            int accentRgb,
            float alpha
    ) {
        if (alpha <= 0.01F || graphics.guiWidth() <= SCREEN_MARGIN * 2) {
            return;
        }
        if (Minecraft.getInstance().screen instanceof StardewHudLayoutEditorScreen) {
            return;
        }
        int baseWidth = Config.HudElement.INTERACTION_HINT.baseWidth();
        int maxTextWidth = Math.min(MAX_TEXT_WIDTH, baseWidth - SdvHoverText.PAD * 2 - 1);
        if (maxTextWidth <= 0) {
            return;
        }
        alpha = Math.min(1.0F, alpha);

        int accent = 0xFF000000 | SdvHoverText.paperRgb(accentRgb);
        MutableComponent label = action.copy().withStyle(style -> style.withColor(accent & 0xFFFFFF));
        if (!destination.getString().isBlank()) {
            label.append(Component.literal(" · "));
            label.append(destination.copy());
        }
        List<FormattedCharSequence> lines = font.split(label, maxTextWidth);

        int lineStep = StardewFonts.lineHeight(font) + LINE_GAP;
        int contentHeight = lines.size() * lineStep - LINE_GAP;
        int panelWidth = Math.min(baseWidth, SdvHoverText.width(font, lines) + SdvHoverText.PAD * 2 + 1);
        int panelHeight = Math.max(15, SdvHoverText.TEXT_TOP + contentHeight + SdvHoverText.PAD - 1);
        int x = (baseWidth - panelWidth) / 2;
        int y = (Config.HudElement.INTERACTION_HINT.baseHeight() - panelHeight) / 2;

        StardewHudLayout.Placement placement = StardewHudLayout.current(
                Config.HudElement.INTERACTION_HINT, graphics.guiWidth(), graphics.guiHeight());
        graphics.pose().pushPose();
        graphics.pose().translate(placement.x(), placement.y(), 0.0F);
        graphics.pose().scale(placement.scale(), placement.scale(), 1.0F);
        SdvHoverText.box(graphics, x, y, panelWidth, panelHeight, true, alpha);
        int textY = y + SdvHoverText.TEXT_TOP;
        for (FormattedCharSequence line : lines) {
            SdvHoverText.text(graphics, font, line, x + SdvHoverText.PAD, textY, alpha);
            textY += lineStep;
        }
        graphics.pose().popPose();
    }
}
