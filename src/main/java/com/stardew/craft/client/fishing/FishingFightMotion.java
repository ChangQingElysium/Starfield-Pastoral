package com.stardew.craft.client.fishing;

import com.stardew.craft.client.fishing.FishingHandView.Frame;
import com.stardew.craft.fishing.FishingPresentationPhase;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The line pulls first, the arm gives, and the angler raises the handle against it. */
final class FishingFightMotion {
    static final double KNOB_CONTACT = .40;
    private final Frame setTop;
    private final Frame lineHeld;
    private final Frame reel;

    FishingFightMotion(FishingRigPose reference) {
        // Use the old hook-set and winding poses for the loaded rod attitudes.
        setTop = pose(reference, "hook_set", .37, 18, -5, 11.2f,-3.55f,-14.35f, 18.1f,-21.25f,-6.3f);
        lineHeld = pose(reference, "tension_hold", 0, 14, -10, 9.95f,-5.75f,-16.2f, 18.65f,-23.3f,-7.4f);
        reel = pose(reference, "reel_loop", 0, 6, -10, 8.85f,-11.3f,-16.6f, 18.55f,-25.8f,-8.0f);
    }

    static boolean owns(FishingPresentationPhase phase) {
        return phase == FishingPresentationPhase.BITE || phase == FishingPresentationPhase.HOOK
                || phase == FishingPresentationPhase.MINIGAME;
    }

    /** The same short impulse bends the tip and dips the float before the hand follows it. */
    static float nibble(double t) {
        return pulse(t, 0, .09, .30) + .28f * pulse(t, .16, .205, .34);
    }

    static float hookLoad(double t) {
        return .27f * ease(t / .15) + .73f * pulse(t, .02, .18, .45);
    }

    static float reachCrank(double t) {
        return ease((t - .065) / (KNOB_CONTACT - .065));
    }

    Frame frame(FishingPresentationPhase phase, double t, Frame entry, Frame waiting, Load load) {
        Frame start = entry == null ? waiting : entry;
        return switch (phase) {
            case BITE -> {
                float hand = pulse(t, .034, .132, .35);
                yield offset(start, -.39f*hand, -.64f*hand, -1.25f*hand, -4.6f*hand, 1.6f*hand);
            }
            case HOOK -> hook(start, t);
            case MINIGAME -> winding(entry == null ? lineHeld : entry, t, load);
            default -> waiting;
        };
    }

    private Frame hook(Frame start, double t) {
        if (t < .042) {
            float grip = ease(t / .042);
            return offset(start, -.1f*grip, -.24f*grip, -.44f*grip, -2.5f*grip, 0);
        }
        var ready = offset(start, -.1f,-.24f,-.44f,-2.5f,0);
        if (t < .176) {
            double u = (t - .042) / .134;
            // Hinge through the forearm, with the wrist kicking up only once the elbow starts back.
            return mix(ready, setTop, ease(u * 1.24), ease(u * u));
        }
        return mix(setTop, lineHeld, ease((t - .176) / .275), ease((t - .176) / .275));
    }

    private Frame winding(Frame start, double t, Load load) {
        float take = ease(t / .37);
        var base = mix(start, reel, take, take);
        float forward = load.give, brace = load.brace, line = load.tension;
        // Throw the hand forward into the tension, then draw it back with bent elbow.
        var grip = new Vector3f(base.grip()).add(-1.45f*forward + .55f*brace, -2.90f*forward + 1.15f*brace,
                -4.35f*forward + 2.40f*brace - .86f*line);
        var elbow = new Vector3f(base.elbow()).add(-.75f*forward + .78f*brace, -.82f*forward + 1.25f*brace,
                -1.72f*forward + 1.05f*brace);
        var turn = new Quaternionf().rotationX((-13.5f*forward + 11.2f*brace - 1.8f*line)*Mth.DEG_TO_RAD)
                .rotateY(3.2f*forward*Mth.DEG_TO_RAD).rotateZ((-2.4f*forward + 4.5f*brace)*Mth.DEG_TO_RAD);
        return new Frame(grip, elbow, turn.mul(base.rod()));
    }

    private static Frame pose(FishingRigPose reference, String clip, double time, float yaw, float pitch,
                              float x, float y, float z, float ex, float ey, float ez) {
        reference.sample(clip, time);
        var rotation = new Quaternionf().rotationX(pitch * Mth.DEG_TO_RAD).rotateY(yaw * Mth.DEG_TO_RAD)
                .mul(reference.world[reference.index("rod_rod")].getUnnormalizedRotation(new Quaternionf()));
        return new Frame(new Vector3f(x,y,z), new Vector3f(ex,ey,ez), rotation);
    }

    private static Frame offset(Frame from, float x, float y, float z, float pitch, float roll) {
        var grip = new Vector3f(from.grip()).add(x,y,z);
        var wrist = new Quaternionf().rotationX(pitch*Mth.DEG_TO_RAD)
                .rotateZ(roll*Mth.DEG_TO_RAD).mul(from.rod());
        return new Frame(grip, from.elbow(), wrist);
    }

    private static Frame mix(Frame a, Frame b, float hand, float wrist) {
        return new Frame(new Vector3f(a.grip()).lerp(b.grip(),hand),
                new Vector3f(a.elbow()).lerp(b.elbow(),hand), new Quaternionf(a.rod()).slerp(b.rod(),wrist));
    }

    private static float pulse(double t, double start, double peak, double end) {
        return ease((t - start) / (peak - start)) * (1 - ease((t - peak) / (end - peak)));
    }

    private static float ease(double t) { return FishingPresentationClient.smooth((float)t); }

    static final class Load {
        private boolean running;
        private float severity;
        private double age = 1;
        float give, brace, tension;

        void reset() {
            running = false;
            severity = 0;
            age = 1;
            give = brace = tension = 0;
        }

        void advance(double dt, float fishVelocity) {
            // Decreasing fish position in the minigame sends the float out along the line.
            float demand = ease((-fishVelocity - .55) / 3.25);
            if (demand < .16f) running = false;
            if (!running && age > .245 && demand > .38f) {
                running = true;
                severity = .50f + .50f*demand;
                age = 0;
            }
            age += dt;
            if (running && age < .2) severity = Math.max(severity,.52f+.48f*demand);
            float blend = 1 - (float)Math.exp(-dt * (demand > tension ? 19 : 7));
            tension = Mth.lerp(blend, tension, demand);
            give = severity * pulse(age, 0, .12, .39);
            // The return overlaps the end of the yield and briefly carries past the ready hand.
            brace = severity * ease((age - .15) / .24) * (1 - ease((age - .46) / .33));
        }

        double crankRate(boolean held, boolean controlled) {
            double turns = held ? (controlled ? 1.18 : .81) : (controlled ? .89 : .48);
            return turns * (1 - .70 * give) + .23 * brace;
        }

        float lineSag() {
            return 1 - .87f * Math.max(tension,Math.max(give,brace));
        }
    }
}
