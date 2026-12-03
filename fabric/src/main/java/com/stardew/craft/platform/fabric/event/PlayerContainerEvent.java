package com.stardew.craft.platform.fabric.event;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;

public abstract class PlayerContainerEvent extends PlayerEvent {
    private final AbstractContainerMenu container;
    private PlayerContainerEvent(Player player, AbstractContainerMenu container) {
        super(player);
        this.container = container;
    }
    public AbstractContainerMenu getContainer() { return container; }
    public static final class Open extends PlayerContainerEvent {
        public Open(Player player, AbstractContainerMenu menu) { super(player, menu); }
    }
    public static final class Close extends PlayerContainerEvent {
        public Close(Player player, AbstractContainerMenu menu) { super(player, menu); }
    }
}
