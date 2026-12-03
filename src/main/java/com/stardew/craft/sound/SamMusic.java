package com.stardew.craft.sound;

import net.minecraft.sounds.SoundEvent;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredHolder;

import java.util.Collection;

/** Original cue IDs shared by the music command, the farmer's listening history and the jukebox. */
public enum SamMusic {
    PRACTICE("sampractice", ModSounds.MUSIC_SAM_PRACTICE),
    POP("poppy", ModSounds.MUSIC_SAM_POPPY),
    ROCK("heavy", ModSounds.MUSIC_SAM_HEAVY),
    ELECTRONIC("shimmeringbastion", ModSounds.MUSIC_SAM_TECHNO),
    COUNTRY("honkytonky", ModSounds.MUSIC_SAM_HONKYTONK);

    public final String cue;
    public final DeferredHolder<SoundEvent, SoundEvent> sound;

    SamMusic(String cue, DeferredHolder<SoundEvent, SoundEvent> sound) {
        this.cue = cue;
        this.sound = sound;
    }

    public static boolean isPerformanceCommand(String track) {
        return "MUSIC_SAM_PRACTICE".equals(track) || "samBand".equals(track);
    }

    public static SamMusic forCommand(String track, Collection<String> answers) {
        if ("MUSIC_SAM_PRACTICE".equals(track)) return PRACTICE;
        if (!"samBand".equals(track)) throw new IllegalArgumentException("Unknown Sam music command " + track);
        // Event.PlayMusic prioritizes electronic over country over rock if older data contains multiple answers.
        if (answers.contains("78")) return ELECTRONIC;
        if (answers.contains("79")) return COUNTRY;
        if (answers.contains("77")) return ROCK;
        return POP;
    }
}
