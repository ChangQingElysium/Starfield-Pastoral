package com.stardew.craft.client.fishing;

import com.stardew.craft.client.gui.common.SdvItemGrabArt;
import com.stardew.craft.client.gui.common.SdvItemGrabScreen;
import com.stardew.craft.fishing.TreasureChestMenu;
import com.stardew.craft.menu.SdvItemGrabLayout;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Fishing treasure: ItemGrabMenu with source_fishingChest, i.e. the 12 x 3 receiving grid, both
 * receive arrows (the upper one carries Cursors 137,412), trash and OK. Lives in client.fishing,
 * so it opts into the design canvas through StardewGuiContentSize (inherited).
 */
public class TreasureChestScreen extends SdvItemGrabScreen<TreasureChestMenu> {
	private static final int CHEST_SLOTS = 36;

	public TreasureChestScreen(TreasureChestMenu menu, Inventory playerInventory, Component title) {
		super(menu, playerInventory, title, SdvItemGrabLayout.grid(12, 3));
	}

	@Override protected int containerSlots() { return CHEST_SLOTS; }
	@Override protected SdvItemGrabArt.Source receiveSource() { return SdvItemGrabArt.Source.FISHING_CHEST; }

	@Override
	protected void init() {
		super.init();
		// A vanilla menu-open packet may already be in flight when fishing is interrupted.
		if (!FishingCatchVisuals.expectsTreasureMenu() && minecraft != null && minecraft.player != null) {
			minecraft.player.closeContainer();
		}
	}
}
