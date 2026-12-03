package com.stardew.craft.cutscene.network;

import com.google.gson.JsonObject;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.festival.desert.DesertFestivalMakeoverService;
import com.stardew.craft.util.StardewDeterministicRandom;
import io.netty.buffer.ByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public record DesertMakeoverPlaybackPayload(long sessionId, int daySeed) implements CustomPacketPayload {
    public static final Type<DesertMakeoverPlaybackPayload> TYPE =
        new Type<>(new ResourceLocation("stardewcraft:desert_makeover_playback"));
    public static final StreamCodec<ByteBuf, DesertMakeoverPlaybackPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_LONG, DesertMakeoverPlaybackPayload::sessionId,
        ByteBufCodecs.INT, DesertMakeoverPlaybackPayload::daySeed, DesertMakeoverPlaybackPayload::new);

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(DesertMakeoverPlaybackPayload packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            String id = DesertFestivalMakeoverService.EMILY_EVENT;
            var event = EventRegistry.getById(id);
            if (event == null || !EventPlayer.get().start(
                    event.withCommands(selectCommands(event.rawCommands(), packet.daySeed)), packet.sessionId, List.of())) {
                PacketDistributor.sendToServer(new AbortCutscenePayload(id, packet.sessionId));
            }
        });
    }

    /** GetMakeoverEvent draws one pose, shuffles the nine reactions, then plays the first three. */
    static List<JsonObject> selectCommands(List<JsonObject> script, int seed) {
        var random = StardewDeterministicRandom.fromSystemSeed(seed);
        int pose = random.nextInt(3);
        List<Integer> order = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5, 6, 7, 8));
        for (int n = order.size(); n > 1; n--) Collections.swap(order, n - 1, random.nextInt(n));
        List<JsonObject> result = new ArrayList<>();
        for (var command : script) {
            if (command.has("makeover_reactions")) {
                var variants = command.getAsJsonArray("makeover_reactions");
                for (int index : order.subList(0, 3)) {
                    for (var entry : variants.get(index).getAsJsonArray()) result.add(entry.getAsJsonObject());
                }
            } else if (!command.has("makeover_pose") || command.get("makeover_pose").getAsInt() == pose) {
                result.add(command);
            }
        }
        return result;
    }
}
