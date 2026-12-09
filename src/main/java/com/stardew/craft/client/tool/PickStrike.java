package com.stardew.craft.client.tool;

import com.mojang.blaze3d.vertex.PoseStack;

/** A steep mining stroke. The shoulder lifts the fist, then sends the working point down one narrow lane. */
final class PickStrike extends MiningStroke {
    private static final int END = 11;
    static final PickStrike INSTANCE = new PickStrike();

    private static final Track SHOULDER = new Track(
            key(0, 0, 0, 0), key(1, .015f, -.013f, .030f), key(2.55f, .018f, .078f, -.071f),
            key(3.4f, .010f, .10f, -.115f), key(4.05f, -.014f, .093f, -.15f),
            key(5.15f, -.074f, .12f, -.205f), key(5.65f, -.079f, .116f, -.203f),
            key(6.65f, -.061f, .101f, -.115f), key(8.4f, -.028f, .041f, .014f), key(END, 0, 0, 0));

    // Arm pitch and wrist flexion. The wrist lags the first part of the downswing, then seats the point.
    private static final Track FLEXION = new Track(
            key(0, 0, 0, 0), key(1, -4, 0, 0), key(2.65f, 16, 2, 0),
            key(3.4f, 19, 2, 0), key(3.85f, 17, 4, 0), key(4.45f, -5, 6, 0),
            key(5.15f, -41, -14, 0), key(5.6f, -42, -15, 0), key(6.4f, -34, -7, 0),
            key(7.35f, -20, 2, 0), key(9.25f, 3, 1, 0), key(END, 0, 0, 0));

    // World model: raise beside the temple, extend down in front of the boots, lift free.
    private static final Track ARM = new Track(
            key(0, 0, 0, 0), key(1.1f, -16, -4, 7), key(2.6f, -103, -8, -11),
            key(3.5f, -141, -13, -18), key(4.1f, -125, -11, -13),
            key(5.15f, -19, 4, 3), key(5.65f, -13, 5, 3), key(6.45f, -25, 5, 2),
            key(7.4f, -51, 2, 0), key(9.1f, -15, -2, 3), key(END, 0, 0, 0));
    private static final Track BODY = new Track(
            key(0, 0, 0, 0), key(1.8f, -5, -10, -7), key(3.5f, -8, -25, -15),
            key(5.3f, 6, 7, -11), key(6.3f, 5, 9, -9), key(8.2f, -2, -4, -3), key(END, 0, 0, 0));

    @Override
    Frame at(float tick, boolean contact) {
        Vec shoulder = SHOULDER.sample(tick), flexion = FLEXION.sample(tick), arm = ARM.sample(tick);
        float pitch = flexion.x();
        if (!contact) {
            // An unopposed arm passes through the strike, then brakes lower in the same vertical plane.
            float extra = FarmToolMotion.smooth((tick - 4.5f) / 1.35f) * (1 - FarmToolMotion.smooth((tick - 5.85f) / 2.7f));
            shoulder = shoulder.offset(-.026f, -.063f, -.014f, extra);
            pitch -= 11 * extra;
            arm = arm.offset(14, 0, 0, extra);
        }
        return new Frame(shoulder, ZERO, new Vec(flexion.y(), 0, 0), arm, BODY.sample(tick), pitch);
    }

    @Override
    void orientWorldGrip(PoseStack pose, Frame frame, boolean left) {
        // The pick model seats pixel (4.5,11.5) at the palm. Counter some of the shoulder lift
        // so the raised haft stays over the fist, then let the front tine drop on extension.
        pitchAroundGrip(pose, (frame.arm().x() + frame.swingPitch()) * .5f, -2, 2);
    }

    private PickStrike() {
        super(END, 7);
    }
}
