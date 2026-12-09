package com.stardew.craft.client.weapon.firstperson;

/**
 * The infinity blade's shared colours and thresholds. Mirrors {@code INF_PAL} in
 * {@code build/work/weapon-vfx-craft/preview/infinity_paint.js}: 0 head white, 1 pink-white, 2 pink,
 * 3 magenta, 4 gold, 5 lilac, 6 violet, 7 indigo, 8 void, 9 dark gold (crit star tips only).
 */
public final class InfinityPixels {
    public static final int[] PAL = {0xFFFFFF, 0xFFE6F6, 0xFFA6E4, 0xF060D0, 0xFFD27A, 0xC870F0, 0x8A3CD8, 0x4C1C96,
            0x22093F, 0xE89A3C};
    /** Singularity stacks from which the blade is evolved (gold rim, echo, orbiting pixels). */
    public static final int EVOLVED = 12;
    /** Stacks from which the blade is critical (a tiny black hole at the tip; the collapse has its finale). */
    public static final int CRITICAL = 16;

    public static final int WHITE = 0xFFFFFF, CREAM = 0xFFF0D8, GOLD = 0xFFD27A, AMBER = 0xE89A3C, PINK = 0xFF9ADE,
            MAG = 0xF060D0, LIL = 0xC870F0, VIO = 0x8A3CD8, IND = 0x4C1C96, VOID = 0x0C0618, VOID2 = 0x180A2C;

    private InfinityPixels() {}
}
