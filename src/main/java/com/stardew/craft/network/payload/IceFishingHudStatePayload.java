package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import io.netty.buffer.ByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

@SuppressWarnings("null")
public record IceFishingHudStatePayload(boolean active, int remainingMs, int fishCaught, java.util.List<Standing> standings)
    implements CustomPacketPayload {
    public record Standing(String name, int fish) {
        static final StreamCodec<ByteBuf, Standing> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Standing::name, ByteBufCodecs.VAR_INT, Standing::fish, Standing::new);
    }

    public static final Type<IceFishingHudStatePayload> TYPE =
        new Type<>(new ResourceLocation(StardewCraft.MODID, "ice_fishing_hud_state"));

    public static final StreamCodec<ByteBuf, IceFishingHudStatePayload> STREAM_CODEC =
        StreamCodec.composite(
            ByteBufCodecs.BOOL,
            IceFishingHudStatePayload::active,
            ByteBufCodecs.VAR_INT,
            IceFishingHudStatePayload::remainingMs,
            ByteBufCodecs.VAR_INT,
            IceFishingHudStatePayload::fishCaught,
            Standing.CODEC.apply(ByteBufCodecs.list()), IceFishingHudStatePayload::standings,
            IceFishingHudStatePayload::new
        );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(IceFishingHudStatePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> handleClient(payload));
    }

    @net.minecraftforge.api.distmarker.OnlyIn(net.minecraftforge.api.distmarker.Dist.CLIENT)
    private static void handleClient(IceFishingHudStatePayload payload) {
        com.stardew.craft.client.hud.StardewTimeHud.setIceFishingHudState(
            payload.active(),
            payload.remainingMs(),
            payload.fishCaught(), payload.standings()
        );
    }
}
