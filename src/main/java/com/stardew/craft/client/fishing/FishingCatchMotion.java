package com.stardew.craft.client.fishing;

import com.stardew.craft.client.fishing.FishingHandView.Frame;
import com.stardew.craft.fishing.FishingPresentationPhase;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The fish and the receiving hand meet at one mouth anchor before moving together. */
final class FishingCatchMotion {
    static final float VIEW_SPAN = .62f;
    private static final Vector3f BELOW = new Vector3f(-10.3f,-22f,-11.6f);

    private final Frame idle;
    private final Frame lift;
    private final Frame park;

    FishingCatchMotion(Frame idle) {
        this.idle = idle;
        lift = fromIdle(10.85f,-4.9f,-15.45f, 22,-3,3, 18.33f,-23.2f,-7.2f);
        park = fromIdle(12.35f,-12.7f,-17.2f, -16,-15,-11, 19,-25.6f,-8.05f);
    }

    static boolean owns(FishingPresentationClient.State state) {
        return state.phase == FishingPresentationPhase.CATCH && state.fish && !state.idleClip();
    }

    Frame rod(FishingPresentationClient.State state, double t) {
        Frame from = state.catchEntry == null ? idle : state.catchEntry;
        if (t < .19) return gather(from, ease(t / .19));
        if (t < .49) {
            // The input winds the handle back. The elbow lifts before the tip follows through.
            return mix(gather(from,1), lift, ease((t-.19)/.30), ease((t-.216)/.274));
        }
        double cleared = state.catchTime() - .19;
        if (t < cleared) {
            return mix(lift, park, ease((t-.49)/(cleared-.49)), ease((t-.52)/(cleared-.52)));
        }
        return mix(park, idle, ease((t - state.hideTime()) / .38), ease((t - state.hideTime()) / .44));
    }

    private static Frame gather(Frame from, float load) {
        return new Frame(new Vector3f(from.grip()).add(.95f*load,-.76f*load,1.65f*load),
                new Vector3f(from.elbow()).add(.55f*load,-.35f*load,.7f*load),
                new Quaternionf().rotationX(-6*load*Mth.DEG_TO_RAD).mul(from.rod()));
    }

    static Vector3f mouth(FishingPresentationClient.State state, double t) {
        double age = t-state.catchTime();
        var at = new Vector3f(-5.60f,-.69f,-17.88f);
        if (age < 0) return at.add(-.72f*(float)Math.min(.25,-age), -.35f*(float)Math.min(.25,-age), 0);
        float land = weight(t,state), present = ease((age-.17)/.34), putAway = putAway(state,t);
        at.add(.37f*present, -1.52f*land+.55f*present, -.32f*land-.24f*present);
        return at.add(-3.45f*putAway,-20.2f*putAway,2.75f*putAway);
    }

    static float weight(double t, FishingPresentationClient.State state) {
        double age = t-state.catchTime();
        return ease(age/.095) * (1-ease((age-.095)/.255));
    }

    static float putAway(FishingPresentationClient.State state, double t) {
        return ease((t-state.hideTime()+.47)/.47);
    }

    /** Camera coordinates, so the lip and fingertips use the same presentation transform. */
    static Vector3f support(FishingPresentationClient.State state, double t) {
        if (t < .37 && state.catchReelGrip != null) {
            float leave = ease(t/.37);
            return new Vector3f(state.catchReelGrip).lerp(BELOW,leave)
                    .add(-1.32f*leave*(1-leave), .85f*leave*(1-leave), 0);
        }
        double age = t-state.catchTime();
        if (age >= 0) return fingers(mouth(state,t));
        float reach = ease((age+.47)/.47);
        return new Vector3f(BELOW).lerp(fingers(mouth(state,t)),reach)
                .add(-3.2f*reach*(1-reach),.82f*reach*(1-reach),-1.2f*reach*(1-reach));
    }

    private static Vector3f fingers(Vector3f mouth) {
        return mouth.add(-2.10f,.09f,-1.15f);
    }

    static float wristRoll(FishingPresentationClient.State state, double t) {
        double age = t-state.catchTime();
        float swing = weight(t,state) - .32f * ease((age-.14)/.15) * (1-ease((age-.29)/.18));
        return 1.78f + .14f*swing + .12f*putAway(state,t);
    }

    static Vector3f worldTarget(FishingPresentationClient.State state, FishingRigPose pose, String anchor, double t) {
        var target = pose.anchor(anchor);
        if (!owns(state)) return target;
        float land = weight(t,state);
        target.add(.12f*land, -1.25f*land, .27f*land);
        float stow = putAway(state,t);
        if (stow > 0) {
            var hip = FishingStroke.socket(pose,false).add(-2.15f,-9.2f,1.8f);
            target.lerp(hip,stow);
        }
        return target;
    }

    private Frame fromIdle(float x,float y,float z,float pitch,float yaw,float roll,float ex,float ey,float ez) {
        var rod = new Quaternionf().rotationY(yaw*Mth.DEG_TO_RAD).rotateX(pitch*Mth.DEG_TO_RAD)
                .rotateZ(roll*Mth.DEG_TO_RAD).mul(idle.rod());
        return new Frame(new Vector3f(x,y,z),new Vector3f(ex,ey,ez),rod);
    }

    private static Frame mix(Frame a,Frame b,float arm,float wrist) {
        return new Frame(new Vector3f(a.grip()).lerp(b.grip(),arm),
                new Vector3f(a.elbow()).lerp(b.elbow(),arm),new Quaternionf(a.rod()).slerp(b.rod(),wrist));
    }

    private static float ease(double t) {
        return FishingPresentationClient.smooth((float)t);
    }
}
