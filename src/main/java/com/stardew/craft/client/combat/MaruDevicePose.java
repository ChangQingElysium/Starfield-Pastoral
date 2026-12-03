package com.stardew.craft.client.combat;

import com.stardew.craft.client.combat.CombatCollapsePose.Frame;
import com.stardew.craft.client.combat.CombatCollapsePose.Rotation;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;

/** Farmer frames 15, 35, 94 and 5 in ScienceHouse/9, fitted to the physical door and device. */
final class MaruDevicePose {
    private static final Rotation REST = new Rotation(0, 0, 0);
    private static Rotation arm(float pitch, float yaw, float roll) { return new Rotation(pitch, yaw, roll); }
    private static final Frame KNOCK = new Frame(0, 0, 0, REST, REST, arm(-38, 2, 4),
            REST, REST, 0, -54, 0, 0);
    private static final Frame STRIKE = new Frame(0, 0, 0, REST, REST, arm(-53, 2, 3),
            REST, REST, 0, -36, 0, 0);
    private static final Frame CONTACT = new Frame(-22, 0, .12F, arm(-2, -5, 2), arm(6, 1, -6), arm(-49, -3, 2),
            arm(-36, 0, -2), arm(-25, 0, 1), -13, -8, 45, 39);
    private static final Frame SHOCK = new Frame(7, -3, -.04F, arm(-20, 0, 3), arm(-45, 0, -37), arm(-63, 4, 30),
            arm(-17, 0, -4), arm(-26, 0, 3), -53, -66, 28, 42);
    private static final Frame BURN = new Frame(-5, 0, .02F, arm(18, 11, 2), arm(-22, 12, -4), arm(-41, -8, 3),
            REST, REST, -55, -39, 0, 0);

    static Frame sample(EventPlayerActorEntity actor, float partial) {
        float t = actor.devicePoseAge(partial);
        return switch (actor.devicePose()) {
            case NONE -> null;
            case SKYWARD -> CombatCollapsePose.STANDING.mix(new Frame(0, 0, 0, arm(-26, 0, 0),
                    REST, REST, REST, REST, 0, 0, 0, 0), smooth(t / 10));
            case KISS -> kiss(smooth(t / 8));
            case LADDER -> {
                float reach = (float)Math.cos(t * Math.PI / 9.6);
                yield new Frame(0, 0, 0, arm(8, 0, 0), arm(-83 - 24*reach, 0, -6),
                        arm(-83 + 24*reach, 0, 6), arm(-18 + 14*reach, 0, -2),
                        arm(-18 - 14*reach, 0, 2), -29 + 14*reach, -29 - 14*reach, 29 - 16*reach, 29 + 16*reach);
            }
            case KNOCK -> {
                if (t >= 16) yield null;
                float tap = switch ((int)t) {
                    case 0, 1, 5, 6, 10, 11 -> .95F;
                    default -> .2F;
                };
                yield CombatCollapsePose.STANDING.mix(KNOCK.mix(STRIKE, tap), smooth(Math.min(t / 2, (16 - t) / 4)));
            }
            case CONTACT -> CombatCollapsePose.STANDING.mix(CONTACT, smooth(t / 9));
            case SHOCK -> CONTACT.mix(SHOCK, smooth(t / 2));
            case BURN -> SHOCK.mix(BURN, smooth(t / 6));
            case HEALED -> t < 10 ? BURN.mix(CombatCollapsePose.STANDING, smooth(t / 10)) : null;
        };
    }

    static Frame kiss(float weight) {
        return CombatCollapsePose.STANDING.mix(new Frame(-2, 0, 0, arm(5, -7, 7),
                arm(-3, 0, -4), arm(-9, 0, 2), REST, REST, -7, -14, 0, 0), weight);
    }

    private static float smooth(float t) {
        t = com.stardew.craft.port.PortJava.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
