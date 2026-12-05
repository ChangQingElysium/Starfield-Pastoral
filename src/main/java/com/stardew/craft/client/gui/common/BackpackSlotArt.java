package com.stardew.craft.client.gui.common;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stardew.craft.inventory.FarmBackpack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** InventoryMenu.draw uses menu tile 57 at half opacity over the normal slot. */
public final class BackpackSlotArt {
    private static final ResourceLocation MENU = ResourceLocation.fromNamespaceAndPath(
            "stardewcraft", "textures/gui/animal_query/menu_tiles.png");

    private BackpackSlotArt() {}

    public static boolean draw(GuiGraphics graphics, int inventoryIndex, int x, int y, int size) {
        if (!FarmBackpack.locked(Minecraft.getInstance().player, inventoryIndex)) return false;
        RenderSystem.enableBlend();
        graphics.setColor(1, 1, 1, 0.5f);
        graphics.blit(MENU, x, y, size, size, 64, 896, 64, 64, 256, 1152);
        graphics.setColor(1, 1, 1, 1);
        return true;
    }
}
