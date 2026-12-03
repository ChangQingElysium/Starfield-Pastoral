package com.stardew.craft.client;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.Mth;

public final class DwarvishTranslationGuideClientFx {

    private static final int TYPE_BASE_RGB = 0x8B5A2B;
    private static final int TYPE_HIGHLIGHT_RGB = 0xE4B77A;
    private static final float TYPE_SWEEP_SPEED = 0.36F;
    private static final float TYPE_SWEEP_HALF = 0.28F;

    private DwarvishTranslationGuideClientFx() {
    }

    public static MutableComponent flowingTypeLabel(String raw) {
        long ms = System.currentTimeMillis();
        float t = (ms % 60_000L) / 1000.0F;
        float span = 1.0F + TYPE_SWEEP_HALF * 2.0F;
        float pos = ((t * TYPE_SWEEP_SPEED) % span) - TYPE_SWEEP_HALF;
        int n = raw.length();
        MutableComponent out = Component.empty();
        for (int i = 0; i < n; i++) {
            float u = n > 1 ? (float) i / (n - 1) : 0.5F;
            float dist = Math.abs(u - pos);
            float k = Math.max(0.0F, 1.0F - dist / TYPE_SWEEP_HALF);
            k = k * k * (3.0F - 2.0F * k);
            int rgb = lerpRgb(TYPE_BASE_RGB, TYPE_HIGHLIGHT_RGB, k);
            out.append(Component.literal(String.valueOf(raw.charAt(i)))
                .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(rgb)).withBold(true)));
        }
        return out;
    }

    private static int lerpRgb(int a, int b, float k) {
        k = Mth.clamp(k, 0.0F, 1.0F);
        int ar = (a >> 16) & 0xFF;
        int ag = (a >> 8) & 0xFF;
        int ab = a & 0xFF;
        int br = (b >> 16) & 0xFF;
        int bg = (b >> 8) & 0xFF;
        int bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * k);
        int g = Math.round(ag + (bg - ag) * k);
        int bl = Math.round(ab + (bb - ab) * k);
        return (r << 16) | (g << 8) | bl;
    }
}