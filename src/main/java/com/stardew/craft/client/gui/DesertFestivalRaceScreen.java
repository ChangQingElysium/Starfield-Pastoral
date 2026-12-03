package com.stardew.craft.client.gui;

import com.stardew.craft.client.gui.common.sdv.SdvUi;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.festival.desert.DesertFestivalMap;
import com.stardew.craft.network.payload.DesertFestivalRaceSnapshot;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderHighlightEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.network.payload.DesertFestivalRaceActionPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public class DesertFestivalRaceScreen extends Screen implements DesertFestivalRaceSnapshotScreen, com.stardew.craft.port.PortScreen {
    private DesertFestivalRaceSnapshot snapshot;
    private static boolean viewingRaceMenu;

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        boolean viewing = mc.screen instanceof DesertFestivalRaceSnapshotScreen;
        if (viewingRaceMenu && !viewing && mc.getConnection() != null) {
            PacketDistributor.sendToServer(new DesertFestivalRaceActionPayload("leave", -1, 0, ""));
        }
        viewingRaceMenu = viewing;
    }

    @SubscribeEvent
    public static void hideSpectatorHand(RenderHandEvent event) {
        if (Minecraft.getInstance().screen instanceof DesertFestivalRaceScreen) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void hideSpectatorOutline(RenderHighlightEvent.Block event) {
        if (Minecraft.getInstance().screen instanceof DesertFestivalRaceScreen) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void hidePlayerHud(RenderGuiEvent.Pre event) {
        if (Minecraft.getInstance().screen instanceof DesertFestivalRaceScreen) event.setCanceled(true);
    }

    private double distance = 11;
    private double previousDistance = distance;
    private Vec3 previousFocus;
    private Vec3 focus;

    public DesertFestivalRaceScreen(DesertFestivalRaceSnapshot snapshot) {
        super(Component.translatable("stardewcraft.desert_festival.race.title"));
        this.snapshot = snapshot;
        focus = Vec3.atCenterOf(DesertFestivalMap.tile(44, 39));
        previousFocus = focus;
    }

    @Override
    public void tick() {
        if (minecraft == null || minecraft.level == null || minecraft.player == null
                || !minecraft.player.isAlive() || minecraft.player.distanceToSqr(Vec3.atCenterOf(DesertFestivalMap.tile(44, 39))) > 24 * 24) {
            onClose();
            return;
        }
        net.minecraft.world.phys.AABB group = null;
        for (var entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof EventActorEntity actor && actor.isAlive()
                    && DesertFestivalMap.isRacerModel(actor.getNpcId())) {
                group = group == null ? actor.getBoundingBox() : group.minmax(actor.getBoundingBox());
            }
        }
        previousFocus = focus;
        previousDistance = distance;
        if (group != null) {
            focus = focus.lerp(group.getCenter(), .25);
            // Frame both the lateral spread and the nearest runner on a turn.
            double halfFov = Math.tan(Math.toRadians(minecraft.options.fov().get() * .5));
            double aspect = width / (double) Math.max(1, height);
            double lateral = (group.getXsize() * .5 + 2) / (halfFov * aspect);
            double vertical = (group.getZsize() * .33 + group.getYsize() + 1) / halfFov;
            double fit = Math.max(lateral, vertical) + group.getZsize() * .4;
            distance += (Math.max(10, fit) - distance) * .25;
        }
    }

    public Vec3 cameraPosition(float partialTick) {
        double d = net.minecraft.util.Mth.lerp(partialTick, previousDistance, distance);
        double pitch = Math.toRadians(40);
        return previousFocus.lerp(focus, partialTick).add(0, Math.sin(pitch) * d, Math.cos(pitch) * d);
    }

    @Override
    public void updateSnapshot(DesertFestivalRaceSnapshot next) {
        String previous = snapshot.announceKey();
        snapshot = next;
        if (!next.announceKey().equals(previous)) playAnnouncementSound(next.announceKey());
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void renderBackground(GuiGraphics graphics, int x, int y, float partialTick) {}

    @Override public void render(GuiGraphics graphics, int x, int y, float partialTick) {
        String key = snapshot.announceKey();
        if (!key.isBlank()) {
            Component label = Component.translatable(key.equals("RESULT") ? resultKey()
                    : "stardewcraft.desert_festival.race.announce." + key);
            SdvUi.scrollTitle(graphics, label, width / 2, 8, width - 16);
        }
    }

    private void playAnnouncementSound(String key) {
        if (key.isBlank()) return;
        switch (key) {
            case "Race_Begin" -> DesertFestivalRaceUi.play(ModSounds.BIG_SELECT);
            case "Race_Ready", "Race_Set" -> DesertFestivalRaceUi.play(ModSounds.BUTTON_TAP);
            case "Race_Go" -> DesertFestivalRaceUi.play(ModSounds.WHISTLE);
            case "Race_Finish" -> DesertFestivalRaceUi.play(ModSounds.MACHINE_BELL);
            case "Race_Winner" -> DesertFestivalRaceUi.play(ModSounds.JINGLE1);
            case "RESULT" -> DesertFestivalRaceUi.play(snapshot.activeGuess() >= 0 && snapshot.activeGuess() == snapshot.lastWinner()
                ? ModSounds.REWARD : ModSounds.BIG_DESELECT);
            default -> {
                if (key.startsWith("Racer_")) {
                    DesertFestivalRaceUi.play(ModSounds.COIN);
                }
            }
        }
    }

    private String resultKey() {
        if (snapshot.activeGuess() >= 0 && snapshot.activeGuess() == snapshot.lastWinner()) {
            return "stardewcraft.desert_festival.race.announce.Race_Win";
        }
        if (snapshot.activeGuess() >= 0) {
            return "stardewcraft.desert_festival.race.announce.Race_Lose";
        }
        return "stardewcraft.desert_festival.race.announce.RESULT";
    }

}
