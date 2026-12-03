package com.stardew.craft.specialorder;

import io.netty.buffer.ByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

public record QiGemFeedback(int before, int after) implements CustomPacketPayload {
    public static final Type<QiGemFeedback> TYPE = new Type<>(new ResourceLocation("stardewcraft:qi_gem_feedback"));
    public static final StreamCodec<ByteBuf, QiGemFeedback> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, QiGemFeedback::before, ByteBufCodecs.VAR_INT, QiGemFeedback::after, QiGemFeedback::new);

    @Override public Type<QiGemFeedback> type() { return TYPE; }

    public static void handle(QiGemFeedback update, IPayloadContext context) {
        context.enqueueWork(() -> com.stardew.craft.client.hud.QiGemDisplay.changed(update.before, update.after));
    }
}
