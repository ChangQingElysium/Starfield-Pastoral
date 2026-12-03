package com.stardew.craft.platform.fabric.client.event;

import com.stardew.craft.platform.fabric.event.Event;
import net.minecraft.world.phys.BlockHitResult;

public abstract class RenderHighlightEvent extends Event {
    private RenderHighlightEvent() { super(true); }
    public static final class Block extends RenderHighlightEvent {
        private final BlockHitResult target;
        public Block(BlockHitResult target) { this.target = target; }
        public BlockHitResult getTarget() { return target; }
    }
}
