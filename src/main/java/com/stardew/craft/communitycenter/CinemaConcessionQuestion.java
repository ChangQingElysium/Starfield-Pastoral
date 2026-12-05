package com.stardew.craft.communitycenter;

import com.stardew.craft.client.gui.common.StardewConfirmDialogScreen;
import com.stardew.craft.client.gui.common.StardewQuestionDialogSpec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.List;
import java.util.UUID;

public record CinemaConcessionQuestion(UUID id) implements CustomPacketPayload {
    private static final Type<CinemaConcessionQuestion> TYPE = new Type<>(new ResourceLocation("stardewcraft:cinema_snack_question"));
    @Override public Type<CinemaConcessionQuestion> type() { return TYPE; }

    private record Answer(UUID id, boolean yes) implements CustomPacketPayload {
        private static final Type<Answer> TYPE = new Type<>(new ResourceLocation("stardewcraft:cinema_snack_answer"));
        @Override public Type<Answer> type() { return TYPE; }
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(TYPE, com.stardew.craft.port.PortCodecs.UUID.map(CinemaConcessionQuestion::new, CinemaConcessionQuestion::id),
                (packet, ctx) -> ctx.enqueueWork(() -> ask(packet.id)));
        registrar.playToServer(Answer.TYPE, StreamCodec.composite(com.stardew.craft.port.PortCodecs.UUID, Answer::id,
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
