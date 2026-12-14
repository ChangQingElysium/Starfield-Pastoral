package com.stardew.craft.client.weapon;

import net.minecraft.world.entity.player.Player;

public final class SingularityClientState {

    private static int stacks = 0;
    /** The stacks just before they last dropped, and when, so a skill that ate them still knows how many. */
    private static int peak = 0;
    private static long peakAt = Long.MIN_VALUE;

    private SingularityClientState() {}

    public static void setStacks(int val) {
        int next = Math.max(0, val);
        if (next < stacks) {
            peak = stacks;
            peakAt = System.currentTimeMillis();
        }
        stacks = next;
    }

    public static int getStacks(Player player) {
        return stacks;
    }

    /** The stacks now, or what they were before a drop in the last {@code ms} milliseconds, whichever is more. */
    public static int recentStacks(long ms) {
        return System.currentTimeMillis() - peakAt <= ms ? Math.max(stacks, peak) : stacks;
    }

    public static void clear() {
        stacks = 0;
        peak = 0;
        peakAt = Long.MIN_VALUE;
    }
}
