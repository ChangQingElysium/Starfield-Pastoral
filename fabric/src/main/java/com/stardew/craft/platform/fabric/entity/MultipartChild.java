package com.stardew.craft.platform.fabric.entity;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.world.entity.Entity;

/** A hit target whose position, lifetime and id are owned by its parent. */
public abstract class MultipartChild<T extends Entity> extends Entity implements PartEntity<T> {
    private final T parent;

    protected MultipartChild(T parent) {
        super(parent.getType(), parent.level());
        this.parent = parent;
    }

    @Override public T getParent() {
        return parent;
    }

    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity tracker) {
        throw new UnsupportedOperationException("Multipart children spawn with their parent");
    }
}
