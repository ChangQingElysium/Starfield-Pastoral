package com.stardew.craft.festival.nightmarket;

/** Server game ticks. The shutters close during ascent and open only after descent. */
public record SubmarineVoyage(long startedAt, boolean returning) {
    public static final SubmarineVoyage DOCKED = new SubmarineVoyage(-1, false);
    public static final int TRAVEL_TICKS = 400;
    public static final int HATCH_TICKS = 100;

    public boolean docked() {
        return startedAt < 0;
    }

    public boolean reachedSurface(long tick) {
        return returning && tick - startedAt >= TRAVEL_TICKS;
    }

    public boolean canFish(long tick) {
        return !docked() && !returning && tick - startedAt >= TRAVEL_TICKS + HATCH_TICKS;
    }

    /** Depth travels independently of the shutters. The dial is already at the bottom as they open. */
    public double depth(double tick) {
        if (docked()) return 0;
        double progress = com.stardew.craft.port.PortJava.clamp((tick - startedAt) / TRAVEL_TICKS, 0, 1);
        return returning ? 1 - progress : progress;
    }

    /** Source ambient colour chases each target channel by one unit per 60 Hz frame. */
    public float ambient(int darkest, double age) {
        if (docked()) return 0;
        double travel = com.stardew.craft.port.PortJava.clamp(age / TRAVEL_TICKS,0,1);
        double target = returning ? Math.min(darkest*(1-travel), darkest-50+3*age) : darkest*travel;
        if (!returning && age>=TRAVEL_TICKS+HATCH_TICKS)
            target = Math.max(darkest-50,darkest-3*(age-TRAVEL_TICKS-HATCH_TICKS));
        return (float)com.stardew.craft.port.PortJava.clamp(target/255,0,1);
    }

    public enum Signal { OFF, RED, GREEN }

    public Signal signal(long tick) {
        if (docked() || reachedSurface(tick)) return Signal.OFF;
        return canFish(tick) ? Signal.GREEN : Signal.RED;
    }

    public double aperture(double tick) {
        if (docked()) return 0;
        double age = tick - startedAt;
        return com.stardew.craft.port.PortJava.clamp(returning ? 1 - age / HATCH_TICKS : (age - TRAVEL_TICKS) / HATCH_TICKS, 0, 1);
    }
}
