package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Outdoor takeoff before RobotBlastoff. The source integrates motion at 60 Hz in 64 px tiles. */
public final class MarildaLaunchCommand implements EventCommand {
    @Override public void start(EventPlayer player) {
        player.startActorMotion("robot", new Flight());
    }
    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }

    private static final class Flight implements EventCommand {
        private Mob robot;
        private Vec3 start;
        private int ticks;

        @Override public void start(EventPlayer player) {
            robot = player.getActor("robot");
            if (robot != null) start = robot.position();
        }

        @Override public void tick(EventPlayer player) {
            if (isComplete()) return;
            double frame = ++ticks * 3.0;
            double rise = frame * (frame + 1) * (.005 + (frame + 2) * .0001 / 6) / 64;
            robot.setPos(start.x, start.y + rise, start.z);
            if (ticks <= 84) {
                var random = robot.getRandom();
                for (int i = 0; i < 5; i++) {
                    double offset = random.nextDouble() - .5;
                    robot.level().addParticle(ParticleTypes.CLOUD, start.x + .8 * offset,
                            robot.getY() + .05, start.z + .25 * (random.nextDouble() - .5),
                            offset * .07, -.012 - .0007 * ticks, 0);
                }
            }
        }

        @Override public boolean isComplete() { return robot == null || robot.isRemoved() || ticks >= 135; }
    }
}
