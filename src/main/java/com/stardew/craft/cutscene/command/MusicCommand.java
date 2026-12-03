package com.stardew.craft.cutscene.command;

import com.stardew.craft.client.sound.StardewMusicManager;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.sound.JukeboxTrackRegistry;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.sound.SamMusic;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.lang.reflect.Field;
import java.util.Locale;

/**
 * music: plays a named music track via StardewMusicManager.
 * JSON: {"cmd":"music", "track":"music_wizard_tower"}
 *
 * The track name maps to a ModSounds constant (case-insensitive, upper-cased).
 * Stops the current background music before playing the specified track.
 */
@OnlyIn(Dist.CLIENT)
public class MusicCommand implements EventCommand {

    private final String trackName;
    private final boolean loop;

    public MusicCommand(String trackName) {
        this(trackName, true);
    }

    public MusicCommand(String trackName, boolean loop) {
        this.trackName = trackName;
        this.loop = loop;
    }

    @Override
    public void start(EventPlayer player) {
        if (SamMusic.isPerformanceCommand(trackName)) {
            var song = SamMusic.forCommand(trackName, player.pastAnswers());
            if (song == SamMusic.PRACTICE && net.minecraft.client.Minecraft.getInstance().options
                    .getSoundSourceVolume(net.minecraft.sounds.SoundSource.MUSIC) <= 0) return;
            StardewMusicManager.playForCutscene(song.sound.get(), loop);
            player.sendServerAction("heard_song", trackName);
            return;
        }
        SoundEvent event = resolveTrack(trackName);
        if (event != null) {
            StardewMusicManager.playForCutscene(event, loop);
            if (JukeboxTrackRegistry.recordsCutsceneTrack(trackName)) player.sendServerAction("heard_song", trackName);
        }
    }

    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }

    private static SoundEvent resolveTrack(String name) {
        // Try to find the field "MUSIC_xxx" in ModSounds
        String fieldName = name.toUpperCase(Locale.ROOT);
        try {
            Field f = ModSounds.class.getDeclaredField(fieldName);
            Object holder = f.get(null);
            if (holder instanceof com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredHolder<?, ?> dh) {
                return (SoundEvent) dh.get();
            }
        } catch (NoSuchFieldException | IllegalAccessException | ClassCastException e) {
            // Try with MUSIC_ prefix
            try {
                Field f = ModSounds.class.getDeclaredField("MUSIC_" + fieldName);
                Object holder = f.get(null);
                if (holder instanceof com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredHolder<?, ?> dh) {
                    return (SoundEvent) dh.get();
                }
            } catch (Exception ignored) {}
        }
        return null;
    }
}
