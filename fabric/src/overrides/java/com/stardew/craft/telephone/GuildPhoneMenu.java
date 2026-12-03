// Upstream-SHA256: 0ff27c257605a89e04673de77f87920b916499a423f816e08bde9f5c29853124
package com.stardew.craft.telephone;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.gui.common.StardewConfirmDialogScreen;
import com.stardew.craft.client.gui.common.StardewQuestionDialogSpec;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import com.stardew.craft.platform.fabric.network.PacketDistributor;
import com.stardew.craft.platform.fabric.network.PayloadRegistrar;

public final class GuildPhoneMenu {
    private GuildPhoneMenu() {}
    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Line.TYPE, Line.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> Client.showLine(msg)));
        registrar.playToClient(Open.TYPE, Open.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> Client.show(msg)));
        registrar.playToServer(Answer.TYPE, Answer.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) GuildTelephone.answer(player, msg.id(), msg.choice());
        }));
    }
    public record Open(UUID id, BlockPos phone, boolean directory, java.util.List<String> choices) implements CustomPacketPayload {
        private static final Type<Open> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "guild_phone"));
        private static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Open::id, BlockPos.STREAM_CODEC, Open::phone, ByteBufCodecs.BOOL, Open::directory,
                ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), Open::choices, Open::new);
        @Override public Type<Open> type() { return TYPE; }
    }
    private record Answer(UUID id, String choice) implements CustomPacketPayload {
        private static final Type<Answer> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "guild_phone_choice"));
        private static final StreamCodec<FriendlyByteBuf, Answer> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Answer::id, ByteBufCodecs.stringUtf8(64), Answer::choice, Answer::new);
        @Override public Type<Answer> type() { return TYPE; }
    }

    static void speak(ServerPlayer player, String npc, Component text, boolean machine) {
        int points = com.stardew.craft.npc.runtime.NpcFriendshipDataManager.get(player.serverLevel())
                .getPointsForNpc(player.getUUID(), npc);
        PacketDistributor.sendToPlayer(player, new Line(npc, text, machine, points));
    }

    private record Line(String speaker, Component text, boolean machine, int points) implements CustomPacketPayload {
        static final Type<Line> TYPE = new Type<>(ResourceLocation.parse("stardewcraft:shop_phone_dialogue"));
        static final StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, Line> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Line::speaker, net.minecraft.network.chat.ComponentSerialization.TRUSTED_STREAM_CODEC,
                Line::text, ByteBufCodecs.BOOL, Line::machine, ByteBufCodecs.VAR_INT, Line::points, Line::new);
        @Override public Type<?> type() { return TYPE; }
    }

    @Environment(EnvType.CLIENT)
    public static void hangUp() { Client.hangUp(); }

    @Environment(EnvType.CLIENT)
    private static final class Client {
        private static void show(Open msg) {
            var mc = Minecraft.getInstance();
            var options = new ArrayList<Component>();
            for (String choice : msg.choices()) options.add(Component.translatable(
                    (msg.directory() ? "entity.stardewcraft.npc." : "stardewcraft.telephone.") + choice));
            options.add(Component.translatable(msg.directory() ? "stardewcraft.minecart.cancel" : "stardewcraft.telephone.hangup"));
            mc.setScreen(StardewConfirmDialogScreen.createQuestionDialog(StardewQuestionDialogSpec.of(
                    Component.translatable(msg.directory() ? "stardewcraft.telephone.select_number" : "stardewcraft.telephone.selectoption"), options, index -> {
                        String choice = index >= 0 && index < msg.choices().size() ? msg.choices().get(index) : "hangup";
                        PacketDistributor.sendToServer(new Answer(msg.id(), choice));
                        activeCall = choice.equals("hangup") ? null : msg.id();
                        if (msg.directory() && activeCall != null) mc.setScreen(new Dialing(msg));
                    }, -1)).withTypedQuestion());
        }


        private static void showLine(Line line) {
            var mc = Minecraft.getInstance();
            if (mc.player == null) return;
            var text = com.stardew.craft.network.payload.OpenNpcDialogueScreenPayload.resolvePlayerDialogueText(
                    line.text().getString(), mc.player.getGameProfile().getName());
            mc.setScreen(new com.stardew.craft.client.gui.common.StardewNpcDialogueScreen(line.speaker(), text,
                    line.points()).withAnsweringMachine(line.machine()));
        }

        private static UUID activeCall;

        @Environment(EnvType.CLIENT)
        public static void hangUp() {
            if (activeCall == null) return;
            PacketDistributor.sendToServer(new Answer(activeCall, "hangup"));
            activeCall = null;
        }

        /** The world stays visible during the original 4.95 seconds of dialing. */
        @Environment(EnvType.CLIENT)
        private static final class Dialing extends Screen {
            private final Open call;
            private final net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension;
            Dialing(Open call) {
                super(Component.translatable("stardewcraft.telephone.select_number"));
                this.call = call;
                dimension = Minecraft.getInstance().level.dimension();
            }
            @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {}
            @Override public boolean isPauseScreen() { return false; }
            @Override public void tick() {
                if (minecraft == null || minecraft.level == null || minecraft.player == null
                        || !minecraft.level.dimension().equals(dimension) || !minecraft.player.isAlive()
                        || !minecraft.player.canInteractWithBlock(call.phone(), 0)
                        || !minecraft.level.getBlockState(call.phone()).is(com.stardew.craft.block.ModBlocks.TELEPHONE.get())) onClose();
            }
            @Override public void onClose() { hangUp(); super.onClose(); }
        }
    }
}
