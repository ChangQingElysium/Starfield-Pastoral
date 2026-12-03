package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import net.minecraft.world.item.ItemStack;

import java.util.UUID;

@SuppressWarnings("null")
public record CosmeticAppearanceSyncPayload(UUID playerId, ItemStack hat, ItemStack shirt, ItemStack pants, String wizardSkin)
        implements CustomPacketPayload {

    public static final Type<CosmeticAppearanceSyncPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "cosmetic_appearance_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CosmeticAppearanceSyncPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeUUID(payload.playerId);
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, payload.hat);
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, payload.shirt);
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, payload.pants);
                buf.writeUtf(payload.wizardSkin, 16);
            },
            buf -> new CosmeticAppearanceSyncPayload(buf.readUUID(), ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                    ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), ItemStack.OPTIONAL_STREAM_CODEC.decode(buf), buf.readUtf(16))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CosmeticAppearanceSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            com.stardew.craft.client.ClientPlayerDataCache.setCosmeticAppearance(payload.playerId, payload.hat, payload.shirt, payload.pants);
            com.stardew.craft.client.WizardPlayerSkins.set(payload.playerId, payload.wizardSkin);
        });
    }
}
