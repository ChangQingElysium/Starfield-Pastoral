package com.stardew.craft.client.gui.festival;

import com.stardew.craft.network.payload.WinterStarGiftSelectionPayload;
import com.stardew.craft.festival.WinterStarFestivalService;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

public final class WinterStarGiftSelectionScreen extends FestivalInventorySelectionScreen {
    private final String npcId;

    public WinterStarGiftSelectionScreen(String npcId, String npcDisplayName) {
        super(Component.translatable("stardewcraft.festival.winter_star.select_gift", npcDisplayName));
        this.npcId = npcId;
    }

    @Override protected boolean selectable(ItemStack stack) { return WinterStarFestivalService.isEligibleSecretGift(stack); }
    @Override protected void choose(int slot) { PacketDistributor.sendToServer(new WinterStarGiftSelectionPayload(npcId, slot)); }
    @Override protected boolean showsDoneButton() { return true; }
    @Override public boolean shouldCloseOnEsc() { return false; }
}
