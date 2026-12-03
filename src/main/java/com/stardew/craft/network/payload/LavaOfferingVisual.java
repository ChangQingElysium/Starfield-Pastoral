package com.stardew.craft.network.payload;

import com.stardew.craft.client.cutscene.LavaDollScene;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public record LavaOfferingVisual(BlockPos site) implements CustomPacketPayload {
    private static final Type<LavaOfferingVisual> TYPE = new Type<>(ResourceLocation.parse("stardewcraft:lava_doll_offering"));
    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(TYPE, StreamCodec.composite(BlockPos.STREAM_CODEC, LavaOfferingVisual::site, LavaOfferingVisual::new),
                (p,c) -> c.enqueueWork(() -> LavaDollScene.start(p.site)));
    }
    public Type<LavaOfferingVisual> type() { return TYPE; }
}
