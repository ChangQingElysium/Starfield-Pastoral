package com.stardew.craft.forest;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.gui.common.StardewConfirmDialogScreen;
import com.stardew.craft.client.gui.common.StardewQuestionDialogSpec;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class RaccoonStumpConfirmation {
    private RaccoonStumpConfirmation() {}

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(RaccoonStumpViewPayload.TYPE, RaccoonStumpViewPayload.CODEC, RaccoonStumpViewPayload::handle);
        registrar.playToClient(Open.TYPE, Open.CODEC, (payload, context) -> context.enqueueWork(() -> show(payload)));
        registrar.playToServer(Answer.TYPE, Answer.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) RaccoonStump.answer(player, payload.id(), payload.yes());
        }));
    }

    public record Open(UUID id) implements CustomPacketPayload {
        private static final Type<Open> TYPE = new Type<>(new ResourceLocation(StardewCraft.MODID, "open_raccoon_stump"));
        private static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.of((buffer, payload) -> {
            buffer.writeUUID(payload.id());
        }, buffer -> new Open(buffer.readUUID()));

        @Override public Type<Open> type() { return TYPE; }
    }

    private record Answer(UUID id, boolean yes) implements CustomPacketPayload {
        private static final Type<Answer> TYPE = new Type<>(new ResourceLocation(StardewCraft.MODID, "answer_raccoon_stump"));
        private static final StreamCodec<FriendlyByteBuf, Answer> CODEC = StreamCodec.of((buffer, payload) -> {
            buffer.writeUUID(payload.id());
            buffer.writeBoolean(payload.yes());
        }, buffer -> new Answer(buffer.readUUID(), buffer.readBoolean()));

        @Override public Type<Answer> type() { return TYPE; }
    }

    @OnlyIn(Dist.CLIENT)
    private static void show(Open payload) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;
        minecraft.setScreen(StardewConfirmDialogScreen.createQuestionDialog(StardewQuestionDialogSpec.of(
                Component.translatable("stardewcraft.raccoon.question"),
                List.of(Component.translatable("gui.yes"), Component.translatable("gui.no")),
                answer -> PacketDistributor.sendToServer(new Answer(payload.id(), answer == 0)),
                -1)).withTypedQuestion());
    }
}
