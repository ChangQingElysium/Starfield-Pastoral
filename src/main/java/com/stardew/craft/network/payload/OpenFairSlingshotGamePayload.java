package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.gui.common.StardewConfirmDialogScreen;
import com.stardew.craft.client.gui.common.StardewQuestionDialogSpec;
import io.netty.buffer.ByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

@SuppressWarnings("null")
public record OpenFairSlingshotGamePayload(int phase, int score, int hits, int shots, int reward, int balance)
    implements CustomPacketPayload {
    public static final Type<OpenFairSlingshotGamePayload> TYPE =
        new Type<>(new ResourceLocation(StardewCraft.MODID, "open_fair_slingshot_game"));

    public static final StreamCodec<ByteBuf, OpenFairSlingshotGamePayload> STREAM_CODEC =
        StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpenFairSlingshotGamePayload::phase,
            ByteBufCodecs.VAR_INT, OpenFairSlingshotGamePayload::score,
            ByteBufCodecs.VAR_INT, OpenFairSlingshotGamePayload::hits,
            ByteBufCodecs.VAR_INT, OpenFairSlingshotGamePayload::shots,
            ByteBufCodecs.VAR_INT, OpenFairSlingshotGamePayload::reward,
            ByteBufCodecs.VAR_INT, OpenFairSlingshotGamePayload::balance,
            OpenFairSlingshotGamePayload::new
        );

    public static OpenFairSlingshotGamePayload prompt() {return new OpenFairSlingshotGamePayload(0,0,0,0,0,0);}
    public static OpenFairSlingshotGamePayload enter() {return new OpenFairSlingshotGamePayload(1,0,0,0,0,0);}

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OpenFairSlingshotGamePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> handleClient(payload));
    }

    @net.minecraftforge.api.distmarker.OnlyIn(net.minecraftforge.api.distmarker.Dist.CLIENT)
    private static void handleClient(OpenFairSlingshotGamePayload payload) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        if (payload.phase()==0) {
            StardewQuestionDialogSpec spec = StardewQuestionDialogSpec.of(
                Component.translatable("stardewcraft.fair.slingshot.prompt"),
                List.of(
                    Component.translatable("stardewcraft.fair.slingshot.play"),
                    Component.translatable("stardewcraft.fair.slingshot.leave")
                ),
                index -> {
                    if (index == 0) {
                        PacketDistributor.sendToServer(new FairSlingshotGameActionPayload(
                            FairSlingshotGameActionPayload.ACTION_START
                        ));
                    }
                },
                -1
            );
            mc.setScreen(StardewConfirmDialogScreen.createQuestionDialog(spec));
            return;
        }
        com.stardew.craft.client.festival.FairGalleryInput.setActive(payload.phase()==1);
        if (payload.phase()==2) mc.setScreen(new com.stardew.craft.client.gui.festival.FairSlingshotGameScreen(payload));
    }
}
