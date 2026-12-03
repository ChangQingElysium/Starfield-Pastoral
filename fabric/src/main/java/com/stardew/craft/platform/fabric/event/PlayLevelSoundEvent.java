package com.stardew.craft.platform.fabric.event;

import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public abstract class PlayLevelSoundEvent extends Event {
    public static final class AtPosition extends PlayLevelSoundEvent {
        private final Level level;
        private final Vec3 position;
        private final Holder<SoundEvent> sound;
        private final SoundSource source;
        private final float volume;
        private final float pitch;
        public AtPosition(Level level, Vec3 position, Holder<SoundEvent> sound, SoundSource source,
                float volume, float pitch) {
            this.level = level;
            this.position = position;
            this.sound = sound;
            this.source = source;
            this.volume = volume;
            this.pitch = pitch;
        }
        public Level getLevel() { return level; }
        public Vec3 getPosition() { return position; }
        public Holder<SoundEvent> getSound() { return sound; }
        public SoundSource getSource() { return source; }
        public float getOriginalVolume() { return volume; }
        public float getOriginalPitch() { return pitch; }
    }
}
