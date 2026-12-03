package com.stardew.craft.client.gingerisland;

import com.stardew.craft.client.gui.common.SdvItemGrabArt;
import com.stardew.craft.client.gui.common.SdvItemGrabScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import com.stardew.craft.menu.SdvItemGrabLayout;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class ParcelOverflowScreen<T extends AbstractContainerMenu> extends SdvItemGrabScreen<T> {
    private final SdvItemGrabArt.Source source;

    public ParcelOverflowScreen(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title, SdvItemGrabLayout.grid(12, 3));
        this.source = menu instanceof com.stardew.craft.festival.squid.SquidFestRewards
                ? SdvItemGrabArt.Source.GIFT : SdvItemGrabArt.Source.OVERFLOW;
    }

    @Override protected int containerSlots() { return menu.slots.size() - 36; }
    @Override protected SdvItemGrabArt.Source receiveSource() { return source; }
}
