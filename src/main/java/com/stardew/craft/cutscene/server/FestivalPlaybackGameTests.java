package com.stardew.craft.cutscene.server;

import com.mojang.authlib.GameProfile;
import com.stardew.craft.cutscene.data.EventRegistry;
import com.stardew.craft.cutscene.network.FestivalGateStatusPayload;
import com.stardew.craft.cutscene.network.TriggerEventPayload;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import com.stardew.craft.port.net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.players.PlayerList;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

@GameTestHolder("stardewcraft_festival_ready")
@PrefixGameTestTemplate(false)
public final class FestivalPlaybackGameTests {
    private static final String EVENT = "egg_festival_award";

    private static final class Viewer extends FakePlayer {
        long session;
        FestivalGateStatusPayload status;

        Viewer(ServerLevel level, String name) {
            super(level, new GameProfile(UUID.randomUUID(), name));
            connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), this) {
                @Override public void send(Packet<?> packet) {
                    if (ClientboundCustomPayloadPacket.unwrap(packet) instanceof ClientboundCustomPayloadPacket custom) {
                        if (custom.payload() instanceof TriggerEventPayload start) session = start.sessionId();
                        if (custom.payload() instanceof FestivalGateStatusPayload update) status = update;
                    }
                }
            };
        }

        @Override public boolean hasDisconnected() { return false; }

        boolean arrive(int token, String gate) {
            if (!ServerCutsceneTracker.authorizeAction(this, session, EVENT, token, "festival_ready", gate)) return false;
            ServerCutsceneTracker.arriveAtFestivalGate(this, session, EVENT, token, gate);
            return true;
        }

        boolean at(int token, int ready, int total) {
            return status != null && status.session() == session && status.token() == token
                && status.ready() == ready && status.total() == total;
        }
    }

    @GameTest(templateNamespace = "stardewcraft_festival_ready", template = "empty")
    public static void allFestivalScriptsReachTheirNamedGatesInOrder(GameTestHelper h) {
        expectGates(h, "egg_festival_main_event", "startContest");
        expectGates(h, "festival_of_ice_main_event", "startContest");
        expectGates(h, EVENT, "endContest", "festivalEnd");
        expectGates(h, "festival_of_ice_award", "endContest", "festivalEnd");
        expectGates(h, "flower_dance_main_event", "festivalEnd");
        expectGates(h, "moonlight_jellies_main_event", "festivalEnd");
        expectGates(h, "luau_main_event", "festivalEnd");
        for (int reaction = 0; reaction <= 6; reaction++) expectGates(h, "luau_main_event_" + reaction, "festivalEnd");
        h.succeed();
    }

    private static void expectGates(GameTestHelper h, String event, String... gates) {
        var script = EventRegistry.getById(event);
        h.assertTrue(script != null && !script.skippableAtStart(), "Missing or skippable festival scene " + event);
        var actual = new java.util.ArrayList<String>();
        for (var step : script.rawCommands()) {
            String command = step.get("cmd").getAsString();
            if (command.equals("end")) break;
            if (command.equals("wait_for_other_players")) actual.add(step.get("gate").getAsString());
        }
        h.assertTrue(actual.equals(List.of(gates)), event + " gate order " + actual);
    }

    @GameTest(templateNamespace = "stardewcraft_festival_ready", template = "empty")
    @SuppressWarnings("unchecked")
    public static void namedGatesUseOnlyCurrentOnlinePlaybacks(GameTestHelper h) throws Exception {
        var level = h.getLevel();
        var first = new Viewer(level, "GateFirst");
        var second = new Viewer(level, "GateSecond");
        var solo = new Viewer(level, "GateSolo");
        var field = PlayerList.class.getDeclaredField("players");
        field.setAccessible(true);
        var online = (List<ServerPlayer>) field.get(level.getServer().getPlayerList());
        var people = List.of(first, second, solo);
        var commands = EventRegistry.getById(EVENT).rawCommands();
        var tokens = java.util.stream.IntStream.range(0, commands.size())
            .filter(i -> commands.get(i).get("cmd").getAsString().equals("wait_for_other_players")).boxed().toList();
        h.assertTrue(tokens.size() == 2, "Award script lost a gate");
        int result = com.stardew.craft.port.PortJava.getFirst(tokens), end = com.stardew.craft.port.PortJava.getLast(tokens);
        online.addAll(people);
        try {
            h.assertTrue(ServerCutsceneTracker.startFestivalEvent(first, EVENT) && ServerCutsceneTracker.startFestivalEvent(second, EVENT)
                && ServerCutsceneTracker.startEvent(solo, EVENT), "Could not open scenes");
            h.assertTrue(!first.arrive(end, "festivalEnd") && !first.arrive(result, "festivalEnd"), "Out-of-order or wrong gate accepted");
            h.assertTrue(solo.arrive(result, "endContest") && solo.at(result, 1, 1), "Private scene waited for the festival");
            h.assertTrue(first.arrive(result, "endContest") && first.at(result, 1, 2), "First viewer did not wait for the other contestant");
            h.assertTrue(!first.arrive(result, "endContest") && !ServerCutsceneTracker.authorizeCompletion(first, first.session, EVENT),
                "Repeated arrival or early completion accepted");
            h.assertTrue(second.arrive(result, "endContest") && second.at(result, 2, 2) && first.at(result, 2, 2), "First gate did not release both viewers");
            h.assertTrue(first.arrive(end, "festivalEnd") && first.at(end, 1, 2), "Result gate incorrectly released the end gate");

            long oldSession = second.session;
            ServerCutsceneTracker.onDisconnect(second);
            h.assertTrue(ServerCutsceneTracker.startFestivalEvent(second, EVENT) && second.session != oldSession, "Reconnect did not receive a fresh playback");
            h.assertTrue(!ServerCutsceneTracker.authorizeAction(second, oldSession, EVENT, end, "festival_ready", "festivalEnd"), "Old playback reached a new gate");
            h.assertTrue(second.arrive(result, "endContest") && second.at(result, 2, 2), "Replaying viewer waited on someone past its first gate");
            h.assertTrue(first.at(end, 1, 2), "Replaying the first gate advanced the end gate");
            online.remove(second);
            ServerCutsceneTracker.tickProtection(first);
            h.assertTrue(first.at(end, 1, 1) && ServerCutsceneTracker.authorizeCompletion(first, first.session, EVENT),
                "Departed viewer kept the remaining viewer locked");
        } finally {
            people.forEach(ServerCutsceneTracker::clear);
            online.removeAll(people);
        }
        h.succeed();
    }
}
