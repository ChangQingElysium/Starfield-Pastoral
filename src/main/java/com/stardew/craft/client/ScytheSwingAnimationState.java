package com.stardew.craft.client;

import com.stardew.craft.item.tool.ScytheItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.Item;

/** Ten-tick harvest stroke bound to the player, hand slot and implement that started it. */
public final class ScytheSwingAnimationState {
    public static final int TOTAL_TICKS = ScytheItem.SWING_TICKS;

    private static LocalPlayer owner;
    private static Item implement;
    private static int slot;
    private static int started;

    private ScytheSwingAnimationState() {}

    public static void start(LocalPlayer player) {
        owner = player;
        implement = player.getMainHandItem().getItem();
        slot = player.getInventory().selected;
        started = player.tickCount;
    }

    public static void reset() {
        owner = null;
        implement = null;
    }

    public static boolean isActive() {
        return owner != null && Minecraft.getInstance().player == owner && owner.tickCount - started < TOTAL_TICKS
                && owner.getInventory().selected == slot && owner.getMainHandItem().is(implement);
    }

    public static void tick() {
        if (!isActive()) reset();
    }

    public static float getProgress(float partialTick) {
        return isActive() ? (owner.tickCount - started + partialTick) / TOTAL_TICKS : 0;
    }
}
