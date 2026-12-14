package com.stardew.craft.client.weapon.glow;

/**
 * The iron edge's hand-drawn pixel layer, written out from {@code 铁刃/像素层/art.py} by {@code export_java.py};
 * do not edit by hand.
 */
final class IronEdgeArt {
    private IronEdgeArt() {}

    /** Colour keys: white, yellow-white, orange, red, dark red, steel white, grey iron, dark iron. */
    static final String KEYS = "WYORKSGD";
    static final int[] COL = {0xFFFFF0, 0xFFE08A, 0xFFB648, 0xE8682A, 0xA83420, 0xCACFD8, 0x858BA0, 0x43465E};
    /** Embers off a hot plate or a hot strike, head first. */
    static final String[] EMBER = {"Y", "O", "R"}, EMBER_SMALL = {"O", "K"};
    /** The white spark of a cold strike. */
    static final String[] SPARK = {".S.", "SWS", ".S."};
    /** Iron filings kicked up as the plates rise, one cell each. */
    static final String FILINGS = "DGGDS";
}
