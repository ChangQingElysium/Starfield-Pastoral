package com.stardew.craft.client;

import com.stardew.craft.item.misc.GalaxySoulItem;
import net.minecraft.network.chat.MutableComponent;

public final class GalaxySoulClientFx {
    private GalaxySoulClientFx() {
    }

    public static MutableComponent prismaticTypeLabel(String raw) {
        return GalaxySoulItem.prismaticText(raw, true, 0.58F);
    }

    public static MutableComponent prismaticDescriptionLine(String raw, float phaseOffset) {
        return GalaxySoulItem.prismaticText(raw, false, 0.58F + phaseOffset);
    }
}
