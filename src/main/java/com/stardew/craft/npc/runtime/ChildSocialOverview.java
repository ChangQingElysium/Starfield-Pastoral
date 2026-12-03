package com.stardew.craft.npc.runtime;

import java.util.List;
import java.util.UUID;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Children have stable IDs even when two residents choose the same display name. */
public record ChildSocialOverview(List<Row> rows) implements CustomPacketPayload {
    public record Row(UUID id, String name, int stage, boolean boy, boolean dark, int points) {}
    private static final Type<ChildSocialOverview> TYPE =
            new Type<>(new ResourceLocation("stardewcraft","child_social"));
    private static List<Row> shown = List.of();
    public static List<Row> shown() { return shown; }
    public static void clear() { shown = List.of(); }
    public Type<ChildSocialOverview> type() { return TYPE; }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(TYPE, StreamCodec.of((buf,packet) -> buf.writeCollection(packet.rows, (b,row) -> {
            b.writeUUID(row.id); b.writeUtf(row.name,32); b.writeByte(row.stage);
            b.writeBoolean(row.boy); b.writeBoolean(row.dark); b.writeVarInt(row.points);
        }), buf -> new ChildSocialOverview(buf.readList(b -> new Row(b.readUUID(),b.readUtf(32),
                b.readUnsignedByte(),b.readBoolean(),b.readBoolean(),b.readVarInt())))),
                (packet,ctx) -> ctx.enqueueWork(() -> shown = List.copyOf(packet.rows)));
    }

    public static void send(ServerPlayer player) {
        var family = HouseholdChildren.get(player.server);
        PacketDistributor.sendToPlayer(player,new ChildSocialOverview(family.socialRows(player.server,player.getUUID())));
    }

    static void householdChanged(MinecraftServer server) {
        for (var viewer : server.getPlayerList().getPlayers()) send(viewer);
    }
}
