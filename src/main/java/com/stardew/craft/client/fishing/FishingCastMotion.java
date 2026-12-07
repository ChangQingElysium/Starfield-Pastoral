package com.stardew.craft.client.fishing;

import com.stardew.craft.client.fishing.FishingHandView.Frame;
import com.stardew.craft.fishing.FishingCastPose;
import com.stardew.craft.fishing.FishingPresentationPhase;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Camera-space hand travel over the original rod's wind-up, delivery and rebound. */
final class FishingCastMotion {
    private static final double SETTLED = .96;
    private static final double WIND_UP = .42;
    private static final double UNLOAD_END = .24;
    private static final double DRIVE = .255;

    private record Key(double time, Frame frame) {}

    private final Frame ready;
    private final Frame braced;
    private final Frame driving;
    private final Key[] charge;
    private final Key[] cast;

    FishingCastMotion(FishingRigPose reference, Matrix4f restRod) {
        ready = new Frame(new Vector3f(10.2f,-9.9f,-18.1f), new Vector3f(18.5f,-20,-9.1f),
                restRod.getUnnormalizedRotation(new Quaternionf()));
        braced = frame(reference, "charge_enter", .44, 19, -4,
                11.45f,-5.35f,-14.25f, 17.5f,-21.1f,-6.1f);
        charge = new Key[]{
                new Key(0, ready),
                new Key(.105, frame(reference, "charge_enter", .065, 20, -5,
                        10.8f,-10.6f,-16.25f, 19,-25,-7.2f)),
                new Key(.265, frame(reference, "charge_enter", .25, 20, -4,
                        11.65f,-7.25f,-14.8f, 18.4f,-23,-6.6f)),
                new Key(WIND_UP, braced)
        };
        driving = frame(reference, "cast_release", .264, 10, 3,
                8.65f,-5.9f,-20.5f, 17.4f,-23.9f,-8.1f);
        cast = new Key[]{
                new Key(0, braced),
                new Key(.095, frame(reference, "cast_release", .116, 17, -2,
                        11.65f,-4.85f,-13.7f, 17.1f,-21.1f,-5.8f)),
                new Key(.167, frame(reference, "cast_release", .186, 14, 0,
                        10.55f,-5.0f,-15.65f, 17.8f,-22,-6.9f)),
                new Key(DRIVE, driving),
                new Key(FishingCastPose.RELEASE_TIME, frame(reference, "cast_release", .35, 5.4f, -.8f,
                        6.55f,-7.3f,-24.45f, 16.6f,-25.2f,-8.8f)),
                new Key(.425, frame(reference, "cast_release", .445, 10, 5,
                        6.65f,-8.7f,-24.15f, 16.7f,-26,-9)),
                new Key(.565, frame(reference, "cast_release", .553, 16, 1,
                        8.05f,-10.0f,-21.9f, 17.8f,-25.7f,-8.6f)),
                new Key(.68, frame(reference, "cast_release", .651, 17, -3,
                        9.25f,-9.1f,-20.25f, 18.4f,-25.3f,-8.4f)),
                new Key(SETTLED, frame(reference, "wait_idle", 0, 17, -3,
                        9.75f,-9.55f,-19.45f, 18.6f,-25.4f,-8.2f))
        };
    }

    static boolean owns(FishingPresentationPhase phase) {
        return phase == FishingPresentationPhase.CHARGE || phase == FishingPresentationPhase.CAST;
    }

    Frame draw(double time) {
        if (time <= WIND_UP) return sample(charge, time);

        // One small settling motion after the shoulder braces. Keep the grip seated while held.
        float drop = settle(time, .42, .54, .72);
        return new Frame(new Vector3f(braced.grip()).add(-.07f * drop, -.27f * drop, -.10f * drop),
                new Vector3f(braced.elbow()).add(0, -.25f * drop, 0),
                new Quaternionf(braced.rod()).rotateLocalX(-.025f * drop));
    }

    Frame release(double time, double heldFor, Frame start) {
        var at = sample(cast, time);
        if (time > SETTLED) {
            float drift = .08f * ease((time - SETTLED) / .35) * Mth.sin((float)((time - SETTLED) * 2.45));
            return new Frame(new Vector3f(at.grip()).add(0, drift, 0), at.elbow(),
                    new Quaternionf(at.rod()).rotateLocalX(drift * .011f));
        }
        if (time >= UNLOAD_END) return at;
        var from = start == null ? draw(heldFor) : start;
        float remaining = 1 - ease(time / UNLOAD_END);
        // Preserve the exact release position. A short click skips the shoulder wind-up
        // and meets the same forward stroke before the float launches.
        var grip = new Vector3f(at.grip()).fma(remaining, new Vector3f(from.grip()).sub(braced.grip()));
        var elbow = new Vector3f(at.elbow()).fma(remaining, new Vector3f(from.elbow()).sub(braced.elbow()));
        var correction = new Quaternionf(from.rod()).mul(new Quaternionf(braced.rod()).invert());
        var rotation = new Quaternionf().slerp(correction, remaining).mul(at.rod());
        float compact = remaining * (1 - ease(heldFor / WIND_UP));
        if (compact > 0) {
            var shortThrow = new Quaternionf(from.rod()).slerp(driving.rod(), ease(time / DRIVE));
            rotation.slerp(shortThrow, compact);
        }
        return new Frame(grip, elbow, rotation);
    }

    static double authoredReleaseTime(double time, double heldFor) {
        // The old clip sets the line free at the same beat as the server.
        // A fresh click uses only part of the old backswing.
        float held = ease(heldFor / WIND_UP);
        if (time <= .125) return Mth.lerp(held, .115, .145) * ease(time / .125);
        if (time >= FishingCastPose.RELEASE_TIME) return time;
        double u = (time - .125) / (FishingCastPose.RELEASE_TIME - .125);
        return Mth.lerp(u * u * (2 - u), Mth.lerp(held, .115, .145), FishingCastPose.RELEASE_TIME);
    }

    static float lineExtension(double t) {
        return ease((t - .195) / (FishingCastPose.RELEASE_TIME - .195));
    }

    private static Frame frame(FishingRigPose reference, String clip, double t, float yaw, float pitch,
                               float x, float y, float z, float ex, float ey, float ez) {
        reference.sample(clip, t);
        var root = reference.world[reference.index("rod_rod")];
        var rotation = new Quaternionf().rotationX(pitch * Mth.DEG_TO_RAD).rotateY(yaw * Mth.DEG_TO_RAD)
                .mul(root.getUnnormalizedRotation(new Quaternionf()));
        return new Frame(new Vector3f(x,y,z), new Vector3f(ex,ey,ez), rotation);
    }

    private static Frame sample(Key[] keys, double time) {
        if (time <= keys[0].time) return keys[0].frame;
        for (int i = 0; i + 1 < keys.length; i++) {
            Key a = keys[i], b = keys[i + 1];
            if (time >= b.time) continue;
            float weight = (float)((time - a.time) / (b.time - a.time));
            var grip = curve(keys, i, weight, false);
            var elbow = curve(keys, i, weight, true);
            return new Frame(grip, elbow, new Quaternionf(a.frame.rod()).slerp(b.frame.rod(), weight));
        }
        return keys[keys.length - 1].frame;
    }

    private static Vector3f curve(Key[] keys, int i, float u, boolean elbow) {
        Key prev = keys[Math.max(0,i-1)], a = keys[i], b = keys[i+1], next = keys[Math.min(keys.length-1,i+2)];
        Vector3f p = point(a,elbow), q = point(b,elbow);
        double dt = b.time - a.time;
        var v = new Vector3f();
        var w = new Vector3f();
        for (int axis = 0; axis < 3; axis++) {
            float slope = (q.get(axis)-p.get(axis)) / (float)dt;
            if (prev != a) {
                float prior = (p.get(axis)-point(prev,elbow).get(axis)) / (float)(a.time-prev.time);
                v.setComponent(axis, tangent(prior,slope) * (float)dt);
            }
            if (next != b) {
                float after = (point(next,elbow).get(axis)-q.get(axis)) / (float)(next.time-b.time);
                w.setComponent(axis, tangent(slope,after) * (float)dt);
            }
        }
        float u2 = u * u;
        return new Vector3f(p).lerp(q, u2 * (3 - 2 * u))
                .fma(u * (1 - u) * (1 - u), v).fma(u2 * (u - 1), w);
    }

    private static Vector3f point(Key key, boolean elbow) {
        return elbow ? key.frame.elbow() : key.frame.grip();
    }

    private static float tangent(float a, float b) {
        return a * b <= 0 ? 0 : 2 * a * b / (a + b);
    }

    private static float settle(double t, double from, double peak, double end) {
        return ease((t - from) / (peak - from)) * (1 - ease((t - peak) / (end - peak)));
    }

    private static float ease(double x) {
        return FishingPresentationClient.smooth((float)x);
    }
}
