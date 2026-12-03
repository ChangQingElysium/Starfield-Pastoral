package com.stardew.craft.specialorder;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record QiGemFeedback(int before, int after) implements CustomPacketPayload {
    public static final Type<QiGemFeedback> TYPE = new Type<>(ResourceLocation.parse("stardewcraft:qi_gem_feedback"));
    public static final StreamCodec<ByteBuf, QiGemFeedback> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, QiGemFeedback::before, ByteBufCodecs.VAR_INT, QiGemFeedback::after, QiGemFeedback::new);

    @Override public Type<QiGemFeedback> type() { return TYPE; }

    public static void handle(QiGemFeedback update, IPayloadContext context) {
        context.enqueueWork(() -> com.stardew.craft.client.hud.QiGemDisplay.changed(update.before, update.after));
    }
}
