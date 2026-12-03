package com.stardew.craft.building.runtime;

import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.farm.FarmhouseUpgrades;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;

/** The two contacts in the authored 3.2 second clip share one clock with their sounds. */
public final class RobinHammer {
    private static final String SWING_START = "hammerSwingStart";

    private RobinHammer() {}

    public static boolean isFarmhouse(CompoundTag event) {
        return FarmhouseUpgrades.ROBIN_WORK_CLIP.equals(event.getString("playClip"));
    }

    private static long start(CompoundTag event) {
        return event.getLong(event.contains(SWING_START) ? SWING_START : "start");
    }

    public static double phase(CompoundTag event, double now) {
        return com.stardew.craft.port.PortJava.clamp(now-start(event),0.0,64.0);
    }

    static boolean impact(long tick) { return tick==16 || tick==37; }

    static int pause(RandomSource random) {
        if (random.nextFloat()<.4f) return 6;
        return random.nextFloat()<.25f ? 10+random.nextInt(70) : 20+random.nextInt(60);
    }

    static void strike(ServerLevel level, Entity robin) {
        level.playSound(null,robin.blockPosition(),level.random.nextFloat()<.1f ? ModSounds.CLANK.get() : ModSounds.AXCHOP.get(),
                SoundSource.BLOCKS,.55f,.95f);
    }

    public static void tickFarmhouse(ServerLevel level, StardewNpcEntity robin) {
        var event=robin.getScheduleActivityEvent();
        if (!isFarmhouse(event) || event.contains("exit")) return;
        long now=level.getGameTime();
        long tick=now-start(event);
        if (impact(tick)) strike(level,robin);
        if (tick>=64) {
            var next=event.copy();
            next.putLong(SWING_START,now+pause(level.random));
            robin.setScheduleActivityEvent(next);
        }
    }
}
