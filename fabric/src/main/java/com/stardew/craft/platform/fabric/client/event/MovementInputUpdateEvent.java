package com.stardew.craft.platform.fabric.client.event;

import com.stardew.craft.platform.fabric.event.PlayerEvent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.client.player.Input;

public final class MovementInputUpdateEvent extends PlayerEvent {
    private final Input input;
    public MovementInputUpdateEvent(Player player, Input input) {
        super(player);
        this.input = input;
    }
    public Input getInput() { return input; }
}
