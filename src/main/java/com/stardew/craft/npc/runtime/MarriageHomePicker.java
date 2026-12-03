package com.stardew.craft.npc.runtime;

import com.stardew.craft.client.gui.common.StardewConfirmDialogScreen;
import com.stardew.craft.client.gui.common.StardewObjectDialogueScreen;
import com.stardew.craft.client.gui.common.StardewQuestionDialogSpec;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.minecraft.network.chat.ComponentSerialization;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Personal choice sent when a saved marriage needs a replacement residence. */
public final class MarriageHomePicker {
    record Home(UUID farm, Component label) {
        static final StreamCodec<RegistryFriendlyByteBuf, Home> CODEC = StreamCodec.composite(
                com.stardew.craft.port.PortCodecs.UUID, Home::farm, ComponentSerialization.TRUSTED_STREAM_CODEC, Home::label, Home::new);
    }
    record Prompt(String partner, Component message, List<Home> homes) implements CustomPacketPayload {
        static final Type<Prompt> ID = new Type<>(new ResourceLocation("stardewcraft","marriage_home_picker"));
        static final StreamCodec<RegistryFriendlyByteBuf, Prompt> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Prompt::partner, ComponentSerialization.TRUSTED_STREAM_CODEC, Prompt::message,
                Home.CODEC.apply(ByteBufCodecs.list()), Prompt::homes, Prompt::new);
        public Type<Prompt> type() { return ID; }
    }
    record Selection(String partner, UUID farm) implements CustomPacketPayload {
        static final Type<Selection> ID = new Type<>(new ResourceLocation("stardewcraft","marriage_home_selection"));
        static final StreamCodec<io.netty.buffer.ByteBuf, Selection> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Selection::partner, com.stardew.craft.port.PortCodecs.UUID, Selection::farm, Selection::new);
        public Type<Selection> type() { return ID; }
    }

    public static void register(PayloadRegistrar r) {
        r.playToClient(Prompt.ID, Prompt.CODEC, (p,ctx) -> ctx.enqueueWork(() -> Client.pending = p));
        r.playToServer(Selection.ID, Selection.CODEC, (p,ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer resident) select(resident,p);
        }));
    }

    static void select(ServerPlayer resident, Selection selection) {
        MarriageHomeCommand.choose(resident,selection.partner(),selection.farm(),MarriageHomeCommand.Source.PICKER);
    }

    @EventBusSubscriber(modid="stardewcraft",value=Dist.CLIENT)
    public static final class Client {
        private static Prompt pending;
        private static final int PAGE_SIZE = 4;

        @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
            if (pending == null) return;
            var mc = net.minecraft.client.Minecraft.getInstance();
            if (mc.player == null || mc.level == null || mc.screen != null || mc.getOverlay() != null
                    || com.stardew.craft.cutscene.runtime.EventCameraController.isActive()) return;
            var prompt = pending;
            pending = null;
            if (prompt.homes().isEmpty()) mc.setScreen(new StardewObjectDialogueScreen(List.of(prompt.message())));
            else page(prompt,0);
        }

        private static void page(Prompt prompt,int start) {
            int end = Math.min(start + PAGE_SIZE,prompt.homes().size());
            List<Component> labels = new ArrayList<>();
            for (var home : prompt.homes().subList(start,end)) labels.add(home.label());
            int previous = start > 0 ? labels.size() : -1;
            if (previous >= 0) labels.add(Component.translatable("spectatorMenu.previous_page"));
            int next = end < prompt.homes().size() ? labels.size() : -1;
            if (next >= 0) labels.add(Component.translatable("spectatorMenu.next_page"));
            labels.add(Component.translatable("gui.cancel")); // Escape selects the last response.
            net.minecraft.client.Minecraft.getInstance().setScreen(StardewConfirmDialogScreen.createQuestionDialog(
                    StardewQuestionDialogSpec.of(prompt.message(),labels,answer -> {
                        if (answer == previous && previous >= 0) page(prompt,start-PAGE_SIZE);
                        else if (answer == next && next >= 0) page(prompt,end);
                        else if (answer >= 0 && answer < end-start)
                            PacketDistributor.sendToServer(new Selection(prompt.partner(),prompt.homes().get(start+answer).farm()));
                    },-1)));
        }

        @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { pending = null; }
    }
}
