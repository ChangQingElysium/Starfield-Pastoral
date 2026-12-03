package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/**
 * play_sound: play a sound effect.
 * JSON: {"cmd":"play_sound", "sound":"stardewcraft:some_sound"}
 * Optional: "volume": 1.0, "pitch": 1.0
 */
public class PlaySoundCommand implements EventCommand {
    private final String soundId;
    private final float volume;
    private final float pitch;
    private final int delay;
    private int remaining;

    public PlaySoundCommand(String soundId, float volume, float pitch) {
        this(soundId, volume, pitch, 0);
    }

    public PlaySoundCommand(String soundId, float volume, float pitch, int delay) {
        this.delay = Math.max(0, delay);
        this.soundId = soundId;
        this.volume = volume;
        this.pitch = pitch;
    }

    @Override
    public void start(EventPlayer player) {
        remaining = delay;
        if (remaining == 0) play(player);
    }

    private void play(EventPlayer player) {
        Minecraft mc = Minecraft.getInstance();
        ResourceLocation loc = ResourceLocation.parse(soundId);
        if ("ginger_leo_nine_hearts".equals(player.currentEvent().id()) && "stardewcraft:parrot_squawk".equals(soundId))
            com.stardew.craft.client.gingerisland.LeoMountainFlock.called();
        SoundEvent event = SoundEvent.createVariableRangeEvent(loc);
        mc.getSoundManager().play(SimpleSoundInstance.forUI(event, pitch, volume));
    }

    @Override public void tick(EventPlayer player) {
        if (remaining > 0 && --remaining == 0) play(player);
    }
    @Override public boolean isComplete() { return remaining == 0; }
}
