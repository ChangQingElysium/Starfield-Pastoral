package com.stardew.craft.client.gui.menu;

import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.client.WizardPlayerSkins;
import com.stardew.craft.npc.runtime.FarmerPortrait;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import com.stardew.craft.port.PortInventoryScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.player.PlayerModelPart;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderNameTagEvent;
import net.minecraftforge.eventbus.api.Event;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Portraits belong to the open menu. Their actors are never added to a level. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class FarmerSocialPortraits {
    private final Map<UUID, Slot> visibleFarmers = new HashMap<>();

    private static final class Slot {
        final PlayerInfo online;
        FarmerPortrait snapshot;
        RemotePlayer actor;

        Slot(PlayerInfo online) {
            this.online = online;
        }
    }

    public static void receive(FarmerPortrait packet) {
        if (Minecraft.getInstance().screen instanceof StardewGameMenuScreen menu) {
            menu.farmerPortraits.accept(packet);
        }
    }

    private void accept(FarmerPortrait packet) {
        var slot = visibleFarmers.get(packet.clothing().playerId());
        if (slot != null) {
            slot.snapshot = packet;
            slot.actor = null;
        }
    }

    void draw(GuiGraphics graphics, UUID id, int x, int y, int width, int height) {
        var mc = Minecraft.getInstance();
        var connection = mc.getConnection();
        if (mc.level == null || connection == null) return;
        var online = connection.getPlayerInfo(id);
        var slot = visibleFarmers.get(id);
        if (slot == null || slot.online != online) {
            visibleFarmers.put(id, new Slot(online));
            PacketDistributor.sendToServer(new FarmerPortrait.Request(id));
            return;
        }
        if (slot.snapshot == null) return;
        if (slot.actor == null) slot.actor = new PortraitPlayer(mc, slot.snapshot, online);
        var actor = slot.actor;
        graphics.enableScissor(x, y, x + width, y + height);
        try {
            Runnable draw = () -> PortInventoryScreen.renderEntityInInventory(graphics, x + width * .5f, y + height * .5f,
                    height * .46f, new Vector3f(0, actor.getBbHeight() / 2, 0),
                    new Quaternionf().rotationZ((float) Math.PI), new Quaternionf(), actor);
            if (online != null && ClientPlayerDataCache.hasCosmeticAppearance(id)) {
                draw.run();
            } else {
                var clothes = slot.snapshot.clothing();
                ClientPlayerDataCache.renderPortraitEquipment(id, clothes.hat(), clothes.shirt(), clothes.pants(), draw);
            }
        } finally {
            graphics.disableScissor();
        }
    }

    @SubscribeEvent
    public static void hidePortraitName(RenderNameTagEvent event) {
        if (event.getEntity() instanceof PortraitPlayer) event.setResult(Event.Result.DENY);
    }

    static final class PortraitPlayer extends RemotePlayer {
        private final FarmerPortrait snapshot;
        private final PlayerInfo online;
        private final Supplier<PlayerSkin> accountSkin;

        PortraitPlayer(Minecraft mc, FarmerPortrait snapshot, PlayerInfo online) {
            super(mc.level, snapshot.skin().profile(snapshot.clothing().playerId()));
            this.snapshot = snapshot;
            this.online = online;
            accountSkin = online == null ? () -> PlayerSkin.account(mc.getSkinManager(), getGameProfile()) : () -> PlayerSkin.of(online);
            yBodyRot = yBodyRotO = yHeadRot = yHeadRotO = 180;
            xCloakO = xCloak = getX();
            yCloakO = yCloak = getY();
            zCloakO = zCloak = getZ();
        }

        private PlayerSkin appearance() {
            var skin = accountSkin.get();
            return online == null ? WizardPlayerSkins.resolve(snapshot.clothing().wizardSkin(), skin) : skin;
        }

        @Override public ResourceLocation getSkinTextureLocation() { return appearance().texture(); }
        @Override public String getModelName() { return appearance().model().id(); }
        @Override public ResourceLocation getCloakTextureLocation() { return appearance().capeTexture(); }
        @Override public ResourceLocation getElytraTextureLocation() { return appearance().elytraTexture(); }

        @Override public boolean isModelPartShown(PlayerModelPart part) {
            var player = level().getPlayerByUUID(getUUID());
            return player == null ? (snapshot.skin().layers() & part.getMask()) != 0 : player.isModelPartShown(part);
        }

        @Override public boolean isSpectator() { return false; }
    }
}
