package com.stardew.craft.client.tooltip;

import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.sdv.SdvHoverText;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** One recipe ingredient: its half-size icon and "need× name", laid out by the hover box itself. */
public record CraftingIngredientRow(ItemStack icon, Component text) implements ClientTooltipComponent {
    private static final int ICON = 8;
    private static final int GAP = 4;

    @Override
    public int getHeight() {
        return Math.max(ICON + 2, StardewFonts.lineHeight(StardewFonts.small()) + 1);
    }

    @Override
    public int getWidth(Font font) {
        return ICON + GAP + font.width(text);
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
        int line = StardewFonts.lineHeight(font);
        CommonGuiTextures.drawItem(graphics, icon, x, y + (getHeight() - ICON) / 2, 0.5F);
        SdvHoverText.text(graphics, font, text.getVisualOrderText(), x + ICON + GAP, y + (getHeight() - line) / 2, 1);
    }
}
