package com.stardew.craft.npc.runtime;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.data.KrobusCove;
import com.stardew.craft.cutscene.network.MarkEventSeenPayload;
import com.stardew.craft.cutscene.network.TriggerEventPayload;
import com.stardew.craft.cutscene.server.EventSeenData;
import com.stardew.craft.cutscene.server.ServerCutsceneTracker;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.weather.WeatherManager;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundChunkBatchFinishedPacket;
import net.minecraft.network.protocol.game.ClientboundForgetLevelChunkPacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("stardewcraft_married_household")
@PrefixGameTestTemplate(false)
public final class KrobusCoveGameTests {
    @GameTest(templateNamespace="stardewcraft_married_household", template="empty", timeoutTicks=600)
    public static void krobusCovePrivateBeachPlayback(GameTestHelper h) {
        var level = h.getLevel().getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        var clock = StardewTimeManager.get();
        int time = clock.getCurrentTime();
        var weather = WeatherManager.getCurrentWeather(level);
        var viewer = beachViewer(level, "CoveRoommate");
        var neighbor = beachViewer(level, "CoveNeighbor");
        var friends = NpcFriendshipDataManager.get(level);
        var seen = EventSeenData.get(level);
        var event = EventRegistry.getById("7771191");
        h.assertTrue(event != null && event.id().equals(KrobusCove.EVENT) && !event.skippable(),
                "Register the original event ID as a non-skippable beach scene");
        h.assertTrue(!viewer.player().getChunkTrackingView().contains(KrobusCove.VIEW)
                && !neighbor.player().getChunkTrackingView().contains(KrobusCove.VIEW), "The pier starts outside both views");
        var friendship = friends.getOrCreate(viewer.player().getUUID(), "krobus");
        friendship.addPoints(3499, 3749);
        int today = clock.getAbsoluteDay();
        h.assertTrue(friends.engage(viewer.player().getUUID(), "krobus", today)
                && friends.finishWedding(viewer.player().getUUID(), today), "The viewer is Krobus's roommate");
        h.onEachTick(() -> {
            ServerCutsceneTracker.tickProtection(viewer.player());
            viewer.player().connection.chunkSender.sendNextChunks(viewer.player());
            neighbor.player().connection.chunkSender.sendNextChunks(neighbor.player());
        });
        h.startSequence().thenExecute(() -> {
            WeatherManager.setWeather(level, "Sun");
            clock.setCurrentTime(1200);
            h.assertFalse(viewer.enter(), "3499 points cannot start the event");
            friendship.addPoints(1, 3749);
            clock.setCurrentTime(1190);
            h.assertFalse(viewer.enter(), "19:50 is outside the event");
            clock.setCurrentTime(1510);
            h.assertFalse(viewer.enter(), "25:10 is outside the event");
            clock.setCurrentTime(1200);
            WeatherManager.setWeather(level, "Rain");
            h.assertFalse(viewer.enter(), "Rain blocks the event");
            WeatherManager.setWeather(level, "Snow");
            h.assertFalse(neighbor.enter(), "Viewing is personal");
            h.assertTrue(viewer.enter(), "At 20:00 dry snow satisfies the original sunny condition");
            h.assertTrue(viewer.player().isSpectator() && viewer.player().position().distanceToSqr(viewer.arrival()) < .001,
                    "Playback keeps the viewer at the beach entrance");
        }).thenWaitUntil(() -> {
            h.assertTrue(viewer.hasPierPacket(), "Only the viewer receives the distant pier and water chunk, tracked="
                    +viewer.player().getChunkTrackingView().contains(KrobusCove.VIEW)+", ready="
                    +(level.getChunkSource().chunkMap.getChunkToSend(KrobusCove.VIEW.toLong()) != null)+", pending="
                    +viewer.player().connection.chunkSender.isPending(KrobusCove.VIEW.toLong())+", packets="+viewer.packets().size());
        }).thenExecute(() -> {
            h.assertFalse(neighbor.hasPierPacket(), "Neighbor does not receive the private projection");
            h.assertTrue(level.getBlockState(KrobusCove.PIER).is(Blocks.STRIPPED_SPRUCE_LOG)
                    && level.getFluidState(KrobusCove.WATER).isSource(), "The actual packaged pier and water are present");
            var first = viewer.started();
            h.assertTrue(ServerCutsceneTracker.abortSession(viewer.player(), first.sessionId(), KrobusCove.EVENT)
                    && !seen.hasSeen(viewer.player().getUUID(), "7771191"), "An interrupted viewing is not persisted");
            clock.setCurrentTime(1500);
            WeatherManager.setWeather(level, "Sun");
            h.assertTrue(viewer.enter(), "25:00 is included, including after an interrupted attempt");
            var retry = viewer.started();
            MarkEventSeenPayload.handle(new MarkEventSeenPayload(KrobusCove.EVENT, retry.sessionId()),
                    MarriageRecoveryGameTests.context(viewer.player()));
            var saved = EventSeenData.load(seen.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            h.assertTrue(saved.hasSeen(viewer.player().getUUID(), "7771191")
                    && !saved.hasSeen(neighbor.player().getUUID(), KrobusCove.EVENT), "Legacy ID and per-viewer progress survive reload");
            h.assertFalse(viewer.enter(), "Finished event cannot replay");
            h.assertTrue(!viewer.player().isSpectator() && viewer.player().position().distanceToSqr(viewer.arrival()) < .001,
                    "Completion restores the arrival position and game mode");
        }).thenWaitUntil(() -> {
            h.assertTrue(viewer.packets().stream().anyMatch(packet -> packet instanceof ClientboundForgetLevelChunkPacket forget
                    && forget.pos().equals(KrobusCove.VIEW)), "Remote chunks are released after playback");
        }).thenExecute(() -> {
            for (var visitor : List.of(viewer, neighbor))
                level.removePlayerImmediately(visitor.player(), Entity.RemovalReason.DISCARDED);
            friends.clearPlayer(viewer.player().getUUID());
            seen.clearSeen(viewer.player().getUUID(), KrobusCove.EVENT);
            clock.setCurrentTime(time);
            WeatherManager.setWeather(level, weather);
            StardewCraft.LOGGER.info("[KROBUS-COVE] Passed weather, time and friendship gates, private actual chunks, abort, completion and reload");
        }).thenSucceed();
    }

    private static Viewer beachViewer(ServerLevel level, String name) {
        var packets = new ArrayList<Packet<?>>();
        var profile = new com.mojang.authlib.GameProfile(UUID.randomUUID(), name);
        var player = new ServerPlayer(level.getServer(), level, profile, net.minecraft.server.level.ClientInformation.createDefault());
        player.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(level.getServer(),
                new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), player,
                net.minecraft.server.network.CommonListenerCookie.createInitial(profile, false)) {
            @Override public void send(Packet<?> packet) {
                if (packet instanceof ClientboundBundlePacket bundle) bundle.subPackets().forEach(packets::add);
                else packets.add(packet);
                if (packet instanceof ClientboundChunkBatchFinishedPacket) chunkSender.onChunkBatchReceivedByClient(64);
            }
        };
        var arrival = new Vec3(66.5, 60, 92.5);
        player.setPos(arrival);
        level.addNewPlayer(player);
        return new Viewer(player, arrival, packets);
    }

    private record Viewer(ServerPlayer player, Vec3 arrival, List<Packet<?>> packets) {
        boolean hasPierPacket() {
            return packets.stream().anyMatch(packet -> packet instanceof ClientboundLevelChunkWithLightPacket chunk
                    && chunk.getX() == KrobusCove.VIEW.x && chunk.getZ() == KrobusCove.VIEW.z);
        }

        boolean enter() { return ServerCutsceneTracker.requestEnterAreaEvent(player, KrobusCove.EVENT); }

        TriggerEventPayload started() {
            for (var packet : packets.reversed()) {
                if (packet instanceof ClientboundCustomPayloadPacket msg && msg.payload() instanceof TriggerEventPayload start
                        && start.eventId().equals(KrobusCove.EVENT)) return start;
            }
            throw new AssertionError("Missing cove start packet");
        }
    }
}
