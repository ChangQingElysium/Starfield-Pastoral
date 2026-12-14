package com.stardew.craft.platform.fabric.menu;

import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.OptionalInt;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

/**
 * Menus whose client copy is built from bytes written at open time, the
 * Fabric form of NeoForge's {@code IMenuTypeExtension.create} and
 * {@code ServerPlayer.openMenu(provider, writer)}.
 */
public final class BufferMenus {
    private BufferMenus() {}

    @FunctionalInterface
    public interface Factory<T extends AbstractContainerMenu> {
        T create(int id, Inventory inventory, RegistryFriendlyByteBuf data);
    }

    public static <T extends AbstractContainerMenu> MenuType<T> create(Factory<T> factory) {
        return new ExtendedScreenHandlerType<>((id, inventory, bytes) -> {
            var buffer = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(bytes), inventory.player.registryAccess());
            try {
                return factory.create(id, inventory, buffer);
            } finally {
                buffer.release();
            }
        }, ByteBufCodecs.BYTE_ARRAY);
    }

    public static OptionalInt open(ServerPlayer player, MenuProvider provider,
                                   Consumer<RegistryFriendlyByteBuf> writer) {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), player.registryAccess());
        byte[] data;
        try {
            writer.accept(buffer);
            data = ByteBufUtil.getBytes(buffer);
        } finally {
            buffer.release();
        }
        return player.openMenu(new Provider(provider, data));
    }

    /** Opening bytes of a provider passed through {@link #open}, or null for an ordinary provider. */
    public static byte[] openingData(MenuProvider provider, ServerPlayer player) {
        return provider instanceof Provider wrapped ? wrapped.getScreenOpeningData(player) : null;
    }

    private record Provider(MenuProvider delegate, byte[] data) implements ExtendedScreenHandlerFactory<byte[]> {
        @Override public Component getDisplayName() { return delegate.getDisplayName(); }
        @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
            return delegate.createMenu(id, inventory, player);
        }
        @Override public byte[] getScreenOpeningData(ServerPlayer player) { return data; }
    }
}
