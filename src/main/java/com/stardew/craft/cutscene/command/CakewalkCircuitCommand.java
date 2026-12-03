package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.world.phys.Vec3;

/** Town/6184644 advances the eight dancers together, including while a dialogue is open. */
public final class CakewalkCircuitCommand implements EventCommand {
    private static final String MOTION = "haley_cakewalk_ring";
    private static final String[] DANCERS = {"marnie", "caroline", "emily", "jodi", "jas", "vincent", "pam", "clint"};
    private static final int STEP_TICKS = 18;
    private final boolean whistle;
    private Circuit circuit;

    public CakewalkCircuitCommand(boolean whistle) {
        this.whistle = whistle;
    }

    @Override public void start(EventPlayer player) {
        if (!whistle) {
            player.startActorMotion(MOTION, new Circuit());
        } else if (player.actorMotion(MOTION) instanceof Circuit moving) {
            circuit = moving;
            circuit.finishStep = true;
        }
    }

    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return circuit == null || circuit.isComplete(); }

    private static final class Circuit implements EventCommand {
        private final EventActorEntity[] walkers = new EventActorEntity[DANCERS.length];
        private final Vec3[] squares = new Vec3[DANCERS.length];
        private int step, elapsed;
        private boolean finishStep, done;

        @Override public void start(EventPlayer player) {
            for (int i = 0; i < DANCERS.length; i++) {
                if (!(player.getActor(DANCERS[i]) instanceof EventActorEntity actor)) {
                    done = true;
                    return;
                }
                walkers[i] = actor;
                squares[i] = actor.position();
            }
        }

        @Override public void tick(EventPlayer player) {
            double progress = ++elapsed / (double) STEP_TICKS;
            for (int i = 0; i < walkers.length; i++) {
                int current = (step + i) % squares.length;
                Vec3 start = squares[current], end = squares[(current + 1) % squares.length];
                var actor = walkers[i];
                float yaw = (float) Math.toDegrees(Math.atan2(start.x - end.x, end.z - start.z));
                actor.setYRot(yaw);
                actor.setYBodyRot(yaw);
                actor.setYHeadRot(yaw);
                actor.setWalking(true);
                actor.setPos(start.lerp(end, progress));
            }
            if (elapsed == STEP_TICKS) {
                elapsed = 0;
                step = (step + 1) % squares.length;
                if (finishStep) {
                    for (var actor : walkers) actor.stopWalking();
                    done = true;
                }
            }
        }

        @Override public boolean isComplete() { return done; }
    }
}
