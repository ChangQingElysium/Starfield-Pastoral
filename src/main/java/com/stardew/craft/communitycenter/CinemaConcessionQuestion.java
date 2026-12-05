package com.stardew.craft.communitycenter;

import com.stardew.craft.client.gui.common.StardewConfirmDialogScreen;
import com.stardew.craft.client.gui.common.StardewQuestionDialogSpec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.List;
import java.util.UUID;

public record CinemaConcessionQuestion(UUID id) implements CustomPacketPayload {
    private static final Type<CinemaConcessionQuestion> TYPE = new Type<>(ResourceLocation.parse("stardewcraft:cinema_snack_question"));
    @Override public Type<CinemaConcessionQuestion> type() { return TYPE; }

    private record Answer(UUID id, boolean yes) implements CustomPacketPayload {
        private static final Type<Answer> TYPE = new Type<>(ResourceLocation.parse("stardewcraft:cinema_snack_answer"));
        @Override public Type<Answer> type() { return TYPE; }
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(TYPE, UUIDUtil.STREAM_CODEC.map(CinemaConcessionQuestion::new, CinemaConcessionQuestion::id),
                (packet, ctx) -> ctx.enqueueWork(() -> ask(packet.id)));
        registrar.playToServer(Answer.TYPE, StreamCodec.composite(UUIDUtil.STREAM_CODEC, Answer::id,
                ByteBufCodecs.BOOL, Answer::yes, Answer::new), (packet, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) CinemaConcessions.answer(player, packet.id, packet.yes);
                }));
    }

    @OnlyIn(Dist.CLIENT)
    private static void ask(UUID id) {
        net.minecraft.client.Minecraft.getInstance().setScreen(StardewConfirmDialogScreen.createQuestionDialog(
                StardewQuestionDialogSpec.of(Component.translatable("stardewcraft.cinema.snack.question"),
                        List.of(Component.translatable("gui.yes"), Component.translatable("gui.no")),
                        answer -> PacketDistributor.sendToServer(new Answer(id, answer == 0)), -1)));
    }
}
