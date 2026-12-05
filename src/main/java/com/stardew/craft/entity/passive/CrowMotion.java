package com.stardew.craft.entity.passive;

import com.stardew.craft.model.ModelAnimation;

/** Milliseconds preserve the 170 ms pecks and 360 ms wing cycle across 50 ms server ticks. */
final class CrowMotion {
    static final int LOWER = 820, PECK = 170, RAISE = 740, TAKEOFF = 160;
    static final int LOW = 1, SLOW = 2;

    static int endPeck(int count) {
        return LOWER + PECK * count + RAISE;
    }

    static boolean low(int ms, int count) {
        return ms >= LOWER - 170 && ms < LOWER + PECK * count + 100;
    }

    static boolean contact(int ms, int count) {
        int elapsed = ms - LOWER - 70;
        return elapsed >= 0 && elapsed < PECK * count && elapsed % PECK < 50;
    }

    static boolean flap(int ms, int flags) {
        boolean slow = (flags & SLOW) != 0;
        int elapsed = ms - TAKEOFF - (slow ? 200 : 160);
        return elapsed >= 0 && elapsed % (slow ? 450 : 360) < 50;
    }

    static ModelAnimation sample(int state, int detail, double ms) {
        return switch (state) {
            case CrowEntity.STATE_PECKING -> {
                if (ms < LOWER) yield ModelAnimation.at("lower", ms / 1000);
                double peck = ms - LOWER;
                if (peck < PECK * detail) yield loop("peck", peck);
                yield ModelAnimation.at("raise", (peck - PECK * detail) / 1000);
            }
            case CrowEntity.STATE_FLYING_AWAY -> ms < TAKEOFF
                    ? ModelAnimation.at((detail & LOW) != 0 ? "flush_low" : "takeoff", ms / 1000)
                    : loop((detail & SLOW) != 0 ? "fly_slow" : "fly", ms - TAKEOFF);
            case CrowEntity.STATE_SLEEPING -> ms < 320
                    ? ModelAnimation.at("doze", ms / 1000) : loop("sleep", ms - 320);
            case CrowEntity.STATE_WAKING -> ModelAnimation.at("wake", ms / 1000);
            case CrowEntity.STATE_HOPPING -> ModelAnimation.at("hop", ms / 1000);
            default -> loop("idle", ms);
        };
    }

    private static ModelAnimation loop(String clip, double ms) {
        return ModelAnimation.loop(clip).withTime(ms / 1000);
    }

    private CrowMotion() {}
}
