package com.stardew.craft.client.gingerisland;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

public final class FluteBlockAudio {
    private static final Map<BlockPos, SoundInstance> voices = new HashMap<>();

    private FluteBlockAudio() {}

    public static void play(BlockPos pos, SoundEvent cue, float pitch) {
        var manager = Minecraft.getInstance().getSoundManager();
        voices.values().removeIf(sound -> !manager.isActive(sound));
        var sound = new SimpleSoundInstance(cue.getLocation(), SoundSource.BLOCKS, .9F, pitch,
                SoundInstance.createUnseededRandom(), false, 0, SoundInstance.Attenuation.LINEAR,
                pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, false);
        var previous = voices.put(pos.immutable(), sound);
        if (previous != null) manager.stop(previous);
        manager.play(sound);
    }
}
