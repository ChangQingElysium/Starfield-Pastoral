package com.stardew.craft.platform.fabric.client.event;

import com.stardew.craft.platform.fabric.event.Event;
import net.minecraft.sounds.Music;

public final class SelectMusicEvent extends Event {
    private Music music;
    public SelectMusicEvent(Music music) { this.music = music; }
    public void overrideMusic(Music value) { music = value; }
    public Music getMusic() { return music; }
}
