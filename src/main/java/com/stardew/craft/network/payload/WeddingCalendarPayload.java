package com.stardew.craft.network.payload;

import com.stardew.craft.client.gui.quest.BillboardScreen;
import com.stardew.craft.npc.runtime.NpcFriendshipDataManager;
import com.stardew.craft.player.PlayerDisplayName;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.client.Minecraft;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.UUID;

/** Public ceremony dates for the open town calendar. */
public record WeddingCalendarPayload(List<Entry> weddings) implements CustomPacketPayload {
    public record Entry(int day, String farmer, String partner) {
        // NPC resource IDs cannot start with @. Keep existing NPC packets and literal farmer names lossless.
        public boolean playerPartner() { return partner.startsWith("@"); }
        public String partnerName() { return playerPartner() ? partner.substring(1) : partner; }

        private static final StreamCodec<RegistryFriendlyByteBuf, Entry> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Entry::day, ByteBufCodecs.STRING_UTF8, Entry::farmer,
                ByteBufCodecs.STRING_UTF8, Entry::partner, Entry::new);
    }

    public static final Type<WeddingCalendarPayload> TYPE = new Type<>(new ResourceLocation("stardewcraft:wedding_calendar"));
    public static final StreamCodec<RegistryFriendlyByteBuf, WeddingCalendarPayload> STREAM_CODEC =
            Entry.CODEC.apply(ByteBufCodecs.list()).map(WeddingCalendarPayload::new, WeddingCalendarPayload::weddings);

    @Override public Type<WeddingCalendarPayload> type() { return TYPE; }

    public static WeddingCalendarPayload forViewer(ServerPlayer viewer) {
        var friends = NpcFriendshipDataManager.get(viewer.serverLevel());
        var today = StardewTimeManager.get().getAbsoluteDay();
        var entries = new ArrayList<Entry>();
        var listed = new HashSet<UUID>();
        var online = viewer.server.getPlayerList();
        for (var farmer : online.getPlayers()) {
            var id = farmer.getUUID();
            if (listed.contains(id)) continue;
            String partner = friends.committedPartner(id);
            var npc = friends.get(id, partner);
            int date;
            if (npc != null) {
                if (npc.isMarried() || npc.isRoommate()) continue;
                date = npc.weddingDay();
            } else {
                var pair = friends.farmers().commitment(id);
                if (pair == null || pair.married()) continue;
                var other = online.getPlayer(pair.other(id));
                if (other == null) continue;
                listed.add(other.getUUID());
                partner = "@" + PlayerDisplayName.get(other);
                date = pair.weddingDay();
            }
            if (date < today) date = today + 1;
            if ((date - 1) / 28 == (today - 1) / 28)
                entries.add(new Entry((date - 1) % 28 + 1, PlayerDisplayName.get(farmer), partner));
        }
        return new WeddingCalendarPayload(List.copyOf(entries));
    }

    public static void handle(WeddingCalendarPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (Minecraft.getInstance().screen instanceof BillboardScreen board)
                board.setWeddings(payload.weddings);
        });
    }
}
