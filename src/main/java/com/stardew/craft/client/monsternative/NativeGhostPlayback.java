package com.stardew.craft.client.monsternative;

import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;

/** Moving cloth owns local pose; the entity owns hovering height and instantaneous relocation. */
public final class NativeGhostPlayback {
    private static final String[] ATTACK = {"", "windup", "rush", "spit", "recover"};
    private final NativeNpcModel model;
    private final NativeNpcPose pose, capture, previousAction;
    private boolean dying;
    private double previous = Double.NaN, actionStart = Double.NEGATIVE_INFINITY;
    private int sequence = -1;

    public NativeGhostPlayback(NativeNpcModel model) {
        this.model = model;
        pose = new NativeNpcPose(model);
        capture = new NativeNpcPose(model);
        previousAction = new NativeNpcPose(model);
    }

    public NativeNpcPose pose() { return pose; }

    public void sample(double clock, boolean slowed, double hit, double death) {
        sample(clock, slowed, hit, death, 0, 0, 0);
    }

    public void sample(double clock, boolean slowed, double hit, double death, int phase, int actionSequence, double actionTime) {
        if (clock == previous) return;
        if (death > 0) {
            if (!dying) {
                if (Double.isNaN(previous) || phase == 0) live(clock-death, hit-death, phase, actionTime);
                capture.copyFrom(pose);
            }
            pose.reset();
            pose.apply("animation.ghost.death", death);
            pose.blendFrom(capture, 1 - NativeGrubMotion.smooth(death / .1));
        } else {
            if (actionSequence != sequence) {
                previousAction.copyFrom(pose);
                actionStart = sequence < 0 ? clock - .1 : clock;
                sequence = actionSequence;
            }
            live(clock, hit, phase, actionTime);
            pose.blendFrom(previousAction, 1 - NativeGrubMotion.smooth((clock - actionStart) / .075));
        }
        previous = clock;
        dying = death > 0;
    }

    private void live(double clock, double hit, int phase, double actionTime) {
        pose.reset();
        pose.apply("animation.ghost.hover", clock);
        if (phase > 0 && phase < ATTACK.length) pose.apply("animation.ghost." + ATTACK[phase], actionTime);
        if (hit >= 0 && hit < .32) NativeMonsterMotion.addRotationClip(model, pose, "animation.ghost.hit", hit);
    }
}
