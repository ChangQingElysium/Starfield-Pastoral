package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Move a floating scene actor at its authored immersion depth, following the actual water surface. */
public final class SwimActorCommand implements EventCommand {
    private final String tag;
    private final Vec3 end;
    private final int duration;
    private Mob actor;
    private Vec3 start;
    private int elapsed;

    public SwimActorCommand(String tag, Vec3 end, int ticks) {
        this.tag = tag;
        this.end = end;
        this.duration = Math.max(1, ticks);
    }

    @Override public void start(EventPlayer scene) {
        actor = scene.getActor(tag);
        if (actor == null) throw new IllegalStateException("Missing swimmer " + tag);
        start = actor.position();
        elapsed = 0;
    }

    @Override public void tick(EventPlayer scene) {
        double t = ++elapsed / (double) duration;
        Vec3 p = start.lerp(end, t * t * (3 - 2 * t));
        var surface = BlockPos.containing(p.x, p.y + 1, p.z);
        var fluid = actor.level().getFluidState(surface);
        if (!fluid.is(FluidTags.WATER)) throw new IllegalStateException("Swim route leaves water at " + surface);
        actor.setPos(p);
        if (elapsed % 9 == 4 && end.distanceToSqr(start) > .25) {
            double y = surface.getY() + fluid.getHeight(actor.level(), surface);
            actor.level().addParticle(ParticleTypes.FISHING, p.x, y, p.z, 0, 0, 0);
        }
    }

    @Override public boolean isComplete() { return elapsed >= duration; }
}
