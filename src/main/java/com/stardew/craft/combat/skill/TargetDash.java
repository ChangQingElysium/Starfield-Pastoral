package com.stardew.craft.combat.skill;

import com.stardew.craft.combat.skill.runtime.SkillInstance;
import com.stardew.craft.combat.skill.runtime.SkillTickResult;
import java.util.EnumSet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * A targeted dash skill that really travels: each leg rides the shared {@link DashMovementTracker}, and what the skill
 * used to do after a teleport runs when the leg arrives. A leg arrives on contact with the target or at its end point;
 * an arrival may hand over the next leg. The handler keeps this as its execution state, calls {@link #tick} from its
 * own tick and {@link #abort} from finish.
 */
public final class TargetDash implements SkillInstance.ExecutionState {
    /** Travel speed of every leg, in blocks per tick. */
    public static final double SPEED = 1.6;
    /** Distance from a leg's end point that counts as arrived, so the arrival is not a tick late. */
    public static final double ARRIVED = 0.45;
    /** Leg length limit in ticks, whatever the distance. */
    public static final int MAX_LEG_TICKS = 6;
    /** No contact stop: the leg runs to its end point. */
    public static final double NO_CONTACT = Double.NaN;

    /** What happens on arriving: the old post-teleport work. Returns the next leg, or null when the dash is over. */
    @FunctionalInterface
    public interface Arrival {
        Leg arrive(Player player, long now);
    }

    /**
     * One leg to {@code end}. With a {@code contactReach}, the leg also arrives as soon as the target is within that
     * distance beyond its half width.
     */
    public record Leg(Vec3 end, double contactReach, Arrival onArrive) {}

    private final LivingEntity target;
    private Leg leg;
    private long legStart;
    private int legTicks;
    private DashMovementTracker.Handle movement;
    private boolean done;

    public TargetDash(LivingEntity target) {
        this.target = target;
    }

    public LivingEntity target() {
        return target;
    }

    /** Starts the first leg; call from the committed effect. */
    public void go(Player player, long now, Leg first) {
        start(player, now, first);
    }

    public SkillTickResult tick(Player player, long now) {
        if (done || leg == null) {
            return SkillTickResult.COMPLETE;
        }
        boolean targetValid = target.isAlive() && !target.isRemoved() && target.level() == player.level();
        if (!targetValid) {
            land(player);
            done = true;
            return SkillTickResult.COMPLETE;
        }
        boolean timedOut = now - legStart > legTicks + 3;
        boolean contact = !Double.isNaN(leg.contactReach())
                && horizontalDistance(player.position(), target.position())
                <= target.getBbWidth() * 0.5 + leg.contactReach();
        boolean atEnd = horizontalDistance(player.position(), leg.end()) < ARRIVED
                || !DashMovementTracker.isActive(movement);
        if (!timedOut && !contact && !atEnd) {
            return SkillTickResult.CONTINUE;
        }
        land(player);
        face(player, target);
        Leg next = leg.onArrive().arrive(player, now);
        if (next == null) {
            done = true;
            return SkillTickResult.COMPLETE;
        }
        start(player, now, next);
        return SkillTickResult.CONTINUE;
    }

    /** Stops the current leg when the skill ends any other way than completing. */
    public void abort(Player player) {
        if (!done && player instanceof ServerPlayer serverPlayer) {
            DashMovementTracker.cancel(serverPlayer, movement);
        }
        done = true;
    }

    private void start(Player player, long now, Leg next) {
        leg = next;
        legStart = now;
        movement = null;
        Vec3 from = player.position();
        legTicks = ticksFor(from, next.end());
        if (player instanceof ServerPlayer serverPlayer) {
            // The shared client dash moves on all but its last tick at distance/ticks per tick, so it stops one step
            // short; aim one step further over one more tick so the steps that do run reach the real end.
            Vec3 aim = from.add(next.end().subtract(from).scale((legTicks + 1) / (double) legTicks));
            movement = DashMovementTracker.startExact(serverPlayer, now, aim, legTicks + 1);
        }
    }

    /** Ticks a leg takes at {@link #SPEED}, at least one. */
    public static int ticksFor(Vec3 from, Vec3 to) {
        return Mth.clamp((int) Math.ceil(horizontalDistance(from, to) / SPEED), 1, MAX_LEG_TICKS);
    }

    /** Ends the current leg dead still: the dash leaves its last step of velocity, which would slide on. */
    private void land(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            DashMovementTracker.cancel(serverPlayer, movement);
        }
        player.setDeltaMovement(0.0, player.getDeltaMovement().y, 0.0);
        player.hurtMarked = true;
    }

    /**
     * Turns the player, camera included, to the target. Entity tracking alone does not turn the caster's own camera.
     * The server takes absolute coordinates; the relative flags send them as zero offsets, so the client keeps the dash
     * it is predicting.
     */
    public static void face(Player player, LivingEntity target) {
        Vec3 toTarget = target.position().subtract(player.position());
        if (toTarget.horizontalDistanceSqr() <= 0.01) {
            return;
        }
        float yaw = (float) (Math.atan2(-toTarget.x, toTarget.z) * (180.0 / Math.PI));
        player.setYRot(yaw);
        player.setYHeadRot(yaw);
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.connection.teleport(player.getX(), player.getY(), player.getZ(), yaw, player.getXRot(),
                    EnumSet.of(RelativeMovement.X, RelativeMovement.Y, RelativeMovement.Z));
        }
    }

    private static double horizontalDistance(Vec3 a, Vec3 b) {
        double dx = a.x - b.x;
        double dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }
}
