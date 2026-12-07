package com.stardew.craft.client.tool;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.item.tool.HoeItem;

import static com.stardew.craft.client.tool.FarmToolMotion.smooth;

/** A short chop and a braced, charged pull. Both seat the edge before drawing the soil back. */
final class HoeStroke extends MiningStroke {
    static final HoeStroke INSTANCE = new HoeStroke();

    // Shoulder displacement, arm pitch, wrist pitch, world arm and counterbalance (degrees).
    private static final Frame LIFT = pose(new Vec(.015f, .077f, -.105f), 20, 7,
            new Vec(-65, -5, 8), new Vec(-6, -9, -5));
    private static final Frame BITE = pose(new Vec(-.012f, .112f, -.208f), -58, -20,
            new Vec(-5, 0, 1), new Vec(3, 9, -5));
    private static final Frame RAKE = pose(new Vec(-.014f, .094f, -.118f), -49, -16,
            new Vec(1, 1, 2), new Vec(2, 6, -4));

    // Sink to gather the weight. Bring the haft up beside the shoulder, then cock the wrist
    // in the same plane while the elbow settles. Full charge takes up more wrist pitch.
    private static final Frame GATHER = pose(new Vec(.014f, -.04f, .023f), -6, -6,
            new Vec(-17, 2, 5), new Vec(3, -9, -2));
    private static final Frame WIND = pose(new Vec(.024f, .119f, -.085f), 30, 2,
            new Vec(-91, -7, 14), new Vec(-10, -23, -10));
    private static final Frame BRACE = pose(new Vec(.021f, .10f, -.108f), 27, 12,
            new Vec(-101, -8, 13), new Vec(-12, -25, -11));
    private static final Frame HIGH_BRACE = pose(new Vec(.019f, .088f, -.096f), 27, 19,
            new Vec(-115, -9, 18), new Vec(-15, -32, -13));
    private static final Frame DEEP_BITE = pose(new Vec(-.018f, .132f, -.233f), -63, -23,
            new Vec(-9, 1, 0), new Vec(4, 13, -8));
    private static final Frame PULL = pose(new Vec(-.021f, .104f, -.111f), -54, -17,
            new Vec(4, 2, 3), new Vec(3, 7, -6));

    private HoeStroke() {
        super(HoeItem.STRIKE_TOTAL_TICKS, HoeItem.STRIKE_TOTAL_TICKS);
    }

    private static Frame pose(Vec shoulder, float pitch, float wrist, Vec arm, Vec body) {
        return new Frame(shoulder, ZERO, new Vec(wrist, 0, 0), arm, body, pitch);
    }

    // Move the working plane toward the furrow without turning the entire stroke across the body.
    static void faceFurrow(PoseStack pose, int side) {
        pose.translate(-side * .065f, -.036f, -.066f);
    }

    @Override
    Frame at(float tick, boolean contact) {
        float t = tick / duration;
        if (t < .28f) return REST.toward(LIFT, smooth(t / .28f));
        if (t < .51f) {
            float down = (t - .28f) / .23f;
            return drive(LIFT, BITE, down);
        }
        if (t < .74f) return BITE.toward(RAKE, smooth((t - .51f) / .23f));
        return RAKE.toward(REST, smooth((t - .74f) / .26f));
    }

    private static Frame braced(float charge) {
        int earned = (int) charge;
        float tension = earned + smooth((charge - earned - .55f) / .45f);
        return BRACE.toward(HIGH_BRACE, tension / (tension + 1.25f));
    }

    static Frame held(float ticks, float charge) {
        return raised(FarmToolMotion.hoeLift(ticks), charge);
    }

    static Frame raised(float lift, float charge) {
        if (lift < .24f) return REST.toward(GATHER, smooth(lift / .24f));
        if (lift < .72f) return GATHER.toward(WIND, smooth((lift - .24f) / .48f));
        return WIND.toward(braced(charge), smooth((lift - .72f) / .28f));
    }

    private static Frame drive(Frame start, Frame end, float down) {
        // The arm starts the drop. The cutting edge uncurls last and stops against the soil.
        float arm = down * down;
        Frame swung = start.toward(end, arm);
        Vec wrist = start.wrist().toward(end.wrist(), arm * down);
        return new Frame(swung.shoulder(), swung.forearm(), wrist, swung.arm(), swung.body(), swung.swingPitch());
    }

    static Frame release(float t, float lift, float charge) {
        if (t >= 1) return REST;
        Frame start = raised(lift, charge);
        if (t <= 0) return start;
        if (lift == 0) return INSTANCE.at(t * INSTANCE.duration, true);

        // A very early release completes only the missing pickup. Once braced, drive immediately.
        float pickup = 1 - smooth(lift / .55f);
        float readyAt = .28f * pickup;
        Frame ready = start.toward(LIFT, pickup);
        if (t < readyAt) return start.toward(ready, smooth(t / readyAt));

        float contactAt = .51f - .19f * lift;
        Frame bite = BITE.toward(DEEP_BITE, lift);
        if (t < contactAt) return drive(ready, bite, (t - readyAt) / (contactAt - readyAt));
        float pullAt = contactAt + .08f * lift;
        if (t < pullAt) return bite;
        Frame pull = RAKE.toward(PULL, lift);
        float clearAt = .74f - .02f * lift;
        if (t < clearAt) return bite.toward(pull, smooth((t - pullAt) / (clearAt - pullAt)));
        return pull.toward(REST, smooth((t - clearAt) / (1 - clearAt)));
    }

    @Override
    void orientWorldGrip(PoseStack pose, Frame frame, boolean left) {
        float pitch = frame.swingPitch() + frame.wrist().x() + frame.arm().x() * .42f;
        pitchAroundGrip(pose, pitch, -2, 2);
    }
}
