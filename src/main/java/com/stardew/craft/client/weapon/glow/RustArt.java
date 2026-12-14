package com.stardew.craft.client.weapon.glow;

/**
 * The rusty sword's hand-drawn pixel layer (one cell = a sixteenth of a block), written out from
 * {@code 生锈的剑/像素层/art.py} and {@code paint.py} by {@code export_java.py}; do not edit by hand.
 */
final class RustArt {
    private RustArt() {}

    /** The bloom's four colour states (fresh, ochre, red-brown, black-brown), dark to light, ARGB. */
    static final int[][] RAMP = {
            {0xFF3A1E1C, 0xFF5A2A1E, 0xFF7E3A1F, 0xFFA44E22, 0xFFC66426, 0xFFDC7C30, 0xFFEA9642, 0xFFF2B25C},
            {0xFF34201C, 0xFF4E2A1E, 0xFF6E3A22, 0xFF8C4C26, 0xFFA8602C, 0xFFBC7636, 0xFFCC8E46, 0xFFD8A45C},
            {0xFF2C1A1A, 0xFF44221E, 0xFF5E2E22, 0xFF7A3A26, 0xFF924828, 0xFFA65830, 0xFFB86C3C, 0xFFC6804C},
            {0xFF1E1416, 0xFF2C1A1A, 0xFF3C221E, 0xFF4E2C22, 0xFF603626, 0xFF72422C, 0xFF844E34, 0xFF96603E},
    };

    /** The rust puff at the hit: three frames, drifting right and down (mirror for a cut going left). */
    static final String[][] PUFF = {
            {".........", "..L......", ".LLM.L...", ".LMMMLM..", "..MMMMDM.", "...MDMDD.", "....DD.D.", "......D..", "........."},
            {"..L......", ".LLM..L..", ".LMM.LMM.", "..MD.MMD.", "......D..", "..MM.....", ".MMDD..S.", "..DD.....", "........."},
            {"S........", ".L....S..", "......M..", "..M...MD.", ".........", ".D.......", ".MD....S.", "......D..", "...D....."},
    };
    static final int[] PUFF_MS = {0, 70, 150, 260};
    static final String PUFF_KEYS = "LMDS";
    static final int[] PUFF_COL = {0xFFE8A060, 0xFFB86A36, 0xFF7A3E24, 0xFFC47E44};

    /** Rust scale chips (voxels): digits are steps of the bloom's current ramp. */
    static final String[][] CHIPS = {{"65", "4."}, {"654"}, {".5", "43"}, {"56", "45"}, {"5", "4", "3"}};

    /** The stain left on the ground: colour roles, and the order cells go (1 first, 9 last). */
    static final String[] STAIN = {"....oo.oo....", "..oommmmmoo..", ".ommmddmmmmo.", "ommddddddmmo.", ".omdddddddmmo", "..ommddddmmo.", ".ooommmmmoo..", "...oo.ooo....", "....o........"};
    static final String[] STAIN_ORDER = {"....12.21....", "..124555421..", ".13467765431.", "135689987542.", ".246899987531", "..1357887531.", ".1124555421..", "...12.121....", "....1........"};
    static final String STAIN_KEYS = "omd";
    static final int[] STAIN_COL = {0xFFA8602C, 0xFF7A3A26, 0xFF4A2820};
    static final int STAIN_MS = 600;

    /** The charge: rust specks on the blade (top-left texel on the 48 × 48 sprite), each 2 × 2. */
    static final int[][] SPECKS = {{22, 24}, {26, 20}, {30, 17}, {33, 13}, {37, 10}};
    static final String[] SPECK = {"OL", "DO"};
    static final String SPECK_KEYS = "DOL";
    static final int[] SPECK_COL = {0xFF6E3A22, 0xFFD07030, 0xFFF0A050};
}
