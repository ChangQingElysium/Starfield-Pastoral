package com.stardew.craft.client.weapon.glow;

/**
 * The meowmere's hand-drawn pixel sprites (喵剑/像素层/art.py keeps the same tables). Keys: W white, 1 warm white;
 * prism light and base: c/C water cyan, s/S sky, l/L lilac, k/K cherry pink, a/A apricot (the blade's own colours);
 * d deep lilac; p/q/r paw pinks; h/H the sprite's own hue, light and base, chosen when it is drawn.
 */
final class MeowArt {
    private MeowArt() {}

    static final String KEYS = "W1cCsSlLkKaAdpqr";
    static final int[] COL = {0xFFFFFF, 0xFFF6EC, 0xC6F4F6, 0x86DCEA, 0xCCDDFF, 0x94B6FF, 0xE0CFFF, 0xB596F4, 0xFFD3E8,
            0xFF97C6, 0xFFE3C2, 0xFFB982, 0x8466D2, 0xFFC4D6, 0xF59AB9, 0xD86C98};
    /** The five prism hues, light then base, in the order the symphony fans them: cyan, sky, lilac, pink, apricot. */
    static final int[] HUE_LIGHT = {0xC6F4F6, 0xCCDDFF, 0xE0CFFF, 0xFFD3E8, 0xFFE3C2};
    static final int[] HUE = {0x86DCEA, 0x94B6FF, 0xB596F4, 0xFF97C6, 0xFFB982};

    /** A twinkle, small to big and back: one texel, a cross, the long-armed star, the short star. */
    static final String[] STAR_1 = {"W"};
    static final String[] STAR_3 = {".1.", "1W1", ".1."};
    static final String[] STAR_5 = {"..h..", "..1..", "h1W1h", "..1..", "..h.."};
    static final String[] STAR_7 = {"...H...", "...h...", "..1W1..", "Hh1W1hH", "..1W1..", "...h...", "...H..."};
    static final String[][] TWINKLE = {STAR_1, STAR_3, STAR_7, STAR_5, STAR_3, STAR_1};

    /** A cat's paw print: two inner toes, two outer toes set lower, the main pad with its two lobes. */
    static final String[] PAW = {
            "..p.p..",
            "..q.q..",
            "p.....p",
            "q.....q",
            "..ppp..",
            ".pqqqp.",
            ".qqrqq.",
            "..q.q.."};
    /** The small paw it pops from. */
    static final String[] PAW_SMALL = {".p.p.", "p...p", ".ppp.", ".qrq.", "..q.."};

    /** The tip's flash as a cat is let go: a four-point glint, white heart. */
    static final String[] FLASH = {
            "....h....",
            "....1....",
            "....W....",
            "...1W1...",
            "h1WWWWW1h",
            "...1W1...",
            "....W....",
            "....1....",
            "....h...."};
    /** Eight beads round the flash, each its own hue. */
    static final String[] BEADS = {
            ".....c.....",
            "...........",
            "..k.....s..",
            "...........",
            "...........",
            "a.........l",
            "...........",
            "...........",
            "..l.....a..",
            "...........",
            ".....s....."};

    /** The bounce: a ring of short prism dashes, widening and breaking up over three frames. */
    static final String[] BOING_1 = {
            "..Csl..",
            ".a...k.",
            "K.....a",
            "l.....C",
            "s.....s",
            ".c...L.",
            "..aLk.."};
    static final String[] BOING_2 = {
            "....csl....",
            "..a.....k..",
            ".K.......a.",
            "...........",
            "l.........c",
            "S.........s",
            "c.........L",
            "...........",
            ".a.......k.",
            "..l.....C..",
            "....kAs...."};
    static final String[] BOING_3 = {
            "......cs.......",
            "...............",
            "..a.........l..",
            "...............",
            "...............",
            "k.............c",
            "...............",
            "l.............s",
            "...............",
            "s.............k",
            "...............",
            "...............",
            "..c.........a..",
            "...............",
            ".......lk......"};

    /** The prism the big cat breaks into: a white ridge, cyan and sky above, lilac and pink below, an apricot point. */
    static final String[] PRISM = {
            "....W....",
            "...W1W...",
            "..1cWs1..",
            ".1ccWss1.",
            "1cccWsss1",
            ".lllWkkk.",
            "..llWkk..",
            "...lWk...",
            "....a...."};

    /** Three claw cuts along the swing (cyan, pink, lilac): light hue on the upper edge, base below, a white tip. */
    static final String[] CLAW = {
            "..cc................",
            "..CCccc.............",
            "....CCCccc..........",
            ".......CCCcccW......",
            ".kk.......CCCcWW....",
            ".KKkkk.......CCW....",
            "...KKKkkk...........",
            "......KKKkkkW.......",
            "ll.......KKKkWW.....",
            "LLlll.......KKW.....",
            "..LLLlll............",
            ".....LLLlllW........",
            "........LLLlWW......",
            "...........LLW......"};

    /** A prism star: eight rays in their own hues, white only at the heart. */
    static final String[] RAYS = {
            "........C........",
            "........c........",
            "........c........",
            "...K....c....A...",
            "....k...c...a....",
            ".....k..c..a.....",
            "......k.1.a......",
            ".......1W1.......",
            "Llllll1WWW1aaaaaA",
            ".......1W1.......",
            "......l.1.k......",
            ".....l..s..k.....",
            "....l...s...k....",
            "...L....s....K...",
            "........s........",
            "........s........",
            "........S........"};

    /** A tuft of cat fur. */
    static final String[] TUFT = {".1a", "1a."};

    /** Colour of a key; {@code hue} is the sprite's own hue index for h and H. */
    static int col(char ch, int hue) {
        if (ch == 'h') return HUE_LIGHT[hue];
        if (ch == 'H') return HUE[hue];
        return COL[KEYS.indexOf(ch)];
    }

    /** The hit boards' palette: a pixel grid takes thirteen colours, so the paw pinks fold into the cherry pinks. */
    static final int[] HIT_PAL = {0xFFFFFF, 0xFFF6EC, 0xC6F4F6, 0x86DCEA, 0xCCDDFF, 0x94B6FF, 0xE0CFFF, 0xB596F4, 0xFFD3E8,
            0xFF97C6, 0xFFE3C2, 0xFFB982, 0xD86C98};

    /** Palette index of a key on {@link #HIT_PAL}; h and H take {@code hue}. */
    static int index(char ch, int hue) {
        return switch (ch) {
            case 'h' -> 2 + hue * 2;
            case 'H' -> 3 + hue * 2;
            case 'p' -> 8;
            case 'q' -> 9;
            case 'r', 'd' -> 12;
            default -> KEYS.indexOf(ch);
        };
    }
}
