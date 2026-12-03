package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

import net.minecraft.world.item.ItemStack;

import java.util.UUID;

@SuppressWarnings("null")
public record CosmeticAppearanceSyncPayload(UUID playerId, ItemStack hat, ItemStack shirt, ItemStack pants, String wizardSkin)
        implements CustomPacketPayload {

    public static final Type<CosmeticAppearanceSyncPayload> TYPE =
            new Type<>(new ResourceLocation(StardewCraft.MODID, "cosmetic_appearance_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CosmeticAppearanceSyncPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeUUID(payload.playerId);
                com.stardew.craft.port.PortCodecs.OPTIONAL_ITEM_STACK.encode(buf, payload.hat);
                com.stardew.craft.port.PortCodecs.OPTIONAL_ITEM_STACK.encode(buf, payload.shirt);
                com.stardew.craft.port.PortCodecs.OPTIONAL_ITEM_STACK.encode(buf, payload.pants);
                buf.writeUtf(payload.wizardSkin, 16);
            },
            buf -> new CosmeticAppearanceSyncPayload(buf.readUUID(), com.stardew.craft.port.PortCodecs.OPTIONAL_ITEM_STACK.decode(buf),
                    com.stardew.craft.port.PortCodecs.OPTIONAL_ITEM_STACK.decode(buf), com.stardew.craft.port.PortCodecs.OPTIONAL_ITEM_STACK.decode(buf), buf.readUtf(16))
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
