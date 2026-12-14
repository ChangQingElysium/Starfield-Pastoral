package com.stardew.craft.client.weapon.glow;

/**
 * The claymore skill's hand-drawn pixel layer, written out from {@code 大剑/像素层/art.py} by {@code export_java.py};
 * do not edit by hand.
 */
final class ClaymoreArt {
    private ClaymoreArt() {}

    /** Colour keys: steel white, cold silver, blue-grey, deep steel, brass spark. */
    static final String KEYS = "WLSDY";
    static final int[] COL = {0xF4F6FA, 0xD2DAE8, 0x8894B8, 0x465070, 0xFFE9AE};
    /** Curled steel shavings, lit edge on top. */
    static final String[][] SHAVINGS = {{"WS.", ".SD"}, {".W", "SD"}, {"LSS", "..D"}, {"W.", "LS", ".D"}};
}
