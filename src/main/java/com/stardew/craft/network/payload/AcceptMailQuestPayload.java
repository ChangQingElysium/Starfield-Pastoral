package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.quest.QuestManager;
import io.netty.buffer.ByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

public record AcceptMailQuestPayload(String mailId) implements CustomPacketPayload {
    public static final Type<AcceptMailQuestPayload> TYPE =
            new Type<>(new ResourceLocation(StardewCraft.MODID, "accept_mail_quest"));
    public static final StreamCodec<ByteBuf, AcceptMailQuestPayload> STREAM_CODEC =
            ByteBufCodecs.STRING_UTF8.map(AcceptMailQuestPayload::new, AcceptMailQuestPayload::mailId);

    @Override
    public Type<AcceptMailQuestPayload> type() { return TYPE; }

    public static void handle(AcceptMailQuestPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                QuestManager.of(player).acceptOpenQuestLetter(payload.mailId(), player);
            }
        });
    }
}
