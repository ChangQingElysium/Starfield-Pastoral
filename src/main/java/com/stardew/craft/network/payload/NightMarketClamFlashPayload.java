package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import io.netty.buffer.ByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

@SuppressWarnings("null")
public record NightMarketClamFlashPayload(int note) implements CustomPacketPayload {
    public static final Type<NightMarketClamFlashPayload> TYPE = new Type<>(
        new ResourceLocation(StardewCraft.MODID, "night_market_clam_flash")
    );
    public static final StreamCodec<ByteBuf, NightMarketClamFlashPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        NightMarketClamFlashPayload::note,
        NightMarketClamFlashPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(NightMarketClamFlashPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> handleClient(payload));
    }

    @net.minecraftforge.api.distmarker.OnlyIn(net.minecraftforge.api.distmarker.Dist.CLIENT)
    private static void handleClient(NightMarketClamFlashPayload payload) {
        com.stardew.craft.client.render.NightMarketMermaidStage.flash(payload.note());
    }
}
