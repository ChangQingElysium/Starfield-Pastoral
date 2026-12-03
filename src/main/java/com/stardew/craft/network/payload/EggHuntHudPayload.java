package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import net.minecraft.network.FriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.UUID;

public record EggHuntHudPayload(int seconds, List<Entry> scores) implements CustomPacketPayload {
    public record Entry(UUID player, int eggs) {}
    public static final EggHuntHudPayload HIDDEN = new EggHuntHudPayload(0, List.of());
    public static final Type<EggHuntHudPayload> TYPE = new Type<>(
        new ResourceLocation(StardewCraft.MODID, "egg_hunt_hud"));
    public static final StreamCodec<FriendlyByteBuf, EggHuntHudPayload> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> {
            buf.writeVarInt(payload.seconds());
            buf.writeCollection(payload.scores(), (out, row) -> {
                out.writeUUID(row.player());
                out.writeVarInt(row.eggs());
            });
        },
        buf -> new EggHuntHudPayload(buf.readVarInt(), buf.readList(in -> new Entry(in.readUUID(), in.readVarInt())))
    );

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(EggHuntHudPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> apply(payload));
    }

    @net.minecraftforge.api.distmarker.OnlyIn(net.minecraftforge.api.distmarker.Dist.CLIENT)
    private static void apply(EggHuntHudPayload payload) {
        com.stardew.craft.client.hud.EggHuntHud.update(payload);
    }
}
