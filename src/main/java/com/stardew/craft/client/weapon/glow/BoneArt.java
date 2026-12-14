package com.stardew.craft.client.weapon.glow;

/**
 * The bone sword skill's hand-drawn pixel layer, written out from {@code 骨剑/像素层/art.py} by {@code export_java.py};
 * do not edit by hand.
 */
final class BoneArt {
    private BoneArt() {}

    /** Colour keys: bone white to slate (as the shackle), cold glint. */
    static final String KEYS = "WIBTGSC";
    static final int[] COL = {0xFCF8EC, 0xEEE6D2, 0xD8CEB8, 0xB8AE9E, 0x948C88, 0x6E6870, 0xD2F6FF};
    /** Bone chips the shackle breaks into, lit corner top left. */
    static final String[][] CHIPS = {{"IB.", "BTG"}, {".I", "IT", "TG"}, {"WB", "TS"}, {"IIB.", ".BTG"}};
    /** Chalk dust, one cell each. */
    static final String CHALK = "IBTBG";
    static final String[] GLINT = {".C.", "CWC", ".C."};
}
