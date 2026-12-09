package com.stardew.craft.client.tool;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.item.tool.ScytheItem;

/** Roll the hook down on the outside, draw the inside edge across the stems, then lift it clear. */
final class ScytheSweep extends MiningStroke {
    static final ScytheSweep INSTANCE = new ScytheSweep();
    static final float READY_TICK = 2.55f;
    private static final int END = ScytheItem.SWING_TICKS;

    private static final Track SHOULDER = new Track(
            key(0, 0, 0, 0), key(1.25f, .055f, .045f, .023f), key(READY_TICK, .031f, .139f, -.05f),
            key(3.55f, -.046f, .113f, -.098f), key(4.65f, -.161f, .103f, -.153f),
            key(5.75f, -.255f, .095f, -.167f), key(6.6f, -.212f, .084f, -.147f),
            key(8.2f, -.084f, .04f, -.068f), key(END, 0, 0, 0));

    // Lower the whole arm, then turn it across the body around the shoulder. Yaw carries the fist as well as the haft.
    private static final Track SWING = new Track(
            key(0, 0, 0, 0), key(1.2f, -5, -15, 0), key(READY_TICK, -30, -42, 0),
            key(3.3f, -37, -32, 0), key(4.55f, -39, 0, 0), key(5.7f, -36, 24, 0),
            key(6.45f, -30, 30, 0), key(7.65f, -11, 19, 0), key(9, 3, 9, 0), key(END, 0, 0, 0));
    private static final Track WRIST = new Track(
            key(0, 0, 0, 0), key(1.7f, -3, -5, 3), key(2.9f, -9, -7, 2),
            key(4.3f, -10, -6, 1), key(5.75f, -8, 5, -1), key(6.65f, 3, 6, -3),
            key(8.2f, 7, 6, 0), key(END, 0, 0, 0));

    private static final Track ARM = new Track(
            key(0, 0, 0, 0), key(1.5f, -19, -17, 6), key(2.85f, -22, -38, 11),
            key(4.55f, -29, 0, 1), key(5.85f, -24, 40, -9), key(6.65f, -19, 44, -10),
            key(8.4f, -7, 16, -4), key(END, 0, 0, 0));
    private static final Track BODY = new Track(
            key(0, 0, 0, 0), key(2.65f, -16, -14, -10), key(4.4f, 1, -7, -8),
            key(5.75f, 19, 9, -5), key(6.55f, 21, 13, -3), key(8.1f, 8, 5, -2), key(END, 0, 0, 0));

    private ScytheSweep() {
        super(END, END);
    }

    @Override
    Frame at(float tick, boolean contact) {
        var swing = SWING.sample(tick);
        return new Frame(SHOULDER.sample(tick), ZERO, WRIST.sample(tick), ARM.sample(tick),
                BODY.sample(tick), swing.x(), swing.y());
    }

    @Override
    void orientWorldGrip(PoseStack pose, Frame frame, boolean left) {
        // Both display transforms put the same handle pixel at (0,-2,2) in the native fist.
        float pitch = frame.arm().x() + frame.swingPitch() * 1.95f + frame.wrist().x() * .5f;
        pitchAroundGrip(pose, pitch, -2, 2);
    }
}
