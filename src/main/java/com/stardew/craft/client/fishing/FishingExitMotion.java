package com.stardew.craft.client.fishing;

import com.stardew.craft.fishing.FishingCastPose;
import com.stardew.craft.fishing.FishingPresentationPhase;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The release of line tension and the deliberate empty-hook retrieve share a landing. */
final class FishingExitMotion {
    private static final double KNOB_CONTACT = .28;
    private static final double SNAP = .135;
    private final FishingHandView.Frame ready;

    FishingExitMotion(FishingHandView.Frame ready) {
        this.ready = ready;
    }

    static boolean owns(FishingPresentationPhase phase) {
        return phase == FishingPresentationPhase.FAIL || phase == FishingPresentationPhase.RETRIEVE;
    }

    static String clip(FishingPresentationClient.State state) {
        return (state.phase == FishingPresentationPhase.FAIL ? "failed_retrieve" : "cancel_retrieve") + state.profile;
    }

    static double liftTime(FishingPresentationClient.State state) {
        return state.phase == FishingPresentationPhase.FAIL ? .56 : .33;
    }

    static double arrival(FishingPresentationClient.State state) {
        return FishingRigAssets.clips.get(clip(state)).length() - .64;
    }

    FishingHandView.Frame rod(FishingPresentationClient.State state, double t) {
        var entry = state.exitEntry == null ? ready : state.exitEntry;
        if (state.phase == FishingPresentationPhase.FAIL) {
            var snap = offset(entry, .95f, 2.7f, 2.8f, 17, -3, -4);
            var brake = offset(ready, -.85f, -1.10f, -1.2f, -9, 3, 3);
            var lift = offset(ready, .15f, 1.8f, .6f, 8, 0, -1);
            if (t < SNAP) return blend(entry, snap, t / SNAP);
            if (t < .40) return blend(snap, brake, (t - SNAP) / (.40 - SNAP));
            if (t < .79) return blend(brake, lift, (t - .40) / .39);
            return blend(lift, ready, (t - .79) / (arrival(state) - .56));
        }
        var brace = offset(ready, -1.8f, .40f, -1.75f, -5, 6, 3);
        var lift = offset(ready, -.65f, 2.3f, .25f, 11, 3, -3);
        double home = arrival(state);
        if (t < KNOB_CONTACT) return blend(entry, brace, t / KNOB_CONTACT);
        if (t < .65) return blend(brace, lift, (t - KNOB_CONTACT) / (.65 - KNOB_CONTACT));
        return blend(lift, ready, (t - .65) / (home - .36));
    }

    private static FishingHandView.Frame offset(FishingHandView.Frame from, float x, float y, float z,
                                               float pitch, float yaw, float roll) {
        return new FishingHandView.Frame(new Vector3f(from.grip()).add(x, y, z),
                new Vector3f(from.elbow()).add(.65f * x, .48f * y, .57f * z),
                new Quaternionf().rotationY(yaw * Mth.DEG_TO_RAD)
                        .rotateX(pitch * Mth.DEG_TO_RAD).rotateZ(roll * Mth.DEG_TO_RAD).mul(from.rod()));
    }

    private static FishingHandView.Frame blend(FishingHandView.Frame from, FishingHandView.Frame to, double progress) {
        float weight = ease(progress);
        return new FishingHandView.Frame(new Vector3f(from.grip()).lerp(to.grip(), weight),
                new Vector3f(from.elbow()).lerp(to.elbow(), weight),
                new Quaternionf(from.rod()).slerp(to.rod(), weight));
    }

    static float recoil(double t) {
        return ease(t / SNAP) - 1.23f * ease((t - SNAP) / .27) + .23f * ease((t - .41) / .22);
    }

    static float support(FishingPresentationClient.State state, double t) {
        if (state.phase == FishingPresentationPhase.FAIL) return state.entrySupport * (1 - ease((t - .10) / .38));
        return Mth.lerp(ease(t / KNOB_CONTACT), state.entrySupport, 1)
                * (1 - ease((t - arrival(state)) / .37));
    }

    static double turns(FishingPresentationClient.State state, double t) {
        if (state.phase == FishingPresentationPhase.FAIL) return 0;
        double duration = arrival(state) - KNOB_CONTACT;
        double q = Mth.clamp((t - KNOB_CONTACT) / duration, 0, 1);
        // Ease the start and stop while keeping the middle of the stroke at a steady speed.
        double ramp = .16;
        double up = Math.min(q, ramp), down = Math.max(0, q - 1 + ramp);
        double travel = up * up / (2 * ramp) + Math.max(0, q - ramp) - down * down / (2 * ramp);
        return duration * .93 * travel;
    }

    static float stow(FishingPresentationClient.State state, double t) {
        return ease((t - arrival(state)) / .46);
    }

    static Vec3 tackle(FishingPresentationClient.State state, Vec3 hanging, Vec3 rest, double t) {
        double lift = liftTime(state), home = arrival(state);
        var target = hanging.lerp(rest, stow(state, t));
        if (t >= home) return target;
        var start = state.exitOrigin.add(0, FishingCastPose.FLOAT_HEIGHT, 0);
        double q = ease((t - lift) / (home - lift)), u = 1 - q;
        double height = Math.min(.94, .25 + start.distanceTo(hanging) * .09);
        var rise = start.add(0, height, 0);
        var approach = hanging.lerp(start, .22).add(0, .22, 0);
        return start.scale(u * u * u).add(rise.scale(3 * u * u * q))
                .add(approach.scale(3 * u * q * q)).add(hanging.scale(q * q * q));
    }

    static double lineSag(FishingPresentationClient.State state, double t) {
        double relaxed = state.phase == FishingPresentationPhase.FAIL ? 1.46 : .57;
        double slack = Mth.lerp(ease(t / .22), state.exitEntrySag, relaxed);
        double pickup = ease((t - liftTime(state)) / .22);
        return Mth.lerp(stow(state, t), Mth.lerp(pickup, slack, .19), 1);
    }

    static float waterWeight(FishingPresentationClient.State state, double t) {
        return state.exitAfloat ? 1 - ease((t - liftTime(state)) / .23) : 0;
    }

    private static float ease(double x) {
        return FishingPresentationClient.smooth((float)x);
    }
}
