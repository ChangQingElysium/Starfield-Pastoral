package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.festival.FlowerDanceService;
import net.minecraft.network.FriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/** The asker withdraws a farmer-to-farmer dance proposal from the waiting window. */
@SuppressWarnings("null")
public record FlowerDanceProposalCancelPayload(UUID inviteId) implements CustomPacketPayload {
    public static final Type<FlowerDanceProposalCancelPayload> TYPE =
        new Type<>(new ResourceLocation(StardewCraft.MODID, "flower_dance_proposal_cancel"));

    public static final StreamCodec<FriendlyByteBuf, FlowerDanceProposalCancelPayload> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> buf.writeUUID(payload.inviteId()),
        buf -> new FlowerDanceProposalCancelPayload(buf.readUUID())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(FlowerDanceProposalCancelPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                FlowerDanceService.cancelPlayerDanceProposal(player, payload.inviteId());
            }
        });
    }
}
