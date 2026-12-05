package com.stardew.craft.animal.runtime;

import net.minecraft.nbt.CompoundTag;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.neoforged.neoforge.network.handling.IPayloadContext;

public record LivestockShopPayload(CompoundTag data) implements CustomPacketPayload {
    public static final Type<LivestockShopPayload> TYPE = new Type<>(new ResourceLocation("stardewcraft:livestock_shop"));
    public static final StreamCodec<RegistryFriendlyByteBuf, LivestockShopPayload> CODEC = StreamCodec.of((b,p) -> b.writeNbt(p.data), b -> new LivestockShopPayload(b.readNbt()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    public static void namingReply(net.minecraft.server.level.ServerPlayer player, java.util.UUID request, String error) {
        namingReply(player, request, error, new CompoundTag());
    }

    public static void namingReply(net.minecraft.server.level.ServerPlayer player, java.util.UUID request,
                                   String error, CompoundTag details) {
        var tag = new CompoundTag();
        tag.put("Details", details);
        tag.putString("Kind", "naming_reply");
        tag.putUUID("Request", request);
        tag.putString("Error", error);
        com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player, new LivestockShopPayload(tag));
    }

    public static void handle(LivestockShopPayload payload, IPayloadContext context) { context.enqueueWork(() -> client(payload)); }
    @net.minecraftforge.api.distmarker.OnlyIn(net.minecraftforge.api.distmarker.Dist.CLIENT)
    private static void client(LivestockShopPayload payload) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (payload.data.getString("Kind").equals("naming_reply")) {
            if (mc.screen instanceof com.stardew.craft.client.animal.LivestockNamingScreen screen)
                screen.result(payload.data.getUUID("Request"), payload.data.getString("Error"), payload.data.getCompound("Details"));
        } else if (payload.data.contains("Result")) {
            if (mc.screen instanceof com.stardew.craft.client.animal.LivestockPurchaseScreen screen) screen.result(payload.data);
            else if (mc.screen instanceof com.stardew.craft.client.animal.LivestockShopScreen screen) screen.result(payload.data);
        } else if(payload.data.getString("Kind").equals("query")) {
            net.minecraft.client.gui.screens.Screen current=mc.screen;
            while(current!=null && !(current instanceof com.stardew.craft.client.gui.AnimalQueryScreen)) current=com.stardew.craft.client.gui.SdvFarmMenuScreen.parentOf(current);
            if(current instanceof com.stardew.craft.client.gui.AnimalQueryScreen query && query.getMenu().containerId==payload.data.getInt("Container"))query.metadata(payload.data);
        } else if (payload.data.getString("Kind").equals("birth")) {
            if (mc.screen == null) mc.setScreen(new com.stardew.craft.client.animal.LivestockNamingScreen(payload.data));
            else com.stardew.craft.client.hud.StardewHudMessageManager.showGlobalMessage(
                    com.stardew.craft.client.animal.LivestockNamingScreen.birthNotice(payload.data));
        }
        else if (payload.data.getString("Kind").equals("manage")) {
            net.minecraft.client.gui.screens.Screen parent=null;
            com.stardew.craft.client.animal.LivestockManagementScreen previous=null;
            if(payload.data.hasUUID("ReplyLedgerSession")) {
                if(!(mc.screen instanceof com.stardew.craft.client.gui.BuildingLedgerScreen ledger)
                        || !ledger.acceptsReply(payload.data.getUUID("ReplyLedgerSession")))return;
                parent=ledger;
            } else if(payload.data.hasUUID("ReplyNonce")) {
                net.minecraft.client.gui.screens.Screen current=mc.screen;
                while(current!=null && !(current instanceof com.stardew.craft.client.animal.LivestockManagementScreen))current=com.stardew.craft.client.gui.SdvFarmMenuScreen.parentOf(current);
                if(!(current instanceof com.stardew.craft.client.animal.LivestockManagementScreen management) || !management.acceptsReply(payload.data.getUUID("ReplyNonce")))return;
                if (payload.data.getBoolean("Close")) {
                    management.onClose();
                    return;
                }
                previous=management;parent=management.parentScreen();
            }
            var next=new com.stardew.craft.client.animal.LivestockManagementScreen(payload.data,parent);
            if(previous!=null)next.showReply(previous);
            else next.showInitial();
        }
        else if (payload.data.getString("Kind").equals("incubator")) {
            if (payload.data.getBoolean("Automatic") && (mc.screen != null || mc.level == null
                    || !mc.level.dimension().location().toString().equals(payload.data.getString("Dimension")))) return;
            var naming = new com.stardew.craft.client.animal.LivestockNamingScreen(payload.data);
            if (payload.data.contains("HatchMessage")) {
                var message = net.minecraft.network.chat.Component.translatable(payload.data.getString("HatchMessage"));
                mc.setScreen(new com.stardew.craft.client.gui.common.StardewObjectDialogueScreen(java.util.List.of(message))
                        .withAfterClose(() -> mc.setScreen(naming)));
            } else mc.setScreen(naming);
        }
        else mc.setScreen(new com.stardew.craft.client.animal.LivestockShopScreen(payload.data));
    }
}
