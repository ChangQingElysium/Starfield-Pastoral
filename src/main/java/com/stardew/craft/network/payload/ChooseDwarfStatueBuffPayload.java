package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.mastery.StatueOfDwarfKingBlock;
import io.netty.buffer.ByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;


/**
 * C → S：玩家在矮人王雕像菜单点击其中一个图标。
 * 严格按 SDV ChooseFromIconsMenu.doIconAction:305-311 — 仅当玩家不持有任何
 * dwarfStatue* buff 时才应用 dwarf_statue_<chosen>。
 */
public record ChooseDwarfStatueBuffPayload(int chosenIcon) implements CustomPacketPayload {

    @SuppressWarnings("null")
    public static final Type<ChooseDwarfStatueBuffPayload> TYPE = new Type<>(
        new ResourceLocation(StardewCraft.MODID, "choose_dwarf_statue_buff"));

    public static final StreamCodec<ByteBuf, ChooseDwarfStatueBuffPayload> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT, ChooseDwarfStatueBuffPayload::chosenIcon,
        ChooseDwarfStatueBuffPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ChooseDwarfStatueBuffPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) StatueOfDwarfKingBlock.choose(player, payload.chosenIcon());
        });
    }
}
