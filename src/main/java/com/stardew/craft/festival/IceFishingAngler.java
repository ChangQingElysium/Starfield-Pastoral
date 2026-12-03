package com.stardew.craft.festival;

/** Event.festivalUpdate tests the *remaining* milliseconds against each villager's interval. */
public enum IceFishingAngler {
    WILLY("willy", 598), PAM("pam", 918), ELLIOTT("elliott", 1198);

    public final String npc;
    final int period;

    IceFishingAngler(String npc, int period) {
        this.npc = npc;
        this.period = period;
    }

    public static IceFishingAngler fromNpc(String npc) {
        for (var angler : values()) if (angler.npc.equals(npc)) return angler;
        return null;
    }

    public double ticksAfterCatch(double elapsed) {
        double first = IceFishingRound.DURATION_TICKS % period + 1;
        return elapsed < first ? -1 : (elapsed - first) % period;
    }
}
