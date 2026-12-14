package com.stardew.craft.npc.runtime;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import com.stardew.craft.port.net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** Every Lewis civic choice runs on a dedicated server and its packets encode. */
@GameTestHolder("stardewcraft_farm_debris")
@PrefixGameTestTemplate(false)
public final class LewisMenuServerGameTests {
    @GameTest(template = "ring_utilities")
    public static void everyLewisChoiceRunsOnADedicatedServer(GameTestHelper h) {
        var level = h.getLevel();
        var errors = new ArrayList<String>();
        var player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "LewisVisitor"));
        player.connection = new ServerGamePacketListenerImpl(level.getServer(),
                new Connection(PacketFlow.SERVERBOUND), player) {
            @Override public void send(Packet<?> packet) {
                if (!(ClientboundCustomPayloadPacket.unwrap(packet) instanceof ClientboundCustomPayloadPacket custom)) return;
                try {
                    var buf = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess(),
                            com.stardew.craft.port.net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
                    ClientboundCustomPayloadPacket.GAMEPLAY_STREAM_CODEC.encode(buf, custom);
                } catch (Throwable t) {
                    errors.add("encode " + custom.payload().type().id() + ": " + t);
                }
            }
        };
        try { LewisCivicService.openMenu(player); } catch (Throwable t) { errors.add("menu: " + t); }
        for (int choice = 0; choice <= 6; choice++) {
            try { LewisCivicService.handleMenuChoice(player, choice); }
            catch (Throwable t) {
                var w = new java.io.StringWriter(); t.printStackTrace(new java.io.PrintWriter(w));
                com.stardew.craft.StardewCraft.LOGGER.error("[LewisMenuTest] choice {}\n{}", choice, w);
                errors.add("choice " + choice + ": " + t);
            }
        }
        h.assertTrue(errors.isEmpty(), "Lewis menu failed: " + errors);
        h.succeed();
    }
}
