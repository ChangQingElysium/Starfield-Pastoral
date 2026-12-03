package com.stardew.craft.gingerisland;

import com.stardew.craft.model.ModelAnimation;

/** Source event order with approved 3D grasp and stationary start/stop poses. Units are seconds. */
public final class BananaShrineMotion {
    public static final double STRIDE = 6.9230769230769225 / 16;
    public static final double WALK_START = 1.4, WALK_END = WALK_START + 10 * .8;
    public static final double GRAB = WALK_END + 1, EAT = GRAB + 1.8, AFTER_EAT = EAT + 3, REWARD = AFTER_EAT + 1;
    public static final double HANDOFF = GRAB + .55, WALNUTS = REWARD + .26;
    public static final double RETURN_START = REWARD + 1, RETURN_WALK = RETURN_START + .4,
            RETURN_STOP = RETURN_WALK + 8 * .4, END = RETURN_STOP + .4;
    public record Pose(ModelAnimation animation, double distance, boolean actorVisible, boolean offeringVisible) {}

    private BananaShrineMotion() {}

    public static Pose sample(double t) {
        String clip; double at; double distance = 0;
        if (t < 1) { clip="idle"; at=0; distance=10*STRIDE; }
        else if (t < WALK_START) { clip="approach_start"; at=t-1; distance=10*STRIDE; }
        else if (t < WALK_END) {
            clip="approach_walk"; double cycles=(t-WALK_START)/(WALK_END-WALK_START)*10;
            at=(cycles%1)*.8; distance=(10-cycles)*STRIDE;
        } else if (t < WALK_END+.4) { clip="approach_stop"; at=t-WALK_END; }
        else if (t < GRAB) { clip="idle"; at=t-WALK_END-.4; }
        else if (t < EAT) { clip="grab_banana"; at=t-GRAB; }
        else if (t < AFTER_EAT) { clip="eat"; at=t-EAT; }
        else if (t < REWARD) { clip="after_eat"; at=t-AFTER_EAT; }
        else if (t < RETURN_START) { clip="reward"; at=t-REWARD; }
        else if (t < RETURN_WALK) { clip="return_start"; at=t-RETURN_START; }
        else if (t < RETURN_STOP) {
            clip="return_walk"; double cycles=(t-RETURN_WALK)/(RETURN_STOP-RETURN_WALK)*8;
            at=(cycles%1)*.4; distance=cycles*STRIDE;
        } else { clip="return_stop"; at=Math.min(.4,Math.max(0,t-RETURN_STOP)); distance=8*STRIDE; }
        return new Pose(ModelAnimation.at("animation.gorilla."+clip,Math.max(0,at)),distance,
                t>=1 && t<END,t>=0 && t<HANDOFF);
    }
}
