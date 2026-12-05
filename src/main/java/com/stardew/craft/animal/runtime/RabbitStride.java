package com.stardew.craft.animal.runtime;

import com.stardew.craft.model.ModelAnimation;

/** Horizontal travel drives a full push-off and landing. The rig supplies all vertical motion. */
final class RabbitStride {
    private final boolean baby;
    private boolean fast;
    private double phase;
    private double advance;

    RabbitStride(boolean baby) {
        this.baby = baby;
    }

    private double duration() {
        return baby ? (fast ? .4 : .6) : (fast ? .5 : .8);
    }

    void tick(double distance) {
        if (!Double.isFinite(distance) || distance >= .6) {
            phase = advance = 0;
            return;
        }
        boolean moving = distance > .003;
        boolean starting = phase == 0 || phase >= 1;
        if (phase >= 1) phase = moving ? phase - 1 : 0;
        if (phase == 0 && !moving) {
            advance = 0;
            return;
        }
        // Both clips start in contact. Only change gait at that boundary.
        if (starting) fast = distance > (fast ? .065 : .085);
        double normal = 1 / (20 * duration());
        double length = (baby ? .65 : 1) * (fast ? 1.25 : .75);
        advance = moving ? com.stardew.craft.port.PortJava.clamp(distance / length, normal * .7, normal * 1.35)
                : Math.min(1 - phase, normal);
        phase += advance;
    }

    ModelAnimation sample(float partialTick) {
        if (advance == 0) return null;
        double time = (phase - advance * (1 - partialTick)) * duration();
        return ModelAnimation.loop(fast ? "bound" : "hop").withTime(time);
    }
}
