package com.stardew.craft.client.weapon.glow;

/**
 * The cutlass's hand-drawn pixel layer, written out from {@code 弯刀/像素层/art.py} by {@code export_java.py};
 * do not edit by hand. Digits are steps of the sea ramp {@link #RAMP}.
 */
final class CutlassArt {
    private CutlassArt() {}

    /** Deep sea violet to foam white. */
    static final int[] RAMP = {0x16183E, 0x1B3264, 0x1C5384, 0x23799E, 0x3A9FB0, 0x6CC4C0, 0xA8E4D8, 0xEEF8F0};
    /** Drops thrown off as a wave breaks, big and small. */
    static final String[] DROP = {".6..", ".76.", "6775", "5664", ".54."}, DROP_SMALL = {"76", "54"};
    /** Foam lying on the ground after, three shapes by turns. */
    static final String[][] FOAM = {{".77.", "7667", ".76."}, {"77..", "767.", ".677"}, {".7.7", "7767", "..6."}};
}
