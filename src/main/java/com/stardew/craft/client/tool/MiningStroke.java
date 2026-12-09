package com.stardew.craft.client.tool;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Shoulder-driven first- and third-person poses for swung farm tools. */
abstract class MiningStroke {
    final int duration;
    final int nextStroke;

    MiningStroke(int duration, int nextStroke) {
        this.duration = duration;
        this.nextStroke = nextStroke;
    }

    abstract Frame at(float tick, boolean contact);
    abstract void orientWorldGrip(PoseStack pose, Frame frame, boolean left);

    static void pitchAroundGrip(PoseStack pose, float angle, float modelY, float modelZ) {
        if (angle == 0) return;
        pose.translate(0, modelY / 16, modelZ / 16);
        pose.mulPose(Axis.XP.rotationDegrees(angle));
        pose.translate(0, -modelY / 16, -modelZ / 16);
    }

    record Vec(float x, float y, float z) {
        Vec toward(Vec b, float t) {
            return new Vec(Mth.lerp(t, x, b.x), Mth.lerp(t, y, b.y), Mth.lerp(t, z, b.z));
        }
        Vec offset(float dx, float dy, float dz, float amount) {
            return new Vec(x + amount * dx, y + amount * dy, z + amount * dz);
        }
    }

    private static final float ARM_LENGTH = 10f / 16; // top of the native cube at y=-2 to palm at y=8
    private static Quaternionf armRotation(Vec angles, int side) {
        return new Quaternionf().rotationZ((35 + angles.z) * side * Mth.DEG_TO_RAD)
                .rotateX((-37 + angles.x) * Mth.DEG_TO_RAD)
                .rotateY((-12 + angles.y) * side * Mth.DEG_TO_RAD);
    }

    private static final Quaternionf BIND = armRotation(new Vec(0, 0, 0), 1);
    private static final Quaternionf RIGHT_GRIP = new Quaternionf(BIND).conjugate();
    private static final Quaternionf LEFT_GRIP = armRotation(new Vec(0, 0, 0), -1).conjugate();
    private static final Vector3f REST_REACH = BIND.transform(new Vector3f(0, ARM_LENGTH, 0));

    record Frame(Vec shoulder, Vec forearm, Vec wrist, Vec arm, Vec body, float swingPitch, float sweepYaw) {
        Frame(Vec shoulder, Vec forearm, Vec wrist, Vec arm, Vec body, float swingPitch) {
            this(shoulder, forearm, wrist, arm, body, swingPitch, 0);
        }

        Frame(Vec shoulder, Vec forearm, Vec wrist, Vec arm, Vec body) {
            this(shoulder, forearm, wrist, arm, body, 0);
        }

        // Pitch the whole bound arm in the player's vertical plane, before its skin-space rotations.
        private Quaternionf posedArm(int side) {
            Quaternionf rotation = armRotation(forearm, side);
            if (swingPitch != 0) rotation.rotateLocalX(swingPitch * Mth.DEG_TO_RAD);
            if (sweepYaw != 0) rotation.rotateLocalY(sweepYaw * side * Mth.DEG_TO_RAD);
            return rotation;
        }

        void moveArmToPalm(PoseStack pose, int side) {
            pose.translate(side * (shoulder.x - REST_REACH.x), shoulder.y - REST_REACH.y, shoulder.z - REST_REACH.z);
            pose.mulPose(posedArm(side));
            pose.translate(0, ARM_LENGTH, 0);
        }

        private Quaternionf wristRotation(int side) {
            return new Quaternionf().rotationYXZ(side * wrist.y * Mth.DEG_TO_RAD, wrist.x * Mth.DEG_TO_RAD,
                    side * wrist.z * Mth.DEG_TO_RAD);
        }

        void orientHaft(PoseStack pose, int side) {
            pose.mulPose(side < 0 ? LEFT_GRIP : RIGHT_GRIP);
            pose.mulPose(wristRotation(side));
        }

        FarmToolMotion.Pose gripPose() {
            // Equivalent flattened right-hand pose for normalized tool-motion callers.
            var rotation = posedArm(1);
            var travel = rotation.transform(new Vector3f(0, ARM_LENGTH, 0)).sub(REST_REACH);
            var angles = rotation.mul(RIGHT_GRIP).mul(wristRotation(1)).getEulerAnglesYXZ(new Vector3f());
            return new FarmToolMotion.Pose(shoulder.x + travel.x, shoulder.y + travel.y, shoulder.z + travel.z,
                    angles.x * Mth.RAD_TO_DEG, angles.y * Mth.RAD_TO_DEG, angles.z * Mth.RAD_TO_DEG);
        }

        Frame toward(Frame next, float t) {
            return new Frame(shoulder.toward(next.shoulder, t), forearm.toward(next.forearm, t),
                    wrist.toward(next.wrist, t), arm.toward(next.arm, t), body.toward(next.body, t),
                    Mth.lerp(t, swingPitch, next.swingPitch), Mth.lerp(t, sweepYaw, next.sweepYaw));
        }
    }

    static final Vec ZERO = new Vec(0, 0, 0);
    static final Frame REST = new Frame(ZERO, ZERO, ZERO, ZERO, ZERO);

    record Playback(MiningStroke clip, boolean contact, Frame start) {
        Frame sample(float tick) {
            Frame frame = clip.at(tick, contact);
            // A repeated stroke lifts from the previous extraction pose in both views.
            return tick < 2.7f && start != REST
                    ? start.toward(frame, FarmToolMotion.smooth(tick / 2.7f)) : frame;
        }
    }

    record Key(float tick, Vec value) {}
    static Key key(float tick, float x, float y, float z) {
        return new Key(tick, new Vec(x, y, z));
    }

    /** Shape-preserving cubic channels. Tangents use actual key spacing, stop at reversals,
     * and stay flat through holds without introducing a pause at every intermediate key. */
    static final class Track {
        private final Key[] keys;
        private final Vec[] slopes;

        Track(Key... keys) {
            this.keys = keys;
            slopes = new Vec[keys.length];
            slopes[0] = slopes[keys.length - 1] = new Vec(0, 0, 0);
            for (int i = 1; i < keys.length - 1; i++) {
                Key a = keys[i - 1], b = keys[i], c = keys[i + 1];
                float left = b.tick - a.tick, right = c.tick - b.tick;
                slopes[i] = new Vec(tangent(a.value.x, b.value.x, c.value.x, left, right),
                        tangent(a.value.y, b.value.y, c.value.y, left, right),
                        tangent(a.value.z, b.value.z, c.value.z, left, right));
            }
        }

        private static float tangent(float a, float b, float c, float left, float right) {
            float u = (b - a) / left, v = (c - b) / right;
            return u * v <= 0 ? 0 : 3 * (left + right) / ((left + 2 * right) / u + (2 * left + right) / v);
        }

        Vec sample(float tick) {
            if (tick <= keys[0].tick) return keys[0].value;
            for (int i = 1; i < keys.length; i++) {
                Key a = keys[i - 1], b = keys[i];
                if (tick > b.tick) continue;
                float span = b.tick - a.tick, t = (tick - a.tick) / span;
                float s = span * t * (1 - t);
                Vec base = a.value.toward(b.value, t * t * (3 - 2 * t));
                Vec entry = slopes[i - 1], exit = slopes[i];
                return new Vec(base.x + s * ((1 - t) * entry.x - t * exit.x),
                        base.y + s * ((1 - t) * entry.y - t * exit.y),
                        base.z + s * ((1 - t) * entry.z - t * exit.z));
            }
            return keys[keys.length - 1].value;
        }
    }
}
