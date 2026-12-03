package com.stardew.craft.horse;

import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

public final class HorseNaming {
    private HorseNaming() {}

    public record Open(int horse) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(new ResourceLocation("stardewcraft:name_stable_horse"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Open> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Open::horse, Open::new);
        @Override public Type<Open> type() { return TYPE; }
        public static void handle(Open msg, IPayloadContext ctx) {
            ctx.enqueueWork(() -> com.stardew.craft.client.gui.HorseNamingScreen.open(msg.horse));
        }
    }

    public record Submit(int horse, String name) implements CustomPacketPayload {
        public static final Type<Submit> TYPE = new Type<>(new ResourceLocation("stardewcraft:submit_stable_horse_name"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Submit> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Submit::horse,
                ByteBufCodecs.stringUtf8(48), Submit::name, Submit::new);
        @Override public Type<Submit> type() { return TYPE; }
        public static void handle(Submit msg, IPayloadContext ctx) {
            ctx.enqueueWork(() -> { if (ctx.player() instanceof ServerPlayer player) StableHorses.name(player,msg.horse,msg.name); });
        }
    }
}
