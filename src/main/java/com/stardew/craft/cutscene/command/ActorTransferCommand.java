package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Short authored transfer between nearby supports, e.g. from a sill or onto a pillow. */
public final class ActorTransferCommand implements EventCommand {
    private final String actorTag;
    private final Vec3 destination;
    private final int duration;
    private final double lift;
    private Mob actor;
    private Vec3 start;
    private int elapsed;

    public ActorTransferCommand(String actorTag, Vec3 destination, int duration, double lift) {
        this.actorTag = actorTag;
        this.destination = destination;
        this.duration = Math.max(1, duration);
        this.lift = lift;
    }

    @Override public void start(EventPlayer player) {
        actor = player.getActor(actorTag);
        if (actor == null) return;
        start = actor.position();
        elapsed = 0;
        if (start.distanceTo(destination) > 2.5) {
            throw new IllegalArgumentException("Actor transfer is outside reach for " + actorTag + " at " + start);
        }
        if (actor instanceof net.minecraft.world.entity.animal.frog.Frog frog) frog.setPose(net.minecraft.world.entity.Pose.LONG_JUMPING);
    }

    @Override public void tick(EventPlayer player) {
        if (isComplete()) return;
        double t = ++elapsed / (double) duration;
        double smooth = t * t * (3 - 2 * t);
        actor.setPos(start.lerp(destination, smooth).add(0, 4 * lift * t * (1 - t), 0));
        if (elapsed == duration && actor instanceof net.minecraft.world.entity.animal.frog.Frog frog) frog.setPose(net.minecraft.world.entity.Pose.STANDING);
    }

    @Override public boolean isComplete() {
        return actor == null || elapsed >= duration;
    }
}
