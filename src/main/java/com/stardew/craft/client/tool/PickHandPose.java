package com.stardew.craft.client.tool;

import static com.stardew.craft.client.tool.MiningStroke.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.tool.FarmToolCarry.Motion;
import net.minecraft.util.Mth;

/** Lift the handle beside the shoulder, deliver the point, then pull it out along the same lane. */
final class PickHandPose {
    static final int DRAW_TICKS = 7;
    static final int STRIKE_TICKS = 8;
    static final int RECOVER_TICKS = 6;

    private static final Vec HIDDEN_FOREARM = new Vec(19, 9, -10);
    private static final Vec HIDDEN_GRIP = new Vec(-9, 5, 1);
    static final Frame STOWED = new Frame(new Vec(.083f, -1.33f, .055f),
            HIDDEN_FOREARM, new Vec(HIDDEN_GRIP.z(), HIDDEN_GRIP.y(), 0), ZERO, ZERO, HIDDEN_GRIP.x());
    private static final Frame RELEASE = new Frame(new Vec(.034f, -.077f, .041f),
            new Vec(7, 3, -3), new Vec(2, 3, 3), ZERO, ZERO, -8);

    private static final Track DRAW_REACH = new Track(new Key(0, STOWED.shoulder()),
            key(1.7f, .058f, -.31f, .049f), key(3.6f, -.018f, .048f, -.052f),
            key(5.05f, -.002f, .019f, -.027f), key(DRAW_TICKS, 0, 0, 0));
    private static final Track DRAW_ARM = new Track(new Key(0, HIDDEN_FOREARM),
            key(2.05f, 11, 2, -5), key(3.75f, -6, -3, 4), key(DRAW_TICKS, 0, 0, 0));
    private static final Track DRAW_GRIP = new Track(new Key(0, HIDDEN_GRIP),
            key(1.8f, -17, 7, 2), key(3.65f, 9, -3, -2), key(5.05f, -3, 1, 1), key(DRAW_TICKS, 0, 0, 0));

    // The palm rises before the wrist opens. The head overtakes the hand on the
    // downstroke, seats briefly, then lifts while the elbow pulls back.
    private static final Track REACH = new Track(key(0, 0, 0, 0),
            key(.95f, .031f, .02f, .054f), key(2.2f, .032f, .15f, -.025f),
            key(3.25f, .001f, .229f, -.103f), key(3.9f, -.032f, .198f, -.188f),
            key(4.9f, -.124f, .056f, -.292f), key(5.5f, -.131f, .039f, -.282f),
            key(6.55f, -.084f, .075f, -.183f), key(8, -.018f, .018f, -.061f));
    private static final Track ARM = new Track(key(0, 0, 0, 0),
            key(1.2f, 3, 5, -2), key(2.4f, 3, 10, 2), key(3.25f, 0, 10, 4),
            key(4.07f, -5, 7, 6), key(4.9f, -7, 1, 8), key(5.5f, -9, 1, 8),
            key(6.55f, -5, 4, 5), key(8, 0, 1, 2));
    // X pitches the entire arm. The remaining channels steer and flex the wrist.
    private static final Track GRIP = new Track(key(0, 0, 0, 0),
            key(1.2f, 4, 2, -3), key(2.45f, 13, 1, 6), key(3.3f, 19, -2, 8),
            key(3.95f, 12, -3, 9), key(4.9f, -34, 1, -9), key(5.48f, -35, 1, -11),
            key(6.42f, -23, -1, -3), key(7.2f, -14, 0, 3), key(8, -3, 1, 2));

    private PickHandPose() {}

    static void place(PoseStack pose, int side) {
        pose.translate(side * .520f, -.520f, -1.13f);
        pose.scale(.94f, .94f, .94f);
    }

    static Frame carry(float run, float sway, float rise, float lag, float lean, float nod) {
        return new Frame(
                new Vec(.015f * sway + .018f * lean + .003f * lag + .028f * run,
                        .025f * rise + .0034f * nod - .045f * run, .027f * sway + .038f * run),
                new Vec(2.4f * rise + .49f * nod + 5 * run,
                        -1.6f * sway + .63f * lag, 1.7f * sway + 3.1f * lean - 4 * run),
                new Vec(-1.2f * rise - .28f * nod - 3 * run, .45f * sway - .28f * lag, -1.2f * sway - lean),
                ZERO, ZERO, -4 * run);
    }

    static Frame draw(float t, Frame from, Frame held, boolean reverse) {
        if (reverse) return blend(from, held, t / 4.2f);
        return layer(sample(DRAW_REACH, DRAW_ARM, DRAW_GRIP, t), held, FarmToolMotion.smooth(t / DRAW_TICKS));
    }

    static Frame stow(float t, Frame from) {
        if (t < .9f) return blend(from, RELEASE, t / .9f);
        return blend(RELEASE, STOWED, (t - .9f) / (FarmToolKind.PUT_AWAY_TICKS - .9f));
    }

    static Frame strike(float t, Frame from, Motion motion, boolean repeat, Frame held) {
        float time = t;
        if (repeat) time += .58f * Mth.sin(Mth.PI * Mth.clamp(t / STRIKE_TICKS, 0, 1));
        var authored = sample(REACH, ARM, GRIP, time);
        if (motion != Motion.MINE) {
            // There is no compression against stone in an air swing.
            float follow = FarmToolMotion.smooth((time - 4.15f) / 1.2f)
                    * (1 - FarmToolMotion.smooth((time - 5.55f) / 2f));
            authored = layer(authored, new Frame(new Vec(-.012f, -.064f, -.012f),
                    new Vec(-1, 0, 2), new Vec(-2, 0, 0), ZERO, ZERO, -11),
                    follow * (motion == Motion.MISS ? 1 : .6f));
        }
        return blend(from, layer(authored, held, .16f), t / (repeat ? 1.65f : 1.3f));
    }

    static Frame recover(float t, Frame from, Frame held) {
        var settle = layer(held, RELEASE, .44f);
        return t < 2.35f ? blend(from, settle, t / 2.35f)
                : blend(settle, held, (t - 2.35f) / (RECOVER_TICKS - 2.35f));
    }

    private static Frame sample(Track reach, Track arm, Track grip, float t) {
        Vec angles = grip.sample(t);
        return new Frame(reach.sample(t), arm.sample(t), new Vec(angles.z(), angles.y(), 0),
                ZERO, ZERO, angles.x());
    }

    private static Frame layer(Frame a, Frame b, float mix) {
        Vec reach = b.shoulder(), arm = b.forearm(), wrist = b.wrist();
        return new Frame(a.shoulder().offset(reach.x(), reach.y(), reach.z(), mix),
                a.forearm().offset(arm.x(), arm.y(), arm.z(), mix),
                a.wrist().offset(wrist.x(), wrist.y(), wrist.z(), mix),
                ZERO, ZERO, a.swingPitch() + b.swingPitch() * mix);
    }

    private static Frame blend(Frame a, Frame b, float t) {
        if (t <= 0) return a;
        if (t >= 1) return b;
        return a.toward(b, FarmToolMotion.smooth(t));
    }
}
