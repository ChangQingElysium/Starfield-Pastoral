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
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.util.TriState;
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
            Runnable draw = () -> InventoryScreen.renderEntityInInventory(graphics, x + width * .5f, y + height * .5f,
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
        if (event.getEntity() instanceof PortraitPlayer) event.setCanRender(TriState.FALSE);
    }

    static final class PortraitPlayer extends RemotePlayer {
        private final FarmerPortrait snapshot;
        private final PlayerInfo online;
        private final Supplier<PlayerSkin> accountSkin;

        PortraitPlayer(Minecraft mc, FarmerPortrait snapshot, PlayerInfo online) {
            super(mc.level, snapshot.skin().profile(snapshot.clothing().playerId()));
            this.snapshot = snapshot;
            this.online = online;
            if (online != null) accountSkin = online::getSkin;
            else if (snapshot.skin().texture().isEmpty()) accountSkin = () -> DefaultPlayerSkin.get(getUUID());
            else accountSkin = mc.getSkinManager().lookupInsecure(getGameProfile());
            yBodyRot = yBodyRotO = yHeadRot = yHeadRotO = 180;
            xCloakO = xCloak = getX();
            yCloakO = yCloak = getY();
            zCloakO = zCloak = getZ();
        }

        @Override public PlayerSkin getSkin() {
            var skin = accountSkin.get();
            return online == null ? WizardPlayerSkins.resolve(snapshot.clothing().wizardSkin(), skin) : skin;
        }

        @Override public boolean isModelPartShown(PlayerModelPart part) {
            var player = level().getPlayerByUUID(getUUID());
            return player == null ? (snapshot.skin().layers() & part.getMask()) != 0 : player.isModelPartShown(part);
        }

        @Override public boolean isSpectator() { return false; }
    }
}
