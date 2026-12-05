package com.stardew.craft.platform.fabric.resource;

import com.stardew.craft.platform.fabric.event.Event;
import com.stardew.craft.platform.fabric.event.ModBusEvent;
import java.util.function.Consumer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.RepositorySource;

public final class AddPackFindersEvent extends Event implements ModBusEvent {
    private final PackType type;
    private final Consumer<Pack> output;

    public AddPackFindersEvent(PackType type, Consumer<Pack> output) {
        this.type = type;
        this.output = output;
    }

    public PackType getPackType() { return type; }

    public void addRepositorySource(RepositorySource source) {
        source.loadPacks(output);
    }
}
