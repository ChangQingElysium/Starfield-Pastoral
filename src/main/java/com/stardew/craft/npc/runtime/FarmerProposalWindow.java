package com.stardew.craft.npc.runtime;

import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.minecraft.network.chat.ComponentSerialization;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class FarmerProposalWindow {
    record Window(UUID token, boolean open, boolean waiting, Component text, boolean incoming) implements CustomPacketPayload {
        static final Type<Window> ID = new Type<>(new ResourceLocation("stardewcraft", "farmer_proposal"));
        public Type<Window> type() { return ID; }
    }

    enum Reply { DECLINE, ACCEPT, BUSY }

    record Answer(UUID token, Reply reply) implements CustomPacketPayload {
        static final Type<Answer> ID = new Type<>(new ResourceLocation("stardewcraft", "farmer_proposal_answer"));
        static final StreamCodec<net.minecraft.network.FriendlyByteBuf, Answer> CODEC = StreamCodec.of((buf, answer) -> {
            buf.writeUUID(answer.token);
            buf.writeBoolean(answer.reply == Reply.ACCEPT);
            if (answer.reply == Reply.BUSY) buf.writeBoolean(true);
        }, buf -> {
            UUID token = buf.readUUID();
            boolean accepted = buf.readBoolean();
            boolean busy = buf.isReadable() && buf.readBoolean();
            return new Answer(token, busy ? Reply.BUSY : accepted ? Reply.ACCEPT : Reply.DECLINE);
        });
        public Type<Answer> type() { return ID; }
    }

    public static void register(PayloadRegistrar r) {
        r.playToClient(Window.ID, StreamCodec.of((b, p) -> {
            b.writeUUID(p.token); b.writeBoolean(p.open); b.writeBoolean(p.waiting);
            ComponentSerialization.TRUSTED_STREAM_CODEC.encode(b, p.text);
            if (p.incoming) b.writeBoolean(true);
        }, b -> new Window(b.readUUID(), b.readBoolean(), b.readBoolean(), ComponentSerialization.TRUSTED_STREAM_CODEC.decode(b),
                b.isReadable() && b.readBoolean())),
                (p, ctx) -> ctx.enqueueWork(() -> Client.show(p)));
        r.playToServer(Answer.ID, Answer.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) FarmerProposalService.answer(player, p.token, p.reply);
        }));
    }

    static void open(ServerPlayer p, UUID token, Component text, boolean waiting) {
        PacketDistributor.sendToPlayer(p, new Window(token, true, waiting, text, false));
    }

    static void invite(ServerPlayer p, UUID token, Component text) {
        PacketDistributor.sendToPlayer(p, new Window(token, true, false, text, true));
    }

    static void close(ServerPlayer p, UUID token) {
        close(p, token, Component.empty());
    }

    static void close(ServerPlayer p, UUID token, Component notice) {
        if (p != null) PacketDistributor.sendToPlayer(p, new Window(token, false, false, notice, false));
    }

    @OnlyIn(Dist.CLIENT)
    @com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
    public static final class Client {
        private static UUID shown;
        private static net.minecraft.client.gui.screens.Screen window;
        private static Window deferred;

        private static boolean inDialogue(net.minecraft.client.gui.screens.Screen screen) {
            return screen instanceof com.stardew.craft.client.gui.common.StardewObjectDialogueScreen
                    || screen instanceof com.stardew.craft.client.gui.common.StardewNpcDialogueScreen
                    || screen instanceof com.stardew.craft.client.gui.common.StardewConfirmDialogScreen;
        }

        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void tick(com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
            if (deferred == null || inDialogue(net.minecraft.client.Minecraft.getInstance().screen)) return;
            var next = deferred;
            deferred = null;
            show(next);
        }

        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void logout(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
            deferred = null;
            shown = null;
            window = null;
        }

        static void show(Window p) {
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (!p.open) {
                if (deferred != null && deferred.token.equals(p.token)) deferred = null;
                if (p.token.equals(shown)) {
                    if (mc.screen == window || mc.screen == null) {
                        if (!p.text.equals(Component.empty()))
                            mc.setScreen(new com.stardew.craft.client.gui.common.StardewObjectDialogueScreen(List.of(p.text)));
                        else if (mc.screen == window) mc.setScreen(null);
                    }
                    shown = null;
                    window = null;
                }
                return;
            }
            if (mc.screen != null && !(p.token.equals(shown) && mc.screen == window)) {
                if (p.incoming && inDialogue(mc.screen) && (deferred == null || deferred.token.equals(p.token))) {
                    deferred = p;
                    return;
                }
                PacketDistributor.sendToServer(new Answer(p.token, Reply.BUSY));
                return;
            }
            shown = p.token;
            List<Component> options = p.waiting ? List.of(Component.translatable("gui.cancel"))
                    : List.of(Component.translatable("gui.yes"), Component.translatable("gui.no"));
            window = com.stardew.craft.client.gui.common.StardewConfirmDialogScreen.createQuestionDialog(
                    com.stardew.craft.client.gui.common.StardewQuestionDialogSpec.of(p.text, options, i -> {
                        if (p.waiting) {
                            window = com.stardew.craft.client.gui.common.StardewObjectDialogueScreen.waitingForServer(
                                    Component.translatable("stardewcraft.family.proposal_canceling"));
                            mc.setScreen(window);
                        }
                        PacketDistributor.sendToServer(new Answer(p.token, !p.waiting && i == 0 ? Reply.ACCEPT : Reply.DECLINE));
                    }, -1));
            mc.setScreen(window);
        }
    }

    private FarmerProposalWindow() {}
}
