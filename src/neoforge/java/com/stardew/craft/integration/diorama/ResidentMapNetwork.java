package com.stardew.craft.integration.diorama;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.npc.runtime.ResidentMapService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Both play channels are optional, including on servers without Diorama. */
@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD)
@SuppressWarnings("removal")
public final class ResidentMapNetwork {
    private static final Map<ServerPlayer, Integer> LAST_REQUESTS = new WeakHashMap<>();

    private ResidentMapNetwork() {}

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToServer(Request.TYPE, StreamCodec.unit(new Request()), (payload, context) -> {
            if (!(context.player() instanceof ServerPlayer player)
                    || !NetworkRegistry.hasChannel(player.connection, Positions.TYPE.id())) return;
            int now = player.server.getTickCount();
            Integer lastRequest = LAST_REQUESTS.get(player);
            // Allow some variance in transit time without accepting a request every tick.
            if (lastRequest != null && now - lastRequest < ResidentMapService.UPDATE_TICKS / 2) return;
            LAST_REQUESTS.put(player, now);
            context.reply(new Positions(ResidentMapService.pinsFor(player)));
        });
        registrar.playToClient(Positions.TYPE, Positions.CODEC, (payload, context) -> {
            var client = Minecraft.getInstance();
            if (client.player == context.player() && client.level != null) {
                ClientPositions.level = client.level;
                ClientPositions.pins = payload.pins();
            }
        });
    }

    record Request() implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "request_resident_map"));

        @Override
        public Type<Request> type() {
            return TYPE;
        }
    }

    record Positions(List<ResidentMapService.Pin> pins) implements CustomPacketPayload {
        static final Type<Positions> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "resident_map"));
        private static final StreamCodec<RegistryFriendlyByteBuf, ResidentMapService.Pin> PIN_CODEC =
                StreamCodec.of((buffer, pin) -> {
                    buffer.writeUtf(pin.npcId(), 128);
                    buffer.writeResourceLocation(pin.dimension());
                    buffer.writeDouble(pin.position().x);
                    buffer.writeDouble(pin.position().y);
                    buffer.writeDouble(pin.position().z);
                    buffer.writeBoolean(pin.atEntrance());
                }, buffer -> new ResidentMapService.Pin(
                        buffer.readUtf(128), buffer.readResourceLocation(),
                        new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble()), buffer.readBoolean()));
        static final StreamCodec<RegistryFriendlyByteBuf, Positions> CODEC = StreamCodec.composite(
                PIN_CODEC.apply(ByteBufCodecs.list(ResidentMapService.MAX_PINS)), Positions::pins, Positions::new);

        @Override
        public Type<Positions> type() {
            return TYPE;
        }
    }

    static final class ClientPositions {
        static ClientLevel level;
        static List<ResidentMapService.Pin> pins = List.of();

        static void clear() {
            level = null;
            pins = List.of();
        }
    }
}
