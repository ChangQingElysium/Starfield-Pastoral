package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record OpenSleepConfirmScreenPayload(int currentMinute, boolean tent) implements CustomPacketPayload {
    @SuppressWarnings("null")
    public static final Type<OpenSleepConfirmScreenPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "open_sleep_confirm_screen"));

    public OpenSleepConfirmScreenPayload(int currentMinute) { this(currentMinute, false); }

    public static final Type<OpenSleepConfirmScreenPayload> TENT_TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "open_tent_sleep_confirm"));
    public static final StreamCodec<FriendlyByteBuf, OpenSleepConfirmScreenPayload> TENT_CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeVarInt(payload.currentMinute()),
            buf -> new OpenSleepConfirmScreenPayload(buf.readVarInt(), true));

    @SuppressWarnings("null")
    public static final StreamCodec<FriendlyByteBuf, OpenSleepConfirmScreenPayload> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> buf.writeVarInt(payload.currentMinute()),
        buf -> new OpenSleepConfirmScreenPayload(buf.readVarInt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return tent ? TENT_TYPE : TYPE;
    }

    public static void handle(OpenSleepConfirmScreenPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> handleClient(payload));
    }

    @net.neoforged.api.distmarker.OnlyIn(net.neoforged.api.distmarker.Dist.CLIENT)
    private static void handleClient(OpenSleepConfirmScreenPayload payload) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        mc.setScreen(com.stardew.craft.client.gui.common.StardewConfirmDialogScreen.createSleepConfirm(payload.currentMinute(), payload.tent()));
    }
}
