package com.stardew.craft.platform.fabric.client.event;

import com.mojang.brigadier.CommandDispatcher;
import com.stardew.craft.platform.fabric.event.Event;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

public final class RegisterClientCommandsEvent extends Event {
    private final CommandDispatcher<FabricClientCommandSource> dispatcher;
    public RegisterClientCommandsEvent(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        this.dispatcher = dispatcher;
    }
    public CommandDispatcher<FabricClientCommandSource> getDispatcher() { return dispatcher; }
}
