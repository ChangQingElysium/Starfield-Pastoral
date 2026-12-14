package com.stardew.craft.client.weapon.glow;

/**
 * The dwarf dagger's hand-drawn pixel boards (one cell = a sixteenth of a block), written out from the art sheet
 * {@code 矮人匕首/像素层/art.py}; do not edit by hand. Letters are roles, coloured by age:
 * H molten core, M molten edge, E crack lip, k deep crack, C copper bead, s scorch (darkens the ground).
 */
final class CopperArt {
    /** Three 9 × 24 seam pieces (a block and a half each), laid in turn, mirrored every other piece. */
    static final String[][] SEAM = {
            {"....k....", "...kE....", "...EM....", "...MH....", "...MHk...", "..sEHM...", "...EHM...", "...kHE...", "....HE...", "....HMk..", "...kHHE..", "...EMHk..", "...sEH...", "....MH...", "....MHE..", "....kHM..", "...kMHE..", "...EHM...", "..sEH....", "...MHk...", "...MH....", "...EHE...", "....Hk...", "....M...."},
            {"....M....", "....HE...", "...kHM...", "...EHM...", "...MH....", "..kMHs...", "..EHM....", "..MHk....", "..MHE....", "..kHHk...", "...EHM...", "...kMHE..", "....EHM..", "....kHM..", "....MHs..", "...kHE...", "...EH....", "...MHk...", "...MHE...", "...kHM...", "....HM...", "...sHE...", "....Hk...", "....M...."},
            {"....M....", "....Hk...", "....HE...", "...EHM...", "...MHk...", "...MH....", "...kHE...", "....HM...", "....HMk..", "...sEHE..", "....kHM..", "....MHk..", "...kHE...", "...EHM...", "...MH....", "..sMHk...", "...EHE...", "...kHM...", "....HM...", "....HEk..", "...kHHE..", "...EMH...", "....EH...", "....M...."}};
    /** Side veins off the seam, drawn going right; mirrored for the left. Row 1 meets the seam. */
    static final String[][] BRANCH = {
            {"....kE......", "HHMEEMHk....", "HMMk.kEMEEk.", "kE.........."},
            {"HMEk......", "HHMMEkEk..", "kE...kEMEk"},
            {"HMk.....", "HHMEEk..", "..kEMEk."}};
    /** The four right-angled cracks under the caster's feet. */
    static final String[] CROSS = {"........k........", "........E........", ".......kM........", ".......EH........", "........HE.......", "........M........", ".......MH........", "kEk....HHM.......", "..EMMHHHHHHMMEEk.", ".....kMHHk...kEk.", ".......MH........", "........HM.......", "........ME.......", ".......kH........", ".......EM........", "........E........", "........k........"};
    /** The cleavage mark on the weak-pointed target, a bead where its arms meet. */
    static final String[] WEAK = {".......k.......", ".......E.......", "......kM.......", "......EH.......", ".......Hk......", "..k....ME......", "..EMk..H.....k.", "...kMMHCHMMEkE.", "......kHk......", "......MH.......", ".....kH........", ".....EM........", "......Ek.......", "......k........"};
    /** Chip shapes: 1 the lit cell, 2 the shaded one. */
    static final String[][] CHIP_ROCK = {{"1"}, {"12"}, {"1.", "22"}, {"11", "12"}};
    static final String[][] CHIP_BEAD = {{"1"}, {"1"}, {"12"}};
    static final String[][] CHIP_PATINA = {{"12"}, {"1", "2"}, {"11", "2."}};
    static final String[][] CHIP_CRUMBLE = {{"1"}, {"12"}, {"1.", "12"}, {"11", "22"}, {"1", "2", "2"}};
    /** Role colours (ARGB) per state, in role order H M E k C s. */
    static final String ROLES = "HMEkCs";
    static final int[] HOT = {0xFFFFF6C0, 0xFFFFC23A, 0xFFD8401A, 0xFF4A1612, 0xFFFFE066, 0x5A281814};
    static final int[] ANNEAL = {0xFFF46A1E, 0xFFC03A1A, 0xFF6E1410, 0xFF2E1010, 0xFFE98A46, 0x50281814};
    static final int[] COLD = {0xFF7A2418, 0xFF4E1814, 0xFF2E1010, 0xFF1C0C0C, 0xFF92382E, 0x3C281814};
    static final int[] WEAK_IDLE = {0xFFB4361A, 0xFF6E1410, 0xFF3A1414, 0xFF1C0C0C, 0xFFE98A46, 0x00000000};
    static final int[] WEAK_PULSE = {0xFFFFF6C0, 0xFFFFC23A, 0xFFD8401A, 0xFF4A1612, 0xFFFFF6C0, 0x00000000};
    static final int[] COL_ROCK = {0xFF8C785E, 0xFF3A2C2C};
    static final int[] COL_BEAD = {0xFFFFE066, 0xFFD8401A};
    static final int[] COL_PATINA = {0xFFC0EABC, 0xFF449276};
    static final int[] COL_CRUMBLE = {0xFF92D2A0, 0xFF1E4A48};

    private CopperArt() {}
}
