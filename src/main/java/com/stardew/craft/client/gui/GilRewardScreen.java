package com.stardew.craft.client.gui;

import com.stardew.craft.client.gui.common.SdvItemGrabArt;
import com.stardew.craft.client.gui.common.SdvItemGrabScreen;
import com.stardew.craft.menu.SdvItemGrabLayout;
import com.stardew.craft.shop.GilRewardMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Gil's slayer rewards: the default receiving ItemGrabMenu (12 x 3 grid of 16-unit tiles, source_none).
 * The 18 reward previews fill the first cells; claiming stays GilRewardMenu's button logic.
 */
public final class GilRewardScreen extends SdvItemGrabScreen<GilRewardMenu> {
    public GilRewardScreen(GilRewardMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, SdvItemGrabLayout.grid(12, 3));
    }

    @Override protected int containerSlots() { return GilRewardMenu.REWARD_SLOTS; }
    @Override protected SdvItemGrabArt.Source receiveSource() { return SdvItemGrabArt.Source.NONE; }
}
