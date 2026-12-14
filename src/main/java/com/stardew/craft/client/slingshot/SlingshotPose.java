package com.stardew.craft.client.slingshot;

import com.stardew.craft.item.weapon.SlingshotItem;

/** The frame has weight and settles more slowly than the released leather pouch. */
public record SlingshotPose(float draw, float aim, float kick) {
    public static final SlingshotPose REST = new SlingshotPose(0, 0, 0);
    static final int RECOVERY_TICKS = 6;

    public static SlingshotPose drawing(float ticks) {
        float draw = smooth(ticks / SlingshotItem.CHARGE_TICKS);
        return new SlingshotPose(draw, smooth(ticks / 4), 0);
    }

    public static SlingshotPose released(float ticksDrawn, float elapsed) {
        if (elapsed >= RECOVERY_TICKS) return REST;
        var start = drawing(ticksDrawn);
        float aim = start.aim * (1 - smooth(elapsed / RECOVERY_TICKS));
        if (ticksDrawn < SlingshotItem.CHARGE_TICKS) {
            // An early release never launches ammunition. Ease the band back to rest.
            return new SlingshotPose(start.draw * (1 - smooth(elapsed / 3)), aim, 0);
        }
        float draw = 1 - smooth(elapsed / 1.05f);
        float bounce = Math.max(0, (elapsed - 1.05f) / 3.6f);
        if (bounce < 1) draw -= .19f * (float) Math.sin(2 * Math.PI * bounce) * (1 - bounce) * (1 - bounce);
        float kick = smooth(elapsed / .95f) * (1 - smooth((elapsed - .95f) / 3.6f));
        return new SlingshotPose(draw, aim, kick);
    }

    private static float smooth(float value) {
        float t = com.stardew.craft.port.PortJava.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
