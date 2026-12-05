package com.stardew.craft.client.render;

import com.stardew.craft.item.cosmetic.StardewShirtItem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.FastColor;

/** Utility.GetPrismaticColor uses six 1.5-second intervals for both icons and worn clothing. */
public final class PrismaticClothingColor {
    private static final int[] COLORS = {0xFFFF0000, 0xFFFF7800, 0xFFFFD900, 0xFF00FF00, 0xFF00FFFF, 0xFFEE82EE};
    private static final int INTERVAL_TICKS = 30;

    private PrismaticClothingColor() {}

    public static int shirtLayer(StardewShirtItem shirt, ItemStack stack, int layer) {
        if (shirt.isPrismatic() && layer == 1) return current();
        return shirt.itemLayerColor(stack, layer);
    }

    public static int current() {
        var client = Minecraft.getInstance();
        if (client.level == null) return COLORS[0];
        int tick = Math.floorMod(client.level.getGameTime(), INTERVAL_TICKS * COLORS.length);
        int index = tick / INTERVAL_TICKS;
        float phase = (tick % INTERVAL_TICKS + client.getTimer().getGameTimeDeltaPartialTick(false)) / INTERVAL_TICKS;
        return FastColor.ARGB32.lerp(phase, COLORS[index], COLORS[(index + 1) % COLORS.length]);
    }

    public static int slime(long ticks, float partial, int specialNumber) {
        int interval = INTERVAL_TICKS / 5;
        float time = (Math.floorMod(ticks, interval * COLORS.length) + partial) / interval;
        int index = ((int) time + 348 + specialNumber) % COLORS.length;
        int start = COLORS[index], end = COLORS[(index + 1) % COLORS.length];
        int rgb = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            float from = (start >> shift & 255) / 255f;
            float to = (end >> shift & 255) / 255f;
            rgb |= (int) ((from + time % 1f * (to - from)) * 255f) << shift;
        }
        return rgb;
    }
}
