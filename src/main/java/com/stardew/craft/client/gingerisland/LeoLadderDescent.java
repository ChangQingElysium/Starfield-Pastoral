package com.stardew.craft.client.gingerisland;

import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.sounds.SoundSource;

/** IslandHut event 1039573 has sixteen four-tick contacts before Leo steps off the ladder. */
public final class LeoLadderDescent implements EventCommand {
    private EventActorEntity leo;
    private double top;
    private int elapsed;

    @Override public void start(EventPlayer player) {
        leo = (EventActorEntity) player.getActor("leo");
        elapsed = 0;
        if (leo != null) {
            top = leo.getY();
            leo.setCustomAnimation("hut_ladder_descent", false);
        }
    }

    @Override public void tick(EventPlayer player) {
        if (leo == null || elapsed >= 64) return;
        if (elapsed % 4 == 0)
            leo.level().playLocalSound(leo.getX(),leo.getY(),leo.getZ(),ModSounds.COWBOY_FOOTSTEP.get(),SoundSource.NEUTRAL,.65F,1,false);
        elapsed++;
        leo.setPos(leo.getX(), top + (48 - top) * elapsed / 64, leo.getZ());
        if (elapsed == 64) leo.clearCustomAnimation();
    }

    public static void pose(NativeNpcPose pose, double ticks) {
        // Opposite hand and foot take weight on alternating rungs. Ease the hands down to idle on landing.
        double weight = com.stardew.craft.port.PortJava.clamp(Math.min((ticks + 1) / 4, (64 - ticks) / 5), 0, 1);
        double reach = Math.cos(ticks * Math.PI / 8);
        pose.addRotation("body", 5 * weight, 0, 2 * reach * weight);
        pose.addRotation("head", -9 * weight, 0, 0);
        limbPose(pose, "arm_left", "forearm_left", "leg_left", "shin_left", reach, 7, weight);
        limbPose(pose, "arm_right", "forearm_right", "leg_right", "shin_right", -reach, -7, weight);
    }

    private static void limbPose(NativeNpcPose pose, String arm, String elbow,
                                 String thigh, String knee, double lift, double spread, double weight) {
        pose.blendRotation(arm, 88 + 27 * lift, 0, spread, weight);
        pose.blendRotation(elbow, 27 - 9 * lift, 0, 0, weight);
        pose.blendRotation(thigh, 26 - 18 * lift, 0, 0, weight);
        pose.blendRotation(knee, -31 + 15 * lift, 0, 0, weight);
    }

    @Override public boolean isComplete() { return leo == null || elapsed >= 64; }
}
