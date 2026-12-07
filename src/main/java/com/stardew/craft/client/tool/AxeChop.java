package com.stardew.craft.client.tool;

import com.mojang.blaze3d.vertex.PoseStack;

/** A one-handed cross-body chop. Authored in client ticks for the right hand, mirrored at draw time. */
final class AxeChop extends MiningStroke {
    private static final int END = 11;
    static final AxeChop INSTANCE = new AxeChop();

    // Shoulder travel in camera space. The fist is a fixed distance along the rigid skin arm.
    private static final Track SHOULDER = new Track(
            key(0, 0, 0, 0), key(1.25f, .065f, -.018f, .038f), key(2.8f, .055f, .108f, -.04f),
            key(3.5f, .032f, .155f, -.085f), key(4.25f, -.087f, .15f, -.158f),
            key(5.15f, -.235f, .084f, -.20f), key(5.85f, -.24f, .075f, -.195f),
            key(7.05f, -.144f, .017f, -.082f), key(8.9f, .025f, -.032f, .012f), key(END, 0, 0, 0));
    // Pitch, forearm twist and lateral sweep around the upper end of the arm, in degrees from rest.
    private static final Track FOREARM = new Track(
            key(0, 0, 0, 0), key(1.1f, 3, 3, -5), key(2.55f, 9, 20, -30),
            key(3.45f, 11, 32, -39), key(4.0f, 8, 35, -24), key(4.55f, -4, 34, 5),
            key(5.15f, -19, 30, 33), key(5.85f, -19, 30, 34),
            key(6.9f, -10, 19, 28), key(8.5f, 1, 7, 14), key(9.8f, 2, -1, -2), key(END, 0, 0, 0));
    // Local haft adjustment only. Most blade travel already comes from the shoulder and arm.
    private static final Track WRIST = new Track(
            key(0, 0, 0, 0), key(2.8f, 1, 1, -2), key(3.65f, 1, 1, -3),
            key(4.35f, 2, -1, -6), key(5.2f, -5, 0, 5), key(5.9f, -4, 0, 5),
            key(7, -1, 2, 3), key(9, 1, 0, -1), key(END, 0, 0, 0));

    // Third-person rotations are added around the model's shoulder in degrees. The free arm
    // opens for balance during the lift, then folds back in as the torso turns through the cut.
    private static final Track ARM = new Track(
            key(0, 0, 0, 0), key(1.2f, -24, -12, 17), key(2.85f, -110, -31, -18),
            key(3.55f, -125, -33, -28), key(4.25f, -104, -13, -14), key(4.95f, -57, 17, -7),
            key(5.9f, -52, 19, -9), key(6.8f, -55, 16, -7), key(8.6f, -20, 0, 8), key(END, 0, 0, 0));
    // Torso yaw, empty arm pitch, empty arm roll.
    private static final Track BODY = new Track(
            key(0, 0, 0, 0), key(1.4f, -16, -4, -14), key(2.8f, -24, -17, -22),
            key(3.65f, -12, -20, -19), key(4.95f, 20, 8, -8),
            key(5.65f, 24, 14, -6), key(7.0f, 12, 8, -4), key(9, -3, -2, -2), key(END, 0, 0, 0));

    // A miss carries past the contact pose before the arm brakes. No impact freeze in mid-air.
    private static final Track MISS = new Track(key(0, 0, 0, 0), key(4.55f, 0, 0, 0),
            key(5.1f, .40f, 0, 0), key(5.85f, 1, 0, 0), key(6.75f, .92f, 0, 0), key(9, 0, 0, 0));

    @Override
    Frame at(float tick, boolean contact) {
        Vec shoulder = SHOULDER.sample(tick), forearm = FOREARM.sample(tick), wrist = WRIST.sample(tick);
        Vec arm = ARM.sample(tick), body = BODY.sample(tick);
        if (!contact) {
            float miss = MISS.sample(tick).x();
            shoulder = shoulder.offset(-.08f, -.045f, -.025f, miss);
            forearm = forearm.offset(4, -6, 18, miss);
            wrist = wrist.offset(-2, 0, 3, miss);
            arm = arm.offset(18, 11, -14, miss);
            body = body.offset(8, 4, 0, miss);
        }
        return new Frame(shoulder, forearm, wrist, arm, body);
    }

    @Override
    void orientWorldGrip(PoseStack pose, Frame frame, boolean left) {
        float sweep = frame.forearm().z();
        float angle = (sweep < 0 ? sweep * .28f : -sweep) - frame.wrist().z() * .4f;
        pitchAroundGrip(pose, angle, left ? -.04f : .41f, left ? 2.23f : 1.41f);
    }

    private AxeChop() {
        super(END, 7);
    }
}
