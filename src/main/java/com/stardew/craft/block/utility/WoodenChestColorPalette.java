package com.stardew.craft.block.utility;

public final class WoodenChestColorPalette {
    public enum TintMaterial {
        DIRECT(255),
        TABLECLOTH(205),
        SOFA(184),
        CUSHION(228),
        OFFICE_SEATING(228),
        STOOL(228),
        DINING_CHAIR(228),
        DINER_VINYL(228),
        BEDDING(208);

        private final int whiteBase;

        TintMaterial(int whiteBase) {
            this.whiteBase = whiteBase;
        }
    }

    public static final int[] COLORS_RGB = new int[] {
        0x2B2A28,
        0x4659A8,
        0x5FAFD3,
        0x2F8F94,
        0x5ABF9A,
        0x5E8E3E,
        0x9FBE45,
        0xE7C957,
        0xD88B36,
        0xC75A32,
        0xB8443E,
        0x7A2734,
        0xDEA0B3,
        0xC96A9D,
        0x9652A8,
        0x6D56B0,
        0x4B367A,
        0x3F3F3C,
        0x70706A,
        0xBFB8A8,
        0xF2EEE2
    };

    // The shared white swatch remains index 20 in existing saves. Only sofas have the extra brown finish.
    public static final int SOFA_BROWN = 21;
    public static final int SOFA_BROWN_RGB = 0x804422;

    // 0..21 are the original solid finishes. The next 22 use the same cushion colors with a dark frame.
    public static final int DARK_SOFA_OFFSET = SOFA_BROWN + 1;
    public static final int LAST_SOFA_FINISH = DARK_SOFA_OFFSET + SOFA_BROWN;
    public static final int DARK_SOFA_FRAME_RGB = 0x37384E;

    public static int sofaFinish(int index) {
        return index >= 0 && index <= LAST_SOFA_FINISH ? index : defaultColorIndex();
    }

    public static int sofaTint(int finish, int layer) {
        // Layer 1 belongs to original inventory sprites. Layer 2 is the upholstered seat cushion.
        if (layer != 0 && layer != 2) return 0xFFFFFFFF;
        boolean dark = finish >= DARK_SOFA_OFFSET;
        if (dark && layer == 0) return 0xFF000000 | compensateForMaterialWhite(DARK_SOFA_FRAME_RGB, TintMaterial.SOFA.whiteBase);
        int cushion = dark ? finish - DARK_SOFA_OFFSET : finish;
        return 0xFF000000 | tintRgbAt(cushion, TintMaterial.SOFA);
    }

    private WoodenChestColorPalette() {
    }

    public static int size() {
        return COLORS_RGB.length;
    }

    public static int defaultColorIndex() {
        return COLORS_RGB.length - 1;
    }

    public static int clampIndex(int index) {
        if (index < 0) {
            return -1;
        }
        if (index >= COLORS_RGB.length) {
            return COLORS_RGB.length - 1;
        }
        return index;
    }

    public static int rgbAt(int index) {
        if (index < 0) {
            return 0xFFFFFF; // default white/uncolored multiplier
        }
        return COLORS_RGB[clampIndex(index)];
    }

    public static int tintRgbAt(int index, TintMaterial material) {
        if (index < 0) {
            return 0xFFFFFF;
        }
        int target = material == TintMaterial.SOFA && index == SOFA_BROWN ? SOFA_BROWN_RGB : rgbAt(index);
        TintMaterial resolved = material == null ? TintMaterial.DIRECT : material;
        if (resolved == TintMaterial.CUSHION && index >= CushionBlock.ORIGINAL) {
            target = CushionStyle.PLAIN.swatches.get(CushionStyle.PLAIN.finish(index) - CushionBlock.ORIGINAL).rgb();
        }
        if (resolved == TintMaterial.STOOL) {
            if (index == com.stardew.craft.item.UpholsteredSeatItem.GREEN) target = 0x40A051;
            if (index == com.stardew.craft.item.UpholsteredSeatItem.TEAL) target = 0x2E95AB;
        }
        if (resolved == TintMaterial.DINER_VINYL) {
            // The two named diner chairs have their own source swatches in TileSheets/furniture.
            if (index == com.stardew.craft.item.UpholsteredSeatItem.RED) target = 0xE21616;
            if (index == com.stardew.craft.item.UpholsteredSeatItem.BLUE) target = 0x4598E0;
        }
        return compensateForMaterialWhite(target, resolved.whiteBase);
    }

    private static int compensateForMaterialWhite(int rgb, int whiteBase) {
        int base = Math.max(1, Math.min(255, whiteBase));
        int r = compensateChannel((rgb >> 16) & 0xFF, base);
        int g = compensateChannel((rgb >> 8) & 0xFF, base);
        int b = compensateChannel(rgb & 0xFF, base);
        return (r << 16) | (g << 8) | b;
    }

    private static int compensateChannel(int channel, int whiteBase) {
        return Math.min(255, Math.round(channel * 255.0F / whiteBase));
    }
}
