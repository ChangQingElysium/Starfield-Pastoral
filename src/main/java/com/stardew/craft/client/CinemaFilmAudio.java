package com.stardew.craft.client;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.sound.StardewMusicManager;
import com.stardew.craft.network.payload.CinemaAudioPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class CinemaFilmAudio {
    private static ResourceLocation track;
    private static final List<SoundInstance> effects = new ArrayList<>();
    private static final Set<ResourceLocation> missing = new HashSet<>();

    private CinemaFilmAudio() {}

    public static void play(CinemaAudioPayload cue) {
        var client = Minecraft.getInstance();
        if (client.level == null) return;
        var sounds = client.getSoundManager();
        var id = cue.sound();
        boolean silence = CinemaAudioPayload.SILENCE.equals(id);
        boolean available = !silence && sounds.getSoundEvent(id) != null;
        if (!silence && !available && missing.add(id)) StardewCraft.LOGGER.warn("Missing cinema sound {}", id);
        if (cue.music()) {
            boolean loop = cue.playback() == CinemaAudioPayload.Playback.LOOPING_MUSIC;
            if (loop && id.equals(track)) return;
            track = id;
            if (available) StardewMusicManager.playForCutscene(SoundEvent.createVariableRangeEvent(id), loop);
            else StardewMusicManager.stopForCutsceneSilence();
        } else if (available) {
            effects.removeIf(effect -> !sounds.isActive(effect));
            var effect = new SimpleSoundInstance(id, SoundSource.BLOCKS, 1, 1, SoundInstance.createUnseededRandom(),
                    false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
            effects.add(effect);
            sounds.play(effect);
        }
    }

    public static void stop() {
        if (track != null) {
            StardewMusicManager.stopForCutsceneSilence();
            StardewMusicManager.releaseCutsceneOverride();
            track = null;
        }
        var sounds = Minecraft.getInstance().getSoundManager();
        effects.forEach(sounds::stop);
        effects.clear();
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        stop();
        missing.clear();
    }
}
