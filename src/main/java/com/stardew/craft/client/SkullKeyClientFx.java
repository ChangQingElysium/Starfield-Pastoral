package com.stardew.craft.client;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.Mth;

/** Flowing purple-gold category label for the Skull Key tooltip. */
public final class SkullKeyClientFx {

    private SkullKeyClientFx() {}


    // ─────────────────────── 类型标签流光（紫金）───────────────────────

    /** 紫色家族 — 深紫 → 亮紫罗兰 → 紫金 之间扫光。 */
    private static final int TYPE_BASE_RGB      = 0x6E2FB0; // 深紫
    private static final int TYPE_HIGHLIGHT_RGB = 0xE7B4FF; // 月光紫
    private static final float TYPE_SWEEP_SPEED = 0.45f;
    private static final float TYPE_SWEEP_HALF  = 0.32f;

    /**
     * 给 "特殊物品" 这种短类型标签加流动高光。粗体，紫金主题。
     */
    public static MutableComponent flowingTypeLabel(String raw) {
        long ms = System.currentTimeMillis();
        float t = (ms % 60_000L) / 1000.0f;
        float span = 1.0f + TYPE_SWEEP_HALF * 2.0f;
        float pos = ((t * TYPE_SWEEP_SPEED) % span) - TYPE_SWEEP_HALF;
        int n = raw.length();
        MutableComponent out = Component.empty();
        for (int i = 0; i < n; i++) {
            float u = n > 1 ? (float) i / (n - 1) : 0.5f;
            float dist = Math.abs(u - pos);
            float k = Math.max(0.0f, 1.0f - dist / TYPE_SWEEP_HALF);
            k = k * k * (3.0f - 2.0f * k);
            int rgb = lerpRgb(TYPE_BASE_RGB, TYPE_HIGHLIGHT_RGB, k);
            out.append(Component.literal(String.valueOf(raw.charAt(i)))
                    .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(rgb)).withBold(true)));
        }
        return out;
    }

    private static int lerpRgb(int a, int b, float k) {
        k = Mth.clamp(k, 0.0f, 1.0f);
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * k);
        int g = Math.round(ag + (bg - ag) * k);
        int bl = Math.round(ab + (bb - ab) * k);
        return (r << 16) | (g << 8) | bl;
    }
}
