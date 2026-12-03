package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;
import java.util.UUID;

/**
 * Farmer-to-farmer dance proposal window state (FarmerTeam proposals, PendingProposalDialog).
 * open = true: the asker waits on "Waiting for the other player..." with a Cancel button.
 * open = false: the proposal ended (answered, cancelled or void); close its window on this client.
 */
@SuppressWarnings("null")
public record FlowerDanceProposalPayload(UUID inviteId, boolean open) implements CustomPacketPayload {
    public static final Type<FlowerDanceProposalPayload> TYPE =
        new Type<>(new ResourceLocation(StardewCraft.MODID, "flower_dance_proposal"));

    public static final StreamCodec<FriendlyByteBuf, FlowerDanceProposalPayload> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> {
            buf.writeUUID(payload.inviteId());
            buf.writeBoolean(payload.open());
        },
        buf -> new FlowerDanceProposalPayload(buf.readUUID(), buf.readBoolean())
    );

    /** The proposal whose window this client is showing (asker's wait or answerer's question). */
    private static UUID shownProposal;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(FlowerDanceProposalPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> handleClient(payload));
    }

    @net.minecraftforge.api.distmarker.OnlyIn(net.minecraftforge.api.distmarker.Dist.CLIENT)
    static void markShown(UUID inviteId) {
        shownProposal = inviteId;
    }

    @net.minecraftforge.api.distmarker.OnlyIn(net.minecraftforge.api.distmarker.Dist.CLIENT)
    private static void handleClient(FlowerDanceProposalPayload payload) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        if (!payload.open()) {
            if (payload.inviteId().equals(shownProposal)) {
                shownProposal = null;
                if (mc.screen instanceof com.stardew.craft.client.gui.common.StardewConfirmDialogScreen) {
                    mc.setScreen(null);
                }
            }
            return;
        }
        shownProposal = payload.inviteId();
        mc.setScreen(com.stardew.craft.client.gui.common.StardewConfirmDialogScreen.createQuestionDialog(
            com.stardew.craft.client.gui.common.StardewQuestionDialogSpec.of(
                Component.translatable("message.stardewcraft.festival.flower_dance.proposal_pending"),
                List.of(Component.translatable("gui.cancel")),
                index -> {
                    shownProposal = null;
                    PacketDistributor.sendToServer(new FlowerDanceProposalCancelPayload(payload.inviteId()));
                },
                -1
            )
        ));
    }
}
