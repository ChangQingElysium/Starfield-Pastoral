package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.gui.common.StardewConfirmDialogScreen;
import com.stardew.craft.client.gui.common.StardewQuestionDialogSpec;
import com.stardew.craft.world.NightTerrorsShrine;
import com.stardew.craft.world.WitchArea;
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

public final class NightShrineConfirmation {
    private NightShrineConfirmation() {}

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Open.TYPE, Open.CODEC, (payload, context) -> context.enqueueWork(() -> show(payload)));
        registrar.playToClient(Ritual.TYPE, Ritual.CODEC, (payload, context) -> context.enqueueWork(() ->
                com.stardew.craft.client.particle.NightShrineRitual.start(payload.farmer(), payload.effect())));
        registrar.playToServer(Answer.TYPE, Answer.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) NightTerrorsShrine.confirm(player, payload.id(), payload.yes());
        }));
    }

    public record Open(UUID id, boolean enable) implements CustomPacketPayload {
        private static final Type<Open> TYPE = new Type<>(new ResourceLocation(StardewCraft.MODID, "open_night_shrine"));
        private static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.of((buffer, payload) -> {
            buffer.writeUUID(payload.id());
            buffer.writeBoolean(payload.enable());
        }, buffer -> new Open(buffer.readUUID(), buffer.readBoolean()));

        @Override public Type<Open> type() { return TYPE; }
    }

    public enum Effect { NIGHT_OFF, NIGHT_ON, MEMORY, DOVES }

    public static void showRitual(ServerPlayer farmer, Effect effect) {
        var packet = new Ritual(farmer.getUUID(), effect);
        for (var witness : farmer.serverLevel().players()) {
            if (WitchArea.isInHut(witness.blockPosition())) PacketDistributor.sendToPlayer(witness, packet);
        }
    }

    public record Ritual(UUID farmer, Effect effect) implements CustomPacketPayload {
        private static final Type<Ritual> TYPE = new Type<>(new ResourceLocation(StardewCraft.MODID, "witch_shrine_ritual"));
        private static final StreamCodec<FriendlyByteBuf, Ritual> CODEC = StreamCodec.of((buffer, payload) -> {
            buffer.writeUUID(payload.farmer());
            buffer.writeEnum(payload.effect());
        }, buffer -> new Ritual(buffer.readUUID(), buffer.readEnum(Effect.class)));

        @Override public Type<Ritual> type() { return TYPE; }
    }

    private record Answer(UUID id, boolean yes) implements CustomPacketPayload {
        private static final Type<Answer> TYPE = new Type<>(new ResourceLocation(StardewCraft.MODID, "answer_night_shrine"));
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
                Component.literal(Component.translatable(NightTerrorsShrine.TEXT + (payload.enable() ? "enable" : "disable")).getString().replace('^', '\n')),
                List.of(Component.translatable("gui.yes"), Component.translatable("gui.no")),
                answer -> PacketDistributor.sendToServer(new Answer(payload.id(), answer == 0)),
                -1)).withTypedQuestion());
    }
}
