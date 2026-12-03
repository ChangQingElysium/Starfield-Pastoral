package com.stardew.craft.client.gingerisland;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;

/** Hold walking input during the shaft jump while allowing normal vertical physics. */
public final class VolcanoShortcutInput extends Input {
    private final Input previous;
    private final int expires;

    private VolcanoShortcutInput(LocalPlayer player,int ticks) {
        previous = player.input;
        expires = player.tickCount + ticks;
    }

    public static void setLocked(boolean locked) {
        setLocked(locked,40);
    }

    static void setLocked(boolean locked,int ticks) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        if (player.input instanceof VolcanoShortcutInput descent) {
            if (!locked) player.input = descent.previous;
        } else if (locked) {
            player.input = new VolcanoShortcutInput(player,ticks);
        }
    }

    @Override
    public void tick(boolean slow, float multiplier) {
        var player = Minecraft.getInstance().player;
        if (player != null && player.input == this && player.tickCount >= expires) {
            player.input = previous;
            previous.tick(slow, multiplier);
        }
    }
}
