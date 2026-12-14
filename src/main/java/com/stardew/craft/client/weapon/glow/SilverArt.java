package com.stardew.craft.client.weapon.glow;

/**
 * The silver saber's hand-drawn pixel layer, written out from {@code 银刀/像素层/art.py} by {@code export_java.py};
 * do not edit by hand.
 */
final class SilverArt {
    private SilverArt() {}

    /** Colour keys: white, ice, silver, mid silver, dark blue-grey, sapphire. */
    static final String KEYS = "WISMDB";
    static final int[] COL = {0xFFFFFDF6, 0xFFE6EBF2, 0xFFC8D0E0, 0xFF8E98B2, 0xFF4E5870, 0xFF6A9CE8};
    /** Dial ticks stood along a blink, top to bottom: a long one every {@link #TICK_EVERY}, short ones between. */
    static final String[] TICK_MAJOR = {"W", "I", "S", "S", "B"}, TICK_MINOR = {"I", "S", "M"};
    /** Each key one step dimmer, as the ticks die. */
    static final String FADE_FROM = "WISBM", FADE_TO = "SSMMD";
    static final int TICK_EVERY = 3;
    /** The watch chain, link by link down from the bow. */
    static final String CHAIN = "SMISM";
    /** The glint as the lid snaps shut. */
    static final String[] GLINT = {"..I..", "..W..", "IWWWI", "..W..", "..I.."};
}
