package com.stardew.craft.platform.fabric.client.event;

import com.stardew.craft.platform.fabric.event.Event;
import com.stardew.craft.platform.fabric.util.TriState;
import net.minecraft.world.entity.Entity;

public final class RenderNameTagEvent extends Event {
    private final Entity entity;
    private TriState canRender = TriState.DEFAULT;
    public RenderNameTagEvent(Entity entity) { this.entity = entity; }
    public Entity getEntity() { return entity; }
    public void setCanRender(TriState value) { canRender = value; }
    public TriState canRender() { return canRender; }
}
