package com.stardew.craft.client;

import com.stardew.craft.item.WizardBuildingItem;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

/** Flowing category label shared by all six Wizard Tower buildings. */
public final class WizardBuildingItemClientFx {
    private WizardBuildingItemClientFx() {
    }

    public static MutableComponent flowingTypeLabel(String raw, WizardBuildingItem.Kind kind) {
        float width = 0.30F;
        float pos = (((System.currentTimeMillis() % 60_000L) / 1000.0F * 0.36F)
                % (1.0F + width * 2.0F)) - width;
        MutableComponent result = Component.empty();
        for (int i = 0; i < raw.length(); i++) {
            float u = raw.length() > 1 ? (float) i / (raw.length() - 1) : 0.5F;
            float k = Math.max(0.0F, 1.0F - Math.abs(u - pos) / width);
            k = k * k * (3.0F - 2.0F * k);
            result.append(Component.literal(String.valueOf(raw.charAt(i))).withStyle(
                    Style.EMPTY.withColor(TextColor.fromRgb(lerpRgb(
                            kind.nameBaseRgb(), kind.nameHighlightRgb(), k))).withBold(true)));
        }
        return result;
    }

    private static int lerpRgb(int a, int b, float k) {
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * k);
        int g = Math.round(ag + (bg - ag) * k);
        int bl = Math.round(ab + (bb - ab) * k);
        return (r << 16) | (g << 8) | bl;
    }
}
