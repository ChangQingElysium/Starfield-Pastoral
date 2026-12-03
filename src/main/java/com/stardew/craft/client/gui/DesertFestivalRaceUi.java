package com.stardew.craft.client.gui;


import com.stardew.craft.StardewCraft;
import com.stardew.craft.network.payload.DesertFestivalRaceSnapshot;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredHolder;

final class DesertFestivalRaceUi {
    static final ResourceLocation RACERS = new ResourceLocation(
        StardewCraft.MODID, "textures/gui/desert_festival/race/desert_racers.png");
    static final int TEXT = 0xFFFFF1D0;
    static final int DARK_TEXT = 0xFF56160C;
    static final int MUTED = 0xFFBFAF8F;
    static final int PANEL = 0xE0B0713A;
    static final int PANEL_DARK = 0xE05C3417;
    static final int BUTTON = 0xFFE0A756;
    static final int BUTTON_HOVER = 0xFFFFCB6A;
    static final int BUTTON_DISABLED = 0xFF77604A;
    static final int BORDER = 0xFF3B1E0C;
    static final int GOLD = 0xFF9A5A16;

    private DesertFestivalRaceUi() {
    }

    static void drawRacerIcon(GuiGraphics graphics, int racerIndex, int x, int y, int scale) {
        graphics.blit(RACERS, x, y, 16 * scale, 16 * scale, 64, racerIndex * 16, 16, 16, 112, 80);
    }

    static Component racerName(int racerIndex) {
        return Component.translatable("stardewcraft.desert_festival.racer." + racerIndex);
    }

    static boolean raceInProgress(DesertFestivalRaceSnapshot snapshot) {
        return snapshot.raceState().equals("STARTING_LINE")
            || snapshot.raceState().equals("READY")
            || snapshot.raceState().equals("SET")
            || snapshot.raceState().equals("GO")
            || snapshot.raceState().startsWith("ANNOUNCE_WINNER");
    }

    static boolean roomRewardPending(DesertFestivalRaceSnapshot.RoomEntry room) {
        return room.playerPayout() > 0 && !room.playerClaimed();
    }

    static void play(DeferredHolder<SoundEvent, SoundEvent> sound) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound.get(), 1.0F));
    }

    static void playButton() {
        play(ModSounds.BUTTON_PRESS);
    }

    static void playBack() {
        play(ModSounds.BIG_DESELECT);
    }
}
