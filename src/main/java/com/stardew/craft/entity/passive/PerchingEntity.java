package com.stardew.craft.entity.passive;

import com.stardew.craft.entity.passive.PerchFlightPath.Leg;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Server-controlled movement between reserved landing spots, with client interpolation. */
public abstract class PerchingEntity extends Entity {
    protected enum FlightMotion { TAKEOFF, FLAP, GLIDE, LAND }
    private List<Leg> flight = List.of();
    private int segment;
    private double distance, speed, travelled, total;
    private long departed;

    protected PerchingEntity(EntityType<?> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    protected abstract boolean flightClear(ServerLevel level, Vec3 pos);
    protected abstract void flightMotion(FlightMotion motion);
    protected abstract void landed();
    protected abstract void perchedTick(ServerLevel level);

    protected final void takeOff(List<Leg> path) {
        flight = path;
        segment = 0;
        distance = speed = travelled = 0;
        total = flight.stream().mapToDouble(Leg::length).sum();
        departed = level().getGameTime();
        flightMotion(FlightMotion.TAKEOFF);
    }

    private Vec3 clientTarget;
    private float clientYaw;
    private int lerpTicks;

    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        if (!level().isClientSide() || position().distanceToSqr(x, y, z) > 9) {
            super.lerpTo(x, y, z, yaw, pitch, steps, teleport);
            clientTarget = null;
            return;
        }
        clientTarget = new Vec3(x, y, z);
        clientYaw = yaw;
        lerpTicks = com.stardew.craft.port.PortJava.clamp(steps, 1, 3);
    }

    @Override public final void tick() {
        super.tick();
        if (level() instanceof ServerLevel level) {
            if (flight.isEmpty()) perchedTick(level);
            else fly(level);
        } else if (clientTarget != null) {
            setPos(position().lerp(clientTarget, 1.0 / lerpTicks));
            setYRot(Mth.rotLerp(1.0F / lerpTicks, getYRot(), clientYaw));
            if (--lerpTicks == 0) clientTarget = null;
        }
    }

    private void fly(ServerLevel level) {
        Leg leg = flight.get(segment);
        boolean last = segment + 1 == flight.size();
        double remaining = total - travelled;
        // Three source frames per server tick, accelerating to five display pixels per frame.
        for (int frame = 0; frame < 3 && remaining > 0; frame++) {
            speed = remaining > 20.0 / 64 ? Math.min(5.0 / 64, speed + .5 / 64)
                    : Math.max(1.0 / 64, Math.min(remaining * .25, speed));
            double advance = Math.min(speed, leg.length() - distance);
            distance += advance;
            travelled += advance;
            remaining = total - travelled;
            if (distance >= leg.length() - 1e-7) break;
        }
        Vec3 pos = leg.point(Math.min(1, distance / leg.length()));
        if (!flightClear(level, pos)) {
            discard();
            return;
        }
        Vec3 heading = leg.end().subtract(leg.start());
        if (heading.horizontalDistanceSqr() > 0) setYRot((float) Math.toDegrees(Math.atan2(-heading.x, heading.z)));
        setPos(pos);
        if (distance >= leg.length() - 1e-7) {
            if (last) {
                flight = List.of();
                landed();
            } else {
                segment++;
                distance = 0;
            }
        } else if (last && remaining < 1.05) {
            flightMotion(FlightMotion.LAND);
        } else if (level.getGameTime() - departed >= 5) {
            flightMotion(travelled / total > .75 ? FlightMotion.GLIDE : FlightMotion.FLAP);
        }
    }
}
