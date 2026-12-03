package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

/** Recipient thanks, whose close advances the non-animation Secret Santa sequence. */
@SuppressWarnings("null")
public record OpenWinterStarRecipientThanksPayload(String npcId, Component itemName) implements CustomPacketPayload {
    public static final Type<OpenWinterStarRecipientThanksPayload> TYPE = new Type<>(
        new ResourceLocation(StardewCraft.MODID, "open_winter_star_recipient_thanks"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenWinterStarRecipientThanksPayload> STREAM_CODEC = StreamCodec.of(
        (buf, value) -> { buf.writeUtf(value.npcId(), 64); ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, value.itemName()); },
        buf -> new OpenWinterStarRecipientThanksPayload(buf.readUtf(64), ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf)));

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(OpenWinterStarRecipientThanksPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> handleClient(payload));
    }

    @net.minecraftforge.api.distmarker.OnlyIn(net.minecraftforge.api.distmarker.Dist.CLIENT)
    private static void handleClient(OpenWinterStarRecipientThanksPayload payload) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) return;
        String text = Component.translatable("stardewcraft.festival.winter_star.recipient_thanks", payload.itemName()).getString();
        com.stardew.craft.client.gui.common.StardewNpcDialogueScreen screen =
            new com.stardew.craft.client.gui.common.StardewNpcDialogueScreen(payload.npcId(), text, 0)
                .withAfterClose(() -> PacketDistributor.sendToServer(new WinterStarRecipientThanksClosedPayload()));
        mc.setScreen(screen);
    }
}
