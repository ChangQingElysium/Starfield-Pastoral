package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.item.cosmetic.EmilyClothingGift;
import io.netty.buffer.ByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

public record EmilyOutfitWindow(long session, int remaining) implements CustomPacketPayload {
    public static final Type<EmilyOutfitWindow> TYPE = new Type<>(new ResourceLocation(StardewCraft.MODID, "emily_outfit_window"));
    public static final StreamCodec<ByteBuf, EmilyOutfitWindow> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, EmilyOutfitWindow::session, ByteBufCodecs.VAR_INT, EmilyOutfitWindow::remaining, EmilyOutfitWindow::new);
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void handle(EmilyOutfitWindow packet, IPayloadContext ctx) {
        ctx.enqueueWork(() -> com.stardew.craft.cutscene.command.EmilyOutfitCommand.update(packet));
    }

    public record Collect(long session, int piece) implements CustomPacketPayload {
        public static final Type<Collect> TYPE = new Type<>(new ResourceLocation(StardewCraft.MODID, "collect_emily_outfit"));
        public static final StreamCodec<ByteBuf, Collect> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Collect::session, ByteBufCodecs.VAR_INT, Collect::piece, Collect::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
        public static void handle(Collect packet, IPayloadContext ctx) {
            ctx.enqueueWork(() -> EmilyClothingGift.collect((ServerPlayer) ctx.player(), packet.session, packet.piece));
        }
    }
}
