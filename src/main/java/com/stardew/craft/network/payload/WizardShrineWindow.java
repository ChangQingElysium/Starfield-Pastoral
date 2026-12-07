package com.stardew.craft.network.payload;

import com.stardew.craft.client.gui.FarmSelectionScreen;
import com.stardew.craft.client.gui.common.StardewConfirmDialogScreen;
import com.stardew.craft.client.gui.common.StardewQuestionDialogSpec;
import com.stardew.craft.world.WizardIllusions;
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

import java.util.List;
import java.util.UUID;

public final class WizardShrineWindow {
    private WizardShrineWindow() {}

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String id) {
        return new CustomPacketPayload.Type<>(new ResourceLocation("stardewcraft", id));
    }

    public record Open(UUID id, boolean paid) implements CustomPacketPayload {
        static final Type<Open> TYPE = WizardShrineWindow.type("wizard_shrine_open");
        static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.of(
                (b,p) -> { b.writeUUID(p.id); b.writeBoolean(p.paid); }, b -> new Open(b.readUUID(), b.readBoolean()));
        public Type<Open> type() { return TYPE; }
    }

    private record Answer(UUID id, boolean yes) implements CustomPacketPayload {
        static final Type<Answer> TYPE = WizardShrineWindow.type("wizard_shrine_answer");
        static final StreamCodec<FriendlyByteBuf, Answer> CODEC = StreamCodec.of(
                (b,p) -> { b.writeUUID(p.id); b.writeBoolean(p.yes); }, b -> new Answer(b.readUUID(), b.readBoolean()));
        public Type<Answer> type() { return TYPE; }
    }

    public record Apply(UUID id, String name, String favorite, boolean male, String skin, int skinTone) implements CustomPacketPayload {
        public Apply(UUID id, String name, String favorite, boolean male, String skin) {
            this(id, name, favorite, male, skin, -1);
        }

        static final Type<Apply> TYPE = WizardShrineWindow.type("wizard_shrine_apply");
        static final StreamCodec<FriendlyByteBuf, Apply> CODEC = StreamCodec.of((b,p) -> {
            b.writeUUID(p.id); b.writeUtf(p.name,48); b.writeUtf(p.favorite,64); b.writeBoolean(p.male); b.writeUtf(p.skin,16); b.writeVarInt(p.skinTone);
        }, b -> new Apply(b.readUUID(), b.readUtf(48), b.readUtf(64), b.readBoolean(), b.readUtf(16), b.isReadable() ? b.readVarInt() : -1));
        public Type<Apply> type() { return TYPE; }
    }

    public record Flash() implements CustomPacketPayload {
        static final Type<Flash> TYPE = WizardShrineWindow.type("wizard_shrine_flash");
        public Type<Flash> type() { return TYPE; }
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Open.TYPE, Open.CODEC, (p,c) -> c.enqueueWork(() -> show(p)));
        registrar.playToClient(Flash.TYPE, StreamCodec.unit(new Flash()), (p,c) -> c.enqueueWork(() ->
                com.stardew.craft.cutscene.runtime.EventScreenFade.flashWhite(8)));
        registrar.playToServer(Answer.TYPE, Answer.CODEC, (p,c) -> c.enqueueWork(() -> {
            if (c.player() instanceof ServerPlayer player) WizardIllusions.answer(player,p.id,p.yes);
        }));
        registrar.playToServer(Apply.TYPE, Apply.CODEC, (p,c) -> c.enqueueWork(() -> {
            if (c.player() instanceof ServerPlayer player) WizardIllusions.finish(player,p);
        }));
    }

    @OnlyIn(Dist.CLIENT)
    private static void show(Open p) {
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (p.paid) {
            mc.setScreen(new com.stardew.craft.client.gui.SdvProfileScreen(p.id));
            return;
        }
        mc.setScreen(StardewConfirmDialogScreen.createQuestionDialog(StardewQuestionDialogSpec.of(
                Component.translatable("stardewcraft.wizard_shrine.question"),
                List.of(Component.translatable("gui.yes"), Component.translatable("gui.no")),
                choice -> PacketDistributor.sendToServer(new Answer(p.id, choice == 0)), -1)).withTypedQuestion());
    }
}
