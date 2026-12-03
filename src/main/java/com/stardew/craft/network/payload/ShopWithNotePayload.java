package com.stardew.craft.network.payload;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import com.stardew.craft.port.net.minecraft.network.codec.ByteBufCodecs;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/** Original afterDialogues flow for an unattended counter. */
public record ShopWithNotePayload(String noteKey, OpenShopScreenPayload shop) implements CustomPacketPayload {
    public static final Type<ShopWithNotePayload> TYPE =
            new Type<>(new ResourceLocation(StardewCraft.MODID, "shop_with_note"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShopWithNotePayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, ShopWithNotePayload::noteKey,
                    OpenShopScreenPayload.STREAM_CODEC, ShopWithNotePayload::shop, ShopWithNotePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ShopWithNotePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> show(payload));
    }

    @OnlyIn(Dist.CLIENT)
    private static void show(ShopWithNotePayload payload) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        var note = new com.stardew.craft.client.gui.common.StardewObjectDialogueScreen(
                List.of(Component.translatable(payload.noteKey())));
        mc.setScreen(note.withAfterClose(() -> mc.setScreen(new com.stardew.craft.client.gui.ShopScreen(payload.shop()))));
    }
}
