package com.stardew.craft.npc.runtime;

import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.player.PlayerDisplayName;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;

public record FarmerSocialOverview(List<Row> rows) implements CustomPacketPayload {
    public record Row(UUID id, String name, boolean male, SocialRelationship status, boolean dating) {}
    private static final Type<FarmerSocialOverview> TYPE =
            new Type<>(new ResourceLocation("stardewcraft", "farmer_social"));
    private static List<Row> shown = List.of();
    public static List<Row> shown() { return shown; }
    public static void clear() { shown = List.of(); }
    public Type<FarmerSocialOverview> type() { return TYPE; }

    public static void register(PayloadRegistrar r) {
        r.playToClient(TYPE, StreamCodec.of((b, packet) -> b.writeCollection(packet.rows, (buf, row) -> {
            buf.writeUUID(row.id); buf.writeUtf(row.name); buf.writeBoolean(row.male); buf.writeEnum(row.status); buf.writeBoolean(row.dating);
        }), b -> new FarmerSocialOverview(b.readList(buf -> new Row(buf.readUUID(), buf.readUtf(), buf.readBoolean(), buf.readEnum(SocialRelationship.class), buf.readBoolean())))),
                (packet, ctx) -> ctx.enqueueWork(() -> shown = List.copyOf(packet.rows)));
    }

    public static void send(ServerPlayer player) {
        var friends = NpcFriendshipDataManager.get(player.serverLevel());
        var relations = friends.farmers();
        var own = player.getUUID();
        boolean viewerMarried = friends.marriedPartnerKey(own) != null;
        var publiclyMarried = friends.publiclyMarriedFarmers();
        var ids = new HashSet<>(relations.knownPartners(own));
        var profiles = PlayerDataManager.get().getAllPlayerData();
        for (var entry : profiles.entrySet()) {
            if (entry.getValue().isProfileComplete()) ids.add(entry.getKey());
        }
        var host = player.server.getSingleplayerProfile();
        if (host != null) ids.add(host.getId());
        ids.remove(own);
        var rows = new ArrayList<Row>();
        for (var id : ids) {
            var pair = relations.between(own, id);
            var status = relationship(pair, publiclyMarried.contains(id), viewerMarried, relations.divorced(own, id));
            var profile = profiles.get(id);
            rows.add(new Row(id, PlayerDisplayName.get(player.server, id), profile == null || profile.isMale(), status, pair != null));
        }
        rows.sort(Comparator.comparing(Row::name, String.CASE_INSENSITIVE_ORDER).thenComparing(Row::id));
        PacketDistributor.sendToPlayer(player, new FarmerSocialOverview(rows));
    }

    private static SocialRelationship relationship(FarmerRelationships.Relationship pair, boolean publiclyMarried,
                                                   boolean viewerMarried, boolean divorced) {
        if (pair != null && pair.married()) return SocialRelationship.MARRIED;
        if (pair != null && pair.weddingDay() > 0) return SocialRelationship.ENGAGED;
        if (publiclyMarried) return SocialRelationship.MARRIED_TO_OTHER;
        if (pair != null && !viewerMarried) return SocialRelationship.DATING;
        return divorced ? SocialRelationship.DIVORCED : SocialRelationship.SINGLE;
    }
}
