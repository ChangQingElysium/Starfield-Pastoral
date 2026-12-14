package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;


@SuppressWarnings("null")
public record OpenLewisMenuPayload(boolean canLeaveFarm) implements CustomPacketPayload {
    public static final Type<OpenLewisMenuPayload> TYPE =
        new Type<>(new ResourceLocation(StardewCraft.MODID, "open_lewis_menu"));

    public static final StreamCodec<FriendlyByteBuf, OpenLewisMenuPayload> STREAM_CODEC = StreamCodec.of(
        (buf, payload) -> buf.writeBoolean(payload.canLeaveFarm()),
        buf -> new OpenLewisMenuPayload(buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OpenLewisMenuPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> handleClient(payload.canLeaveFarm()));
    }

    @OnlyIn(Dist.CLIENT)
    private static void handleClient(boolean canLeaveFarm) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        // Choice ids stay fixed on the server; the leave-farm row only shows on a shared farm.
        java.util.List<Component> labels = new java.util.ArrayList<>();
        java.util.List<Integer> choices = new java.util.ArrayList<>();
        String[] keys = {"contract", "auction_create", "auction_join", "auction_cancel", "cancel_farm"};
        for (int i = 0; i < keys.length; i++) {
            labels.add(Component.translatable("stardewcraft.lewis.menu." + keys[i]));
            choices.add(i);
        }
        if (canLeaveFarm) {
            labels.add(Component.translatable("stardewcraft.lewis.menu.leave_farm"));
            choices.add(6);
        }
        labels.add(Component.translatable("stardewcraft.lewis.menu.lost_and_found"));
        choices.add(5);
        labels.add(Component.translatable("stardewcraft.lewis.menu.leave"));
        mc.setScreen(com.stardew.craft.client.gui.common.StardewConfirmDialogScreen.createQuestionDialog(
            com.stardew.craft.client.gui.common.StardewQuestionDialogSpec.of(
                Component.translatable("stardewcraft.lewis.menu.question"),
                labels,
                index -> {
                    if (index >= 0 && index < choices.size()) {
                        PacketDistributor.sendToServer(new LewisCivicActionPayload(choices.get(index)));
                    }
                },
                -1
            )
        ));
    }
}
