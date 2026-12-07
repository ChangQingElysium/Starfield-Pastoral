package com.stardew.craft.client.fishing;

import com.stardew.craft.fishing.FishingPresentationPhase;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** All distances are native model pixels. The same grip and reel drive both views. */
final class FishingStroke {
    static final float PALM_REACH = 8.5f;
    private static final String[] FLEX_SEGMENTS = {"rod_shaft_middle", "rod_shaft_upper", "rod_shaft_tip"};

    static void temperFlex(FishingRigPose pose) {
        for (String name : FLEX_SEGMENTS) {
            var channels = pose.channels[pose.index(name)];
            // Each segment inherits its parent's flex. Reduce the authored bend so the tip gives
            // under load while the rod still reads as a single implement through the release.
            for (int axis = 3; axis < 6; axis++) channels[axis] *= .24f;
        }
    }

    static Vector3f socket(FishingRigPose pose, boolean main) {
        return pose.skin[pose.index("torso")].transformPosition(new Vector3f(main ? 6 : -6, 22, 0));
    }

    static Vector3f reelPalm(FishingRigPose pose) {
        // All five reels put the knob on the crank X axis. Leave the palm's center outward of its cap.
        return pose.world[pose.index("rod_anchor_reel_handle")].transformPosition(new Vector3f(1.25f,.125f,0));
    }

    static Vector3f reelAxle(FishingRigPose pose) {
        return pose.world[pose.index("rod_crank")].transformDirection(new Vector3f(1,0,0)).normalize();
    }

    static void flexWithLine(FishingRigPose pose, FishingPresentationPhase phase, double t, FishingFightMotion.Load load) {
        float force = switch (phase) {
            case BITE -> .32f * FishingFightMotion.nibble(t);
            case HOOK -> .73f * FishingFightMotion.hookLoad(t);
            case MINIGAME -> load.tension * .22f + load.give * .63f + load.brace * .44f;
            default -> 0;
        };
        for (int i = 0; i < FLEX_SEGMENTS.length; i++) {
            pose.channels[pose.index(FLEX_SEGMENTS[i])][3] += (2.1f + i * 2.15f) * force;
        }
    }

    static void releaseLine(FishingRigPose pose, FishingPresentationPhase phase, double t) {
        if (phase != FishingPresentationPhase.FAIL) return;
        float rebound = FishingExitMotion.recoil(t);
        for (int i = 0; i < FLEX_SEGMENTS.length; i++) {
            pose.channels[pose.index(FLEX_SEGMENTS[i])][3] -= (1.65f + i * 1.75f) * rebound;
        }
    }

    private static float ease(double t) {
        return FishingPresentationClient.smooth((float)t);
    }

    private static float pulse(double t, double start, double peak, double end) {
        return ease((t-start)/(peak-start)) * (1-ease((t-peak)/(end-peak)));
    }

    /** Time the swing around the actual line release at .35 s and the short bite window. */
    static double clipTime(String clip, double t, double heldFor) {
        if (clip.equals("cast_release")) return FishingCastMotion.authoredReleaseTime(t, heldFor);
        if (clip.equals("hook_set") && t < .45) {
            if (t < .14) return .29 * ease(t / .14);
            return .29 + .16 * ease((t - .14) / .31);
        }
        return t;
    }

    static void place(FishingRigPose pose, FishingPresentationPhase phase, double t,
                      float crank, boolean hanging, boolean idle, double castHeldFor, FishingFightMotion.Load tension) {
        var grip = pose.anchor("rod_anchor_main_grip");
        var reach = new Vector3f(grip);
        float pitch = 0, roll = 0;
        switch (phase) {
            case CHARGE -> {
                float wind = ease(t/.43);
                reach.add(2.3f*wind, .9f*wind, 1.8f*wind);
                roll = -9*wind;
            }
            case CAST -> {
                float braced = .28f + .72f * ease(castHeldFor / .42);
                float load = braced * (1-ease((t-.11)/.24)), snap = pulse(t,.15,.35,.78);
                reach.add(2.3f*load-1.7f*snap, .9f*load-.85f*snap, 1.8f*load-3.2f*snap);
                pitch = -12*snap;
                roll = -9*load + 7*snap;
            }
            case BITE, HOOK -> {
                float set = phase == FishingPresentationPhase.BITE ? -.18f*FishingFightMotion.nibble(t)
                        : FishingFightMotion.hookLoad(t);
                reach.add(.75f*set, 2.5f*set, 1.65f*set);
                pitch = 13*set;
            }
            case MINIGAME -> {
                float give = tension.give, brace = tension.brace;
                reach.add(-.8f*give+.42f*brace, -1.2f*give+1.25f*brace, -2.8f*give+1.85f*brace);
                pitch = -10*give+8.5f*brace;
                roll = -2.7f*give+3.5f*brace;
            }
            case CATCH -> {
                float lift = idle ? 0 : pulse(t,.08,.52,1.32);
                reach.add(1.35f*lift,2*lift,1.1f*lift);
                pitch = 7*lift;
            }
            case FAIL -> {
                float recoil = FishingExitMotion.recoil(t);
                reach.add(.6f * recoil, 1.6f * recoil, 2.4f * recoil);
                pitch = 13 * recoil;
            }
            case RETRIEVE -> {
                float lift = pulse(t, .27, .66, 1.32);
                reach.add(.25f * lift, 1.2f * lift, .9f * lift);
                pitch = 6 * lift;
            }
            default -> {}
        }

        var turn = new Matrix4f().rotationZ(roll*Mth.DEG_TO_RAD).rotateX(pitch*Mth.DEG_TO_RAD);
        var right = socket(pose,true);
        var direction = new Vector3f(reach).sub(right);
        reach.set(right).add(direction.normalize(PALM_REACH));
        // On the crank both fixed-length arms must reach simultaneously. The two
        // reach spheres intersect in a circle. Choose its point nearest the intended cast.
        if (crank > 0) {
            var offset = turn.transformDirection(reelPalm(pose).sub(grip));
            var axis = socket(pose,false).sub(offset).sub(right);
            float span = axis.length();
            if (span > .001f && span < 2*PALM_REACH) {
                axis.div(span);
                var middle = new Vector3f(right).fma(span*.5f,axis);
                var radial = new Vector3f(reach).sub(middle);
                radial.fma(-radial.dot(axis),axis);
                if (radial.lengthSquared() > .0001f) {
                    float radius = (float)Math.sqrt(PALM_REACH*PALM_REACH-span*span*.25f);
                    reach.lerp(middle.add(radial.normalize(radius)),crank);
                    reach.sub(right).normalize(PALM_REACH).add(right);
                }
            }
        }
        var delta = new Matrix4f().translation(reach).mul(turn).translate(-grip.x,-grip.y,-grip.z);
        pose.moveBranch("rod_rod",delta);
        if (hanging) pose.moveBranch("rod_stowed_tackle",delta);
    }

    private FishingStroke() {}
}
