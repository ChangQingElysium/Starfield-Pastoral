package com.stardew.craft.client.npcnative;

/** Walking phase with movement detection kept separate from the authored animation cadence. */
public final class NativeWalkClock {
    public record Sample(double phase, double weight) {}
    private final double playbackRate;
    private double lastRenderTime;
    private double lastTime=Double.NaN, lastX, lastZ, phase=.3, blend, lastMoved=Double.NEGATIVE_INFINITY;

    public NativeWalkClock(NativeNpcModel.Profile profile) {
        // Preserve slower authored cadences. One presentation second advances at most one clip second.
        var gait = profile.gait();
        playbackRate = gait == null ? 1.0 : Math.min(1.0, gait.previewSpeed() / profile.walkStride());
    }

    public Sample sample(double time,double x,double z,boolean active) {
        return sample(time, time, x, z, active);
    }

    public Sample sample(double time, double renderTime, double x, double z, boolean active) {
        double dt=time-lastTime, distance=Math.hypot(x-lastX,z-lastZ);
        double presentationDelta = Math.max(0, renderTime - lastRenderTime);
        lastRenderTime = renderTime;
        if(Double.isNaN(lastTime) || dt<0 || dt>.5 || distance>2) {
            lastTime=time;lastX=x;lastZ=z;phase=.3;blend=0;lastMoved=Double.NEGATIVE_INFINITY;
            return new Sample(phase,0);
        }
        if(dt==0)return result(); // Multiple render passes must not advance the animation.
        boolean moved=active && distance/dt>.025;
        if(moved) {
            if(blend==0)phase=.3; // Start near passing, not with both legs already stretched apart.
            // A client catching up several ticks in one frame must not hurry the legs.
            phase += Math.min(dt, presentationDelta) * playbackRate;
            lastMoved=time;
        }
        boolean walking=active && time-lastMoved<.08;
        blend=walking?Math.min(1,blend+dt/.18):Math.max(0,blend-dt/.22);
        lastTime=time;lastX=x;lastZ=z;
        return result();
    }

    private Sample result() { return new Sample(phase,blend*blend*(3-2*blend)); }
}
