package com.stardew.craft.client.tool;

import static com.stardew.craft.client.tool.MiningStroke.*;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.tool.FarmToolCarry.Motion;
import net.minecraft.util.Mth;

/** The axe has separate arm and grip tracks. All poses here are offsets from the camera-side carry. */
final class AxeHandPose {
    static final int DRAW_TICKS = 6;
    static final int CUT_TICKS = 7;
    static final int RECOVER_TICKS = 5;

    static final Frame STOWED = frame(.10f, -1.27f, .05f, 23, 20, -14, -8, 13, -15);
    private static final Frame RELEASE = frame(.028f, -.08f, -.008f, 8, 12, -10, -6, 5, -8);

    private static final Track DRAW_REACH = new Track(new Key(0, STOWED.shoulder()),
            key(1.5f,.043f,-.31f,.01f), key(3.5f,-.021f,.038f,-.038f), key(6,0,0,0));
    private static final Track DRAW_ARM = new Track(key(0,23,20,-14),
            key(1.9f,10,14,-10), key(3.65f,-4,-5,5), key(6,0,0,0));
    private static final Track DRAW_WRIST = new Track(key(0,-8,13,-15),
            key(1.4f,-12,9,-11), key(3.1f,5,-3,4), key(4.5f,-2,2,-2), key(6,0,0,0));

    // Pull the elbow outward before turning the haft. Move through contact quickly,
    // allow a short compression, then peel the edge free without dropping the elbow.
    private static final Track CUT_REACH = new Track(key(0,.035f,.045f,-.04f),
            key(1.1f,.087f,.015f,.015f), key(2.5f,.071f,.126f,-.103f),
            key(3.35f,.026f,.152f,-.178f), key(4.3f,-.195f,.147f,-.265f),
            key(4.95f,-.205f,.132f,-.259f), key(5.75f,-.127f,.048f,-.151f), key(7,.028f,-.042f,-.035f));
    private static final Track CUT_ARM = new Track(key(0,4,9,5), key(1.15f,8,18,-11),
            key(2.5f,8,29,-32), key(3.25f,1,34,-19), key(4.3f,-16,21,31),
            key(4.95f,-18,20,32), key(5.85f,-11,13,26), key(7,-4,5,13));
    private static final Track CUT_WRIST = new Track(key(0,0,2,-2), key(2.5f,8,4,-10),
            key(3.3f,6,5,-12), key(4.3f,-8,-4,2), key(4.95f,-10,-6,7), key(7,-3,2,6));

    private static final Track TOUCH_REACH = new Track(key(0,0,0,0), key(1.4f,.028f,.037f,-.044f),
            key(3.3f,-.068f,.11f,-.237f), key(4.1f,-.077f,.106f,-.226f), key(7,-.006f,-.024f,-.065f));
    private static final Track TOUCH_ARM = new Track(key(0,0,0,0), key(1.4f,-6,8,-8),
            key(3.3f,-21,14,5), key(4.2f,-16,12,6), key(7,-2,4,3));
    private static final Track TOUCH_WRIST = new Track(key(0,0,0,0), key(2.4f,0,5,-4),
            key(3.45f,-9,4,7), key(7,-2,1,2));

    private AxeHandPose() {}

    static void place(PoseStack pose, int side) {
        pose.translate(side * .515f, -.503f, -1.10f);
        pose.scale(.94f, .94f, .94f);
    }

    static Frame draw(float t, Frame from, Frame held, boolean reverse) {
        if (reverse) return blend(from, held, t / 3.8f);
        var staged = pose(DRAW_REACH, DRAW_ARM, DRAW_WRIST, t);
        return add(staged, held, FarmToolMotion.smooth(t / DRAW_TICKS));
    }

    static Frame stow(float t, Frame from) {
        if (t < .85f) return blend(from, RELEASE, t / .85f);
        return blend(RELEASE, STOWED, (t - .85f) / (FarmToolKind.PUT_AWAY_TICKS - .85f));
    }

    static Frame cut(float t, Frame from, Motion motion, boolean repeat, Frame held) {
        // A repeat takes the short route from the extraction pose back to the loaded shoulder.
        float time = repeat ? t + .55f * Mth.sin(Mth.PI * Mth.clamp(t / CUT_TICKS, 0, 1)) : t;
        Frame authored = motion == Motion.TOUCH ? pose(TOUCH_REACH, TOUCH_ARM, TOUCH_WRIST, time)
                : pose(CUT_REACH, CUT_ARM, CUT_WRIST, time);
        if (motion == Motion.MISS || motion == Motion.ATTACK) {
            float follow = FarmToolMotion.smooth((t - 3.15f) / 1.3f)
                    * (1 - FarmToolMotion.smooth((t - 5.4f) / 1.6f));
            authored = add(authored, frame(-.081f,-.05f,.037f,-4,-5,18,-4,0,6),
                    follow * (motion == Motion.MISS ? 1 : .6f));
        }
        float opening = FarmToolMotion.smooth(t / (repeat ? 1.75f : 1.4f));
        return blend(from, add(authored, held, .20f), opening);
    }

    static Frame recover(float t, Frame from, Frame held) {
        // Unload the wrist before the arm falls into the rhythm of the current step.
        var settling = add(held, RELEASE, .55f);
        return t < 2.1f ? blend(from, settling, t / 2.1f)
                : blend(settling, held, (t - 2.1f) / (RECOVER_TICKS - 2.1f));
    }

    private static Frame pose(Track reach, Track arm, Track wrist, float t) {
        return new Frame(reach.sample(t), arm.sample(t), wrist.sample(t), ZERO, ZERO);
    }

    private static Frame blend(Frame a, Frame b, float t) {
        if (t <= 0) return a;
        if (t >= 1) return b;
        return a.toward(b, FarmToolMotion.smooth(t));
    }

    private static Frame add(Frame a, Frame b, float mix) {
        return new Frame(plus(a.shoulder(), b.shoulder(), mix), plus(a.forearm(), b.forearm(), mix),
                plus(a.wrist(), b.wrist(), mix), a.arm(), a.body());
    }

    private static Vec plus(Vec a, Vec b, float mix) {
        return a.offset(b.x(), b.y(), b.z(), mix);
    }

    static Frame frame(float x, float y, float z, float pitch, float yaw, float roll,
            float wristPitch, float wristYaw, float wristRoll) {
        return new Frame(new Vec(x,y,z), new Vec(pitch,yaw,roll), new Vec(wristPitch,wristYaw,wristRoll), ZERO,ZERO);
    }
}
