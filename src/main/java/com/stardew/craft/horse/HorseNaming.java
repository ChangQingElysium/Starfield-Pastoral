package com.stardew.craft.horse;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class HorseNaming {
    private HorseNaming() {}

    public record Open(int horse) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(ResourceLocation.parse("stardewcraft:name_stable_horse"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Open> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Open::horse, Open::new);
        @Override public Type<Open> type() { return TYPE; }
        public static void handle(Open msg, IPayloadContext ctx) {
            ctx.enqueueWork(() -> com.stardew.craft.client.gui.HorseNamingScreen.open(msg.horse));
        }
    }

    public record Submit(int horse, String name) implements CustomPacketPayload {
        public static final Type<Submit> TYPE = new Type<>(ResourceLocation.parse("stardewcraft:submit_stable_horse_name"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Submit> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Submit::horse,
                ByteBufCodecs.stringUtf8(48), Submit::name, Submit::new);
        @Override public Type<Submit> type() { return TYPE; }
        public static void handle(Submit msg, IPayloadContext ctx) {
            ctx.enqueueWork(() -> { if (ctx.player() instanceof ServerPlayer player) StableHorses.name(player,msg.horse,msg.name); });
        }
    }
}
