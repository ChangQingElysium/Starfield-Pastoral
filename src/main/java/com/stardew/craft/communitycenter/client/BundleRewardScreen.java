package com.stardew.craft.communitycenter.client;

import com.stardew.craft.client.gui.common.SdvItemGrabArt;
import com.stardew.craft.client.gui.common.SdvItemGrabScreen;
import com.stardew.craft.communitycenter.menu.BundleRewardMenu;
import com.stardew.craft.menu.SdvItemGrabLayout;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import javax.annotation.Nonnull;

/**
 * JunimoNoteMenu's reward ItemGrabMenu (source_none): the default 12 x 3 receiving grid above the
 * inventory, receive arrow, trash and OK. Missed-reward menus (54 slots) grow to more rows.
 * Take-only RewardSlot behaviour and per-bundle persistence stay in BundleRewardMenu.
 */
@SuppressWarnings("null")
public class BundleRewardScreen extends SdvItemGrabScreen<BundleRewardMenu> {

    public BundleRewardScreen(@Nonnull BundleRewardMenu menu, @Nonnull Inventory playerInventory, @Nonnull Component title) {
        super(menu, playerInventory, title, receiving(menu.slots.size() - 36));
    }

    /** ItemGrabMenu(IList) uses a 36-capacity, 3-row InventoryMenu; more rewards add rows of 12. */
    public static SdvItemGrabLayout receiving(int rewards) {
        return SdvItemGrabLayout.grid(12, Math.max(3, (rewards + 11) / 12));
    }

    @Override
    public void onClose() {
        // Let the server replace the reward grid directly. A second vanilla close packet
        // could otherwise close the newly opened scroll as well.
        if (menu.getAreaId() >= 0 && minecraft != null && minecraft.gameMode != null
                && minecraft.player != null && minecraft.player.containerMenu == menu) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, BundleRewardMenu.EXIT_REWARDS);
        } else {
            super.onClose();
        }
    }

    @Override protected int containerSlots() { return menu.slots.size() - 36; }
    @Override protected SdvItemGrabArt.Source receiveSource() { return SdvItemGrabArt.Source.NONE; }
}
