package com.stardew.craft.gingerisland;

import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.weather.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;

/** Ambient drip in the occupied entrance chamber, VolcanoDungeon.UpdateWhenCurrentLocation. */
public final class VolcanoSpout {
    public static final int FLIGHT_TICKS = 20;
    // The square falls from the opening of the south-facing spout to the thin cooling stone.
    public static final double FALL_DISTANCE = 4.5 - .125;
    private int untilDrop = 120;
    private boolean falling;

    void leave() { falling = false; }

    void tick(ServerLevel level, BlockPos origin) {
        var stone = origin.offset(34, 5, 34);
        double x = stone.getX() + .5, z = stone.getZ() + .4375;
        if (--untilDrop == 0) {
            untilDrop = 100;
            falling = true;
            double y = stone.getY() + 4.5;
            level.sendParticles(ModParticles.VOLCANO_SPOUT_DROP.get(), x, y, z, 1, 0, 0, 0, 0);
            level.playSound(null, x, y, z, ModSounds.CAVEDRIP.get(), SoundSource.BLOCKS, .75f, 1);
        } else if (falling && untilDrop == 100 - FLIGHT_TICKS) {
            falling = false;
            double surface = stone.getY() + 1 / 16.0;
            level.sendParticles(ModParticles.VOLCANO_SPOUT_STEAM.get(), x, surface, z, 4, 0, 0, 0, 0);
            level.playSound(null, x, surface, z, ModSounds.STEAM.get(), SoundSource.BLOCKS, .6f, 1);
        }
    }
}
