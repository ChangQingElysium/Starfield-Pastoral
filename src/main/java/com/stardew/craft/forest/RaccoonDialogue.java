package com.stardew.craft.forest;

import com.stardew.craft.client.gui.common.StardewObjectDialogueScreen;
import com.stardew.craft.server.PlayerScopedState;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class RaccoonDialogue {
    private record Pending(UUID id, Runnable continuation) {}
    private static final Map<UUID, Pending> pending =
            PlayerScopedState.track("RaccoonDialogue.pending", new HashMap<>());

    private RaccoonDialogue() {}

    static void show(ServerPlayer player, String line, Runnable continuation) {
        var id = UUID.randomUUID();
        pending.put(player.getUUID(), new Pending(id, continuation));
        PacketDistributor.sendToPlayer(player, new Open(id, line));
    }

    static void finish(ServerPlayer player, UUID id) {
        var current = pending.get(player.getUUID());
        if (current == null || !current.id.equals(id)) return;
        pending.remove(player.getUUID());
        if (player.isAlive() && player.containerMenu == player.inventoryMenu) current.continuation.run();
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Open.TYPE, Open.CODEC, (packet, ctx) -> ctx.enqueueWork(() -> display(packet)));
        registrar.playToServer(Done.TYPE, Done.CODEC, (packet, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player) finish(player, packet.id());
        }));
    }

    record Open(UUID id, String line) implements CustomPacketPayload {
        static final Type<Open> TYPE = new Type<>(new ResourceLocation("stardewcraft:raccoon_dialogue"));
        static final StreamCodec<FriendlyByteBuf, Open> CODEC = StreamCodec.of((buf, p) -> {
            buf.writeUUID(p.id());
            buf.writeUtf(p.line(), 32);
        }, buf -> new Open(buf.readUUID(), buf.readUtf(32)));
        @Override public Type<Open> type() { return TYPE; }
    }

    private record Done(UUID id) implements CustomPacketPayload {
        static final Type<Done> TYPE = new Type<>(new ResourceLocation("stardewcraft:raccoon_dialogue_done"));
        static final StreamCodec<FriendlyByteBuf, Done> CODEC =
                StreamCodec.of((buf, p) -> buf.writeUUID(p.id()), buf -> new Done(buf.readUUID()));
        @Override public Type<Done> type() { return TYPE; }
    }

    @OnlyIn(Dist.CLIENT)
    private static void display(Open packet) {
        var mc = Minecraft.getInstance();
        if (mc.player != null) mc.setScreen(new StardewObjectDialogueScreen(List.of(RaccoonMenu.line(packet.line())))
                .withAfterClose(() -> PacketDistributor.sendToServer(new Done(packet.id()))));
    }
}
