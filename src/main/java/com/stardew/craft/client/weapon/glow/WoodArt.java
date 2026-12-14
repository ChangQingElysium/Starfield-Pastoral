package com.stardew.craft.client.weapon.glow;

/**
 * The wooden blade's hand-drawn pixel layer (one cell = a sixteenth of a block), written out from
 * {@code 木剑/像素层/art.py} by {@code export_java.py}; do not edit by hand.
 */
final class WoodArt {
    private WoodArt() {}

    /** Colour keys: soil K E H L, young leaf G M D, autumn leaf Y O R, bark B b. */
    static final String KEYS = "KEHLGMDYORBb";
    static final int[] COL = {0xFF3A2418, 0xFF5A3A24, 0xFF7A5434, 0xFF9A7048, 0xFFBCD45A, 0xFF6CA238, 0xFF2F6A30, 0xFFFAEA9A, 0xFFECB848, 0xFFC46E22, 0xFF966A40, 0xFF5E3A26};
    /** Young leaf keys and the autumn key each turns into. */
    static final String YOUNG = "GMD", OLD = "YOR";

    /** Soil clods thrown up as the sapling breaks through (voxels). */
    static final String[][] CLODS = {{"LH.", "HEK", ".K."}, {"HL", "EK"}, {".LH", "HHE", "EK."}};
    /** A falling leaf turning over: four frames. */
    static final String[][] LEAF = {{".GG.", "GMMG", "MMD.", ".Db."}, {"....", "GMMD", "..b.", "...."}, {".MD.", "MDDD", "DDb.", "...."}, {"...G", "..M.", ".Db.", "b..."}};
    /** A bud on the blade: closed, opening, two leaves (row 0 furthest from the blade). */
    static final String[][] BUD = {{".....", "..B..", "..b.."}, {"..G..", ".MB..", "..b.."}, {"GG...", "DMbGG", "..bMD"}};
    /** Grass bits (voxel colours). */
    static final String GRASS = "GMDM";
}
