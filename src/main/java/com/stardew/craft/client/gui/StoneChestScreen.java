package com.stardew.craft.client.gui;

import com.stardew.craft.block.utility.ChestVariant;
import com.stardew.craft.client.gui.common.SdvChestScreen;
import com.stardew.craft.menu.StoneChestMenu;
import com.stardew.craft.network.payload.StoneChestColorSelectPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** Stone chest (and its migration recovery rows) as the original ItemGrabMenu chest mode. */
@SuppressWarnings("null")
public class StoneChestScreen extends SdvChestScreen<StoneChestMenu> {

    public StoneChestScreen(StoneChestMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, menu.layout());
    }

    @Override protected boolean canOrganize() { return true; }
    @Override protected boolean canChangeColor() { return true; }
    @Override protected int colorSelection() { return menu.getColorSelection(); }
    @Override protected void sendColor(int color) { PacketDistributor.sendToServer(new StoneChestColorSelectPayload(color)); }
    @Override protected ChestVariant previewVariant() { return ChestVariant.STONE; }
    @Override protected Component colorTooltip() { return Component.translatable("stardewcraft.stone_chest.color_picker"); }
}
