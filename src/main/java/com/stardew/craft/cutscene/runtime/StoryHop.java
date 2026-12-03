package com.stardew.craft.cutscene.runtime;

import net.minecraft.util.Mth;

/** Draw-time vertical displacement. The actor stays on its floor or furniture support. */
public final class StoryHop {
    public interface Actor {
        void startStoryHop(float height);
    }

    private int startTick;
    private float height;

    public void start(int tick, float height) {
        this.startTick = tick;
        this.height = height;
    }

    public float offset(int tick, float partialTick) {
        // Character.jump offsets the sprite for roughly 32 original frames (10.5 MC ticks).
        float progress = Mth.clamp((tick - startTick + partialTick) / 10.5F, 0, 1);
        return 4 * height * progress * (1 - progress);
    }
}
