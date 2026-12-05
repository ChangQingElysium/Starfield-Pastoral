package com.stardew.craft.block.decor;

/** Shared winter rule for the visible water and its ambient sound. */
public final class ParkFountainSeasons {
    private static volatile int clientSeason;

    private ParkFountainSeasons() {}

    public static void updateClientSeason(int season) { clientSeason = season; }
    public static int clientSeason() { return clientSeason; }

    public static boolean flows(int season) { return season != 3; }
}
