package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.render.CutsceneTextAboveHeadRenderer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record NpcSpeechBubblePayload(int entityId, Component text, int duration) implements CustomPacketPayload {
    public static final Type<NpcSpeechBubblePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "npc_speech_bubble"));
    public static final StreamCodec<RegistryFriendlyByteBuf, NpcSpeechBubblePayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, NpcSpeechBubblePayload::entityId,
                    ComponentSerialization.TRUSTED_STREAM_CODEC, NpcSpeechBubblePayload::text,
                    ByteBufCodecs.VAR_INT, NpcSpeechBubblePayload::duration, NpcSpeechBubblePayload::new);

    @Override public Type<NpcSpeechBubblePayload> type() { return TYPE; }

    public static void handle(NpcSpeechBubblePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> CutsceneTextAboveHeadRenderer.showTimed(
                payload.entityId(), payload.text(), payload.duration(), 0));
    }
}
