package com.stardew.craft.client.gui.common;

import com.stardew.craft.client.font.StardewFonts;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Closed by the server's ready check. No local confirm or cancel action. */
public final class FestivalReadyScreen extends Screen implements StardewGuiContentSize {
    private Component message;

    public FestivalReadyScreen(int ready, int total) {
        super(Component.translatable("stardewcraft.festival.ready_check", ready, total));
        message = title;
    }

    public void counts(int ready, int total) {
        message = Component.translatable("stardewcraft.festival.ready_check", ready, total);
    }

    @Override public Component getNarrationMessage() { return message; }
    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean isPauseScreen() { return false; }
    @Override public int minimumCanvasWidth() { return StardewFonts.dialogue().width(message) + 56; }
    @Override public int minimumCanvasHeight() { return StardewFonts.lineHeight(StardewFonts.dialogue()) + 52; }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        var text = StardewFonts.dialogue();
        int boxWidth = minimumCanvasWidth() - 24;
        int boxHeight = minimumCanvasHeight() - 24;
        int x = (width - boxWidth) / 2, y = (height - boxHeight) / 2;
        CommonGuiTextures.drawTextureBox(graphics, x, y, boxWidth, boxHeight, 1, true);
        graphics.drawString(text, message, x + 16, y + 14, 0xFF432A1C, false);
    }
}
