package com.stardew.craft.client.fishing;

import com.stardew.craft.fishing.FishingPresentationPhase;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A rigid fore-and-aft cast in camera space, with the handle as the pivot. */
final class FishingHandView {
    record Frame(Vector3f grip, Vector3f elbow, Quaternionf rod) {}

    static final float CATCH_SPAN = .57f;
    private final Matrix4f rest;
    private final FishingCastMotion cast;
    private final FishingFightMotion fight;
    private final FishingCatchMotion catchMotion;
    private final FishingExitMotion exitMotion;
    private final Vector3f restGrip = new Vector3f(10.2f, -9.9f, -18.1f);

    FishingHandView(FishingRigAssets.Rig rig) {
        var pose = new FishingRigPose(rig);
        pose.sample("ready_one_hand", 0);
        rest = new Matrix4f().rotateY(31 * Mth.DEG_TO_RAD).mul(pose.world[pose.index("rod_rod")]);
        rest.setTranslation(0, 0, 0);
        var calibrated = new Matrix4f().rotateY(-10 * Mth.DEG_TO_RAD).rotateX(-6.5f * Mth.DEG_TO_RAD).mul(rest);
        cast = new FishingCastMotion(pose, calibrated);
        fight = new FishingFightMotion(pose);
        var ready = new Frame(new Vector3f(restGrip), new Vector3f(18.5f,-20,-9.1f),
                calibrated.getUnnormalizedRotation(new Quaternionf()));
        catchMotion = new FishingCatchMotion(ready);
        exitMotion = new FishingExitMotion(ready);
    }

    Frame castFrame(FishingPresentationClient.State state, double time) {
        if (state.phase == FishingPresentationPhase.CHARGE) {
            var frame = cast.draw(time);
            return withCarry(frame, state, 1 - ease(time / .13));
        }
        var frame = cast.release(time, state.castHeldFor, state.castFrom);
        return withCarry(frame, state, .34f * ease((time - .77) / .43));
    }

    private static Frame withCarry(Frame frame,
                                                    FishingPresentationClient.State state, float weight) {
        if (weight == 0) return frame;
        var carry = state.carry;
        var grip = new Vector3f(frame.grip()).add(12 * carry.x() * weight, 13 * carry.y() * weight, 9 * carry.z() * weight);
        var turn = new Quaternionf().rotationY(.38f * carry.yaw() * weight * Mth.DEG_TO_RAD)
                .rotateX(.42f * carry.pitch() * weight * Mth.DEG_TO_RAD)
                .rotateZ(.27f * carry.roll() * weight * Mth.DEG_TO_RAD).mul(frame.rod());
        return new Frame(grip, frame.elbow(), turn);
    }

    Frame actionFrame(FishingPresentationClient.State state, double time) {
        if (FishingCastMotion.owns(state.phase)) return castFrame(state, time);
        if (FishingCatchMotion.owns(state)) return catchMotion.rod(state,time);
        if (FishingExitMotion.owns(state.phase)) {
            return withCarry(exitMotion.rod(state, time), state, FishingExitMotion.stow(state, time));
        }
        if (!FishingFightMotion.owns(state.phase)) return null;
        return fight.frame(state.phase, time, state.fightEntry, cast.release(1.2, 0, null), state.fightLoad);
    }

    Matrix4f mount(FishingPresentationClient.State state, double t) {
        var action = actionFrame(state, t);
        if (action != null) {
            state.viewElbow = action.elbow();
            var grip = new Vector3f(action.grip());
            float handoff = 1 - ease(state.equipHeight);
            grip.add(2.2f * handoff, -22f * handoff, 1.5f * handoff);
            var rotation = new Quaternionf(action.rod()).rotateLocalZ(-7 * handoff * Mth.DEG_TO_RAD);
            var rigRod = new Matrix4f(state.pose.world[state.pose.index("rod_rod")]).setTranslation(0,0,0);
            var palm = mainPalm(state.pose);
            return new Matrix4f().translation(grip).rotate(rotation).mul(rigRod.invert()).translate(-palm.x,-palm.y,-palm.z);
        }
        state.viewElbow = null;
        var grip = new Vector3f(restGrip);
        float tilt = -6.5f, turn = -10, roll = 0;
        float handoff = 1 - ease(state.equipHeight);
        grip.add(2.2f * handoff, -22f * handoff, 1.5f * handoff);
        tilt -= 10 * handoff;
        roll -= 7 * handoff;
        switch (state.phase) {
            case STOP -> {
                var carry = state.carry;
                grip.add(12 * carry.x(), 13 * carry.y(), 9 * carry.z());
                turn += .38f * carry.yaw();
                tilt += .42f * carry.pitch();
                roll += .27f * carry.roll();
            }
            case CATCH -> {
                float present = inspectionWeight(state, t);
                tilt += 9 * present;
                grip.add(1.4f * present, -.65f * present, -.35f * present);
            }
        }
        var pose = state.pose;
        var sampledRod = new Matrix4f(pose.world[pose.index("rod_rod")]).setTranslation(0, 0, 0);
        var sampledGrip = mainPalm(pose);
        return new Matrix4f().translation(grip).rotateY(turn * Mth.DEG_TO_RAD).rotateX(tilt * Mth.DEG_TO_RAD).rotateZ(roll * Mth.DEG_TO_RAD)
                .mul(rest).mul(sampledRod.invert()).translate(-sampledGrip.x, -sampledGrip.y, -sampledGrip.z);
    }

    static Matrix4f toWorld(Camera camera, boolean left) {
        var eye = camera.getPosition();
        return new Matrix4f().translation((float) eye.x, (float) eye.y, (float) eye.z)
                .rotate(camera.rotation())
                .scale(left ? -1 / 16f : 1 / 16f, 1 / 16f, 1 / 16f);
    }

    static Vector3f inspectionPoint(FishingPresentationClient.State state, double t) {
        if (FishingCatchMotion.owns(state)) return FishingCatchMotion.mouth(state,t);
        float putAway = stowProgress(state, t);
        float settle = pulse(t, state.catchTime() - .08, state.catchTime() + .105, state.catchTime() + .30);
        return new Vector3f(-4.05f - 3.4f * putAway, -.65f - .52f * settle - 16 * putAway, -17.35f + 2.3f * putAway);
    }

    static float stowProgress(FishingPresentationClient.State state, double t) {
        return ease((t - state.hideTime() + .42) / .42);
    }

    static Vector3f shaft(FishingRigPose pose) {
        return pose.anchor("rod_shaft_root").sub(pose.anchor("rod_anchor_main_grip")).normalize();
    }

    static Vector3f mainPalm(FishingRigPose pose) {
        // The grip anchor is close to the reel seat on the larger rods. Hold the lower
        // part of that same handle so the fingers and the heel of the hand clear the reel.
        return pose.anchor("rod_anchor_main_grip").fma(-2.05f, shaft(pose));
    }

    static float inspectionWeight(FishingPresentationClient.State state, double t) {
        return state.phase != FishingPresentationPhase.CATCH || state.idleClip() ? 0
                : ease((t - state.catchTime() + .40) / .40) * (1 - stowProgress(state, t));
    }

    private static float ease(double x) {
        return FishingPresentationClient.smooth((float) x);
    }

    private static float pulse(double t, double start, double peak, double end) {
        return ease((t - start) / (peak - start)) * (1 - ease((t - peak) / (end - peak)));
    }
}
