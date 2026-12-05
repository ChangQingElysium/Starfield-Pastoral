package com.stardew.craft.client.gui;

import com.stardew.craft.client.gui.common.CommonGuiTextures;
import com.stardew.craft.client.gui.common.GuiText;
import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.client.gui.common.StardewGuiContentSize;
import com.stardew.craft.menu.AquariumMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/** Native ItemStacks on the shared design canvas and separately extracted Stardew UI sprites. */
@OnlyIn(Dist.CLIENT)
public final class AquariumScreen extends AbstractContainerScreen<AquariumMenu> implements StardewGuiContentSize, com.stardew.craft.port.PortContainerScreen {
    public AquariumScreen(AquariumMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title); imageWidth = 32 + Math.max(9, menu.capacity() + 2 * menu.groundCapacity()) * 18; imageHeight = 232;
    }
    @Override public int minimumCanvasWidth() { return imageWidth + 36; }
    @Override public int minimumCanvasHeight() { return 264; }
    @Override protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
        CommonGuiTextures.drawTextureBox(graphics, leftPos, topPos, imageWidth, imageHeight, 1, false);
        for (var slot : menu.slots) CommonGuiTextures.drawItemSlot18(graphics, leftPos + slot.x - 1, topPos + slot.y - 1, 1);
    }
    private void label(GuiGraphics g, Component text, int x, int y, int width) {
        var smallFont = StardewFonts.small();
        g.drawString(smallFont, GuiText.ellipsize(smallFont, text, width), x, y, 0x542C24, false);
    }
    @Override protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        label(g, title, 12, 8, imageWidth - 24);
        int y = 35 - StardewFonts.lineHeight(StardewFonts.small()) - 3;
        if (menu.capacity() == 1) {
            label(g, Component.translatable("stardewcraft.aquarium.swim"), 16, y, 80);
            label(g, Component.translatable("stardewcraft.aquarium.ground"), 106, y, 80);
            label(g, Component.translatable("stardewcraft.aquarium.hats"), 16, y + 42, 80);
            label(g, Component.translatable("stardewcraft.aquarium.decorations"), 106, y + 42, 80);
        } else {
            int groupWidth = menu.capacity() * 18;
            int groundWidth = menu.groundCapacity() * 18;
            label(g, Component.translatable("stardewcraft.aquarium.swim"), 12, y, groupWidth - 1);
            label(g, Component.translatable("stardewcraft.aquarium.ground"), 16 + groupWidth, y, groundWidth - 1);
            label(g, Component.translatable("stardewcraft.aquarium.hats"), 20 + groupWidth + groundWidth, y, groundWidth);
            label(g, Component.translatable("stardewcraft.aquarium.decorations"), menu.lowerPanelOffset() + 34, 77 - StardewFonts.lineHeight(StardewFonts.small()) - 3, 130);
        }
        label(g, Component.translatable("stardewcraft.aquarium.hint"), menu.lowerPanelOffset() + 12, 117, 172);
        label(g, playerInventoryTitle, menu.lowerPanelOffset() + 16, 145 - StardewFonts.lineHeight(StardewFonts.small()) - 3, 162);
    }
    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        renderTooltip(g, mouseX, mouseY);
    }
}
