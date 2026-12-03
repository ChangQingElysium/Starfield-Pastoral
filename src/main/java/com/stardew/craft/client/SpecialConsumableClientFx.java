package com.stardew.craft.client;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.Mth;

public final class SpecialConsumableClientFx {

    private SpecialConsumableClientFx() {}

    public static MutableComponent stardropTypeLabel(String raw) {
        return flowingLabel(raw, 0x8E4CFF, 0xFFD56D, 0.40F, 0.34F);
    }

    public static MutableComponent iridiumMilkTypeLabel(String raw) {
        return flowingLabel(raw, 0x5BBEEA, 0xF4FDFF, 0.44F, 0.30F);
    }

    public static MutableComponent luckyPurpleShortsTypeLabel(String raw) {
        return flowingLabel(raw, 0x9C42FF, 0xFFE28A, 0.48F, 0.34F);
    }

    public static MutableComponent moneyContractTypeLabel(String raw) {
        return flowingLabel(raw, 0xC88522, 0xFFF2A8, 0.38F, 0.32F);
    }

    public static MutableComponent auctionPaddleTypeLabel(String raw) {
        return flowingLabel(raw, 0x8A5528, 0xFFE08A, 0.42F, 0.32F);
    }

    public static MutableComponent goldenPumpkinTypeLabel(String raw) {
        return flowingLabel(raw, 0xD68A18, 0xFFF2A8, 0.36F, 0.32F);
    }

    private static MutableComponent flowingLabel(String raw, int baseRgb, int highlightRgb, float speed, float halfWidth) {
        long ms = System.currentTimeMillis();
        float span = 1.0F + halfWidth * 2.0F;
        float pos = (((ms % 60_000L) / 1000.0F * speed) % span) - halfWidth;
        int length = raw.length();
        MutableComponent out = Component.empty();
        for (int i = 0; i < length; i++) {
            float u = length > 1 ? (float) i / (length - 1) : 0.5F;
            float k = Math.max(0.0F, 1.0F - Math.abs(u - pos) / halfWidth);
            k = k * k * (3.0F - 2.0F * k);
            out.append(Component.literal(String.valueOf(raw.charAt(i)))
                    .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(lerpRgb(baseRgb, highlightRgb, k))).withBold(true)));
        }
        return out;
    }

    private static int lerpRgb(int a, int b, float k) {
        k = Mth.clamp(k, 0.0F, 1.0F);
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int red = Math.round(ar + (br - ar) * k);
        int green = Math.round(ag + (bg - ag) * k);
        int blue = Math.round(ab + (bb - ab) * k);
        return (red << 16) | (green << 8) | blue;
    }
}
