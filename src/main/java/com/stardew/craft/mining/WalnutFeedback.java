package com.stardew.craft.mining;

import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.time.StardewTimeManager;
import java.util.Optional;
import java.util.UUID;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

public record WalnutFeedback(int before, int after, int actor, boolean first) implements CustomPacketPayload {
    public static final Type<WalnutFeedback> TYPE = new Type<>(new ResourceLocation("stardewcraft", "walnut_feedback"));
    public static final StreamCodec<io.netty.buffer.ByteBuf, WalnutFeedback> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, WalnutFeedback::before, ByteBufCodecs.VAR_INT, WalnutFeedback::after,
            ByteBufCodecs.INT, WalnutFeedback::actor, ByteBufCodecs.BOOL, WalnutFeedback::first, WalnutFeedback::new);

    @Override public Type<WalnutFeedback> type() { return TYPE; }

    public static void handle(WalnutFeedback notice, IPayloadContext context) {
        context.enqueueWork(() -> com.stardew.craft.client.hud.WalnutHud.show(notice));
    }

    /** The rod and the geode machine already present the reward in their own animations. */
    public static void collect(ServerPlayer player, Optional<UUID> owner, int count, boolean showPickup, boolean notifyCollector) {
        var ledger = owner.map(id -> GoldenWalnutData.get(player.server, id)).orElseGet(() -> GoldenWalnutData.get(player.server));
        int before = ledger.balance();
        ledger.discover(count);
        if (ledger.balance() == before) return;
        var data = PlayerDataManager.getPlayerData(player);
        boolean first = !data.hasMailFlag("lostWalnutFound") && !data.hasMailFlagForTomorrow("lostWalnutFound");
        if (first) data.addMailFlagForTomorrow("lostWalnutFound", StardewTimeManager.get().getAbsoluteDay());
        send(player, owner, before, ledger.balance(), showPickup, first, notifyCollector);
    }

    public static void showBalance(ServerPlayer player, int balance) {
        PacketDistributor.sendToPlayer(player, new WalnutFeedback(balance, balance, -1, false));
    }

    public static void spent(ServerPlayer player, Optional<UUID> owner, int remaining, int cost) {
        send(player, owner, remaining + cost, remaining, false, false, true);
    }

    private static void send(ServerPlayer player, Optional<UUID> owner, int before, int after, boolean pickup, boolean first, boolean notifyCollector) {
        var registry = FarmInstanceRegistry.get(player.server);
        var farm = owner.map(registry::getFarmByInstanceId).orElse(null);
        for (var viewer : player.server.getPlayerList().getPlayers()) {
            if (viewer == player && !notifyCollector) continue;
            if (viewer != player && (farm == null || !viewer.getUUID().equals(farm.getOwnerUUID())
                    && !farm.getMembers().contains(viewer.getUUID()))) continue;
            int actor = pickup && viewer.level() == player.level() ? player.getId() : -1;
            PacketDistributor.sendToPlayer(viewer, new WalnutFeedback(before, after, actor, first));
        }
    }
}
