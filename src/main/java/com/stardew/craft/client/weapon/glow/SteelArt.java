package com.stardew.craft.client.weapon.glow;

/**
 * The steel smallsword's hand-drawn pixel layer (one cell = a sixteenth of a block), written out from
 * {@code 钢制轻剑/像素层/art.py} by {@code export_java.py}; do not edit by hand.
 */
final class SteelArt {
    private SteelArt() {}

    /** Colour keys: cold steel W I S M D, hot sparks Y O R B. */
    static final String KEYS = "WISMDYORB";
    static final int[] COL = {0xFFF4F8FC, 0xFFDCE6F0, 0xFFAEBACC, 0xFF7E8CA4, 0xFF3E4860, 0xFFFFF0C8, 0xFFFFC870, 0xFFF09038, 0xFFB85428};

    /** The sheen running up a blade: three frames by position. */
    static final String[][] GLINT = {
            {".......", ".......", "...I...", "..IWI..", "...I...", ".......", "......."},
            {"...S...", "...I...", "..IWI..", "SIWWWI.", "..IWI..", "...I...", "......."},
            {".......", "...S...", "...I...", ".SIWS..", "...I...", ".......", "......."},
    };

    /** The parry's spark star and when each frame starts (the last number is the end). */
    static final String[][] STAR = {
            {"...............", "...............", "...............", "...............", ".......O.......", ".......Y.......", "......YWY......", "....OYWWWYO....", "......YWY......", ".......Y.......", ".......O.......", "...............", "...............", "...............", "..............."},
            {".......R.......", ".......O.......", "...B...O.......", ".......Y...O...", ".......Y.......", "......OYO......", ".....OYWYO.....", "ROOYYYWWWYYO...", ".....OYWYO.....", "......OYO......", ".......Y.......", "...O...O.......", ".......R...B...", ".......R.......", "..............."},
            {".......B.......", "...............", ".......R.......", "..B....O....R..", "...............", ".......O.......", "......ROR......", "BR..ROOYOOR....", "......ROR......", ".......R.......", "...............", "...R...B.......", "...............", "...........B...", "..............."},
    };
    static final int[] STAR_MS = {0, 60, 150, 260};

    /** Sparks running round the ring, by age. */
    static final String[][] RUN = {
            {".Y.", "YWY", ".Y."},
            {".O.", "OYO", ".O."},
            {"...", ".R.", "..."},
    };

    /** The riposte's line: the middle cross-section (top to bottom), the caster's end and the target's end. */
    static final String[] LINE_MID = {"S", "W", "M", "D"};
    static final String[] LINE_TAIL = {"......SS", "..IIWWWW", "....MMMM", "......DD"};
    static final String[] LINE_HEAD = {"SS...", "WWWWI", "MMMI.", "D...."};

    /** The touché mark and its frame times. */
    static final String[][] TOUCHE = {
            {"WII.......IIW", "I...........I", "......W......", "......W......", "......W......", "......I......", ".WWWWI.IWWWW.", "......I......", "......W......", "......W......", "......W......", "I...........I", "WII.......IIW"},
            {".............", ".SII.....IIS.", ".I....W....I.", ".I....W....I.", "......I......", "......S......", "..WWISDSIWW..", "......S......", "......I......", ".I....W....I.", ".I....W....I.", ".SII.....IIS.", "............."},
            {".............", ".............", "..SI.....IS..", "..S...I...S..", "......S......", ".............", "...IS.D.SI...", ".............", "......S......", "..S...I...S..", "..SI.....IS..", ".............", "............."},
    };
    static final int[] TOUCHE_MS = {0, 70, 320, 440};
}
