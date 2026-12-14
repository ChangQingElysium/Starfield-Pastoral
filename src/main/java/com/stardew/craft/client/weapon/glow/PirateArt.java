package com.stardew.craft.client.weapon.glow;

/**
 * The pirate sword's hand-drawn pixel layer (sprite cells and voxels), written out from
 * {@code 海盗剑/像素层/art.py} by {@code export_java.py}; do not edit by hand.
 */
final class PirateArt {
    private PirateArt() {}

    /** Colour keys: blood p R r, hot iron h H F, rope T t u, gold y Y O o. */
    static final String KEYS = "pRrhHFTtuyYOo";
    static final int[] COL = {0xFFE8606C, 0xFFB8243A, 0xFF6E1424, 0xFF7A1C16, 0xFFC8401C, 0xFFF08A30, 0xFFD2B47A, 0xFF9E7C4A, 0xFF62482C, 0xFFFFF2A8, 0xFFF2CC5A, 0xFFC8922E, 0xFF845418};

    /** The blood run along the blade's groove (sprite cells x, y on the 16-cell grid), and where each of the three runs ends. */
    static final int[][] BLOOD_PATH = {{8, 9}, {9, 8}, {10, 7}, {11, 6}, {12, 5}, {12, 4}, {13, 3}};
    /** The cell filled beside each groove cell, so the run reads as one line ({-1, -1}: none). */
    static final int[][] BLOOD_FILL = {{9, 9}, {10, 8}, {11, 7}, {12, 6}, {13, 5}, {13, 4}, {-1, -1}};
    static final int[] BLOOD_SEG = {2, 4, 7};
    static final int[][] BLOOD_DRIP = {{7, 10}, {7, 11}};
    /** The fury: hot iron along the edge, three steps breathing; embers. */
    static final int[][] FURY_EDGE = {{11, 8}, {12, 7}, {13, 6}, {13, 5}, {14, 4}, {14, 3}, {14, 2}, {13, 1}};
    static final String FURY_STEPS = "hHF", EMBER = "FHh";
    /** Rope twist colours, one voxel each along the rope. */
    static final String ROPE = "TtuTTtuuTtu";
    /** A gold coin turning: four frames. */
    static final String[][] COIN = {{".yY.", "yYYO", "YYOo", ".Oo."}, {".yO.", ".YO.", ".Oo.", ".oo."}, {"..Y.", "..O.", "..O.", "..o."}, {".Oy.", ".OY.", ".oO.", ".oo."}};
    /** Blood flicked where the hook bites (voxels). */
    static final String[][] DROPS = {{"pR", "Rr"}, {"p", "R", "r"}, {"R.", "rr"}};
}
