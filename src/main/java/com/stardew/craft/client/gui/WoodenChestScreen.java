package com.stardew.craft.client.gui;

import com.stardew.craft.block.utility.ChestVariant;
import com.stardew.craft.client.gui.common.SdvChestScreen;
import com.stardew.craft.menu.ChestMenuLayout;
import com.stardew.craft.menu.WoodenChestMenu;
import com.stardew.craft.network.payload.WoodenChestColorSelectPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** Wooden, big, Junimo, mine/reward and enricher chests: the original ItemGrabMenu chest mode. */
@SuppressWarnings("null")
public class WoodenChestScreen extends SdvChestScreen<WoodenChestMenu> {

    public WoodenChestScreen(WoodenChestMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, menu.layout());
    }

    @Override protected boolean canOrganize() { return menu.canOrganize(); }
    @Override protected boolean canChangeColor() { return menu.canChangeColor(); }
    @Override protected int colorSelection() { return menu.getColorSelection(); }
    @Override protected void sendColor(int color) { PacketDistributor.sendToServer(new WoodenChestColorSelectPayload(color)); }
    @Override protected ChestVariant previewVariant() { return menu.hasWoodenPreview() ? menu.previewVariant() : null; }
    @Override protected Component colorTooltip() { return Component.translatable("stardewcraft.wooden_chest.color_picker"); }

    @Override
    public void port$renderSlot(GuiGraphics graphics, Slot slot) {
        super.port$renderSlot(graphics, slot);
        if (menu.layout() == ChestMenuLayout.ENRICHER && slot.index > 0
                && slot.hasItem() && !menu.getSlot(0).mayPlace(slot.getItem())) {
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 175);
            graphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0x80504A47);
            graphics.pose().popPose();
        }
    }
}
