package com.stardew.craft.animal.runtime;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Select a catalog entry before choosing housing. An empty entry cancels the current selection. */
public record LivestockSelectionPayload(UUID nonce, String entry) implements CustomPacketPayload {
    public static final Type<LivestockSelectionPayload> TYPE =
            new Type<>(ResourceLocation.parse("stardewcraft:livestock_selection"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LivestockSelectionPayload> CODEC = StreamCodec.of(
            (b, p) -> { b.writeUUID(p.nonce); b.writeUtf(p.entry, 256); },
            b -> new LivestockSelectionPayload(b.readUUID(), b.readUtf(256)));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(LivestockSelectionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) LivestockShop.select(player, payload);
        });
    }
}
