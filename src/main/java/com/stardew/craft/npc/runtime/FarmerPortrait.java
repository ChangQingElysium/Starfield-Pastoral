package com.stardew.craft.npc.runtime;

import com.stardew.craft.menu.StardewGameMenu;
import com.stardew.craft.network.payload.CosmeticAppearanceSyncPayload;
import com.stardew.craft.player.CosmeticAppearanceSync;
import com.stardew.craft.player.FarmerPortraitSkin;
import com.stardew.craft.player.PlayerDataManager;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import com.stardew.craft.port.net.minecraft.network.RegistryFriendlyByteBuf;
import com.stardew.craft.port.net.minecraft.network.codec.StreamCodec;
import com.stardew.craft.port.net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.port.net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Load only farmers whose portraits scroll into view. Clothing uses the ordinary equipment codec. */
public record FarmerPortrait(FarmerPortraitSkin skin, CosmeticAppearanceSyncPayload clothing) implements CustomPacketPayload {
    private static final Type<FarmerPortrait> TYPE = new Type<>(new ResourceLocation("stardewcraft","farmer_portrait"));
    static final StreamCodec<RegistryFriendlyByteBuf,FarmerPortrait> CODEC = StreamCodec.composite(
            FarmerPortraitSkin.CODEC, FarmerPortrait::skin, CosmeticAppearanceSyncPayload.STREAM_CODEC, FarmerPortrait::clothing, FarmerPortrait::new);
    public Type<FarmerPortrait> type() { return TYPE; }

    public record Request(UUID id) implements CustomPacketPayload {
        private static final Type<Request> TYPE = new Type<>(new ResourceLocation("stardewcraft","request_farmer_portrait"));
        public Type<Request> type() { return TYPE; }
    }

    public static void register(PayloadRegistrar r) {
        r.playToServer(Request.TYPE,com.stardew.craft.port.PortCodecs.UUID.map(Request::new,Request::id),(packet,ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer viewer) send(viewer,packet.id());
        }));
        r.playToClient(TYPE,CODEC,(packet,ctx) -> ctx.enqueueWork(() ->
                com.stardew.craft.client.gui.menu.FarmerSocialPortraits.receive(packet)));
    }

    static void send(ServerPlayer viewer, UUID id) {
        if (!(viewer.containerMenu instanceof StardewGameMenu) || id.equals(viewer.getUUID())) return;
        var profile = PlayerDataManager.get().getData(id);
        if (profile == null || !profile.isProfileComplete()) {
            var host = viewer.server.getSingleplayerProfile();
            var pairs = NpcFriendshipDataManager.get(viewer.serverLevel()).farmers();
            if ((host == null || !id.equals(host.getId())) && pairs.between(viewer.getUUID(),id)==null && !pairs.divorced(viewer.getUUID(),id)) return;
        }
        var online = viewer.server.getPlayerList().getPlayer(id);
        var skin = profile == null ? FarmerPortraitSkin.DEFAULT : profile.portraitSkin();
        if (online != null) skin = FarmerPortraitSkin.from(online);
        else if (skin.texture().isEmpty() && viewer.server.getProfileCache() != null) {
            var cached = viewer.server.getProfileCache().get(id);
            if (cached.isPresent()) skin = FarmerPortraitSkin.from(cached.get(),skin.layers());
        }
        var clothes = profile == null ? new CosmeticAppearanceSyncPayload(id,ItemStack.EMPTY,ItemStack.EMPTY,ItemStack.EMPTY,"")
                : CosmeticAppearanceSync.payload(id,profile);
        PacketDistributor.sendToPlayer(viewer,new FarmerPortrait(skin,clothes));
    }
}
