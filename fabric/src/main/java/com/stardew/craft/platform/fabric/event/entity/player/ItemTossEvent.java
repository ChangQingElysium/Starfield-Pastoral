package com.stardew.craft.platform.fabric.event.entity.player;

import com.stardew.craft.platform.fabric.event.Event;
import net.minecraft.world.entity.item.ItemEntity;

public final class ItemTossEvent extends Event {
    private final ItemEntity entity;
    public ItemTossEvent(ItemEntity entity) { this.entity = entity; }
    public ItemEntity getEntity() { return entity; }
}
