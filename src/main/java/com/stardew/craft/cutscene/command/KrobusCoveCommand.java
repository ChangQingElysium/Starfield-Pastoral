package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.data.KrobusCove;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Client-only timing for the cove's water, the sea creature and its passenger. */
public final class KrobusCoveCommand implements EventCommand {
    private static final double WATERLINE = 59.89;
    private static final double SEAT = 7 / 16.0;
    private static final double[][] GLIMMERS = {
            {121.9,166.2}, {119.7,164.4}, {126.9,164.5},
            {128.3,166.9}, {116.9,168.3}, {124.4,170.3}
    };

    private final String action;
    private final Vec3 destination;
    private final int duration;
    private final String rider;
    private final double lift;
    private final boolean wake;
    private Mob actor;
    private Mob passenger;
    private Vec3 origin;
    private float startYaw;
    private int tick;
    private boolean ready;

    KrobusCoveCommand(String action, Vec3 destination, int duration, String rider, double lift, boolean wake) {
        this.action = action;
        this.destination = destination;
        this.duration = Math.max(1, duration);
        this.rider = rider;
        this.lift = lift;
        this.wake = wake;
    }

    @Override public void start(EventPlayer scene) {
        tick = 0;
        ready = false;
        actor = scene.getActor(action.equals("board") ? "krobus" : "sea_creature");
        passenger = rider.isEmpty() ? null : scene.getActor(rider);
        origin = actor == null ? destination : actor.position();
        startYaw = actor == null ? 0 : actor.getYRot();
    }

    @Override public void tick(EventPlayer scene) {
        tick++;
        switch (action) {
            case "await" -> {
                var mc = Minecraft.getInstance();
                ready = mc.level != null && mc.level.hasChunkAt(KrobusCove.PIER)
                        && mc.level.hasChunkAt(KrobusCove.WATER)
                        && mc.levelRenderer.isSectionCompiled(KrobusCove.PIER)
                        && mc.levelRenderer.isSectionCompiled(KrobusCove.WATER);
                if (!ready && tick >= duration) throw new IllegalStateException("Cove terrain has not arrived");
            }
            case "glimmers" -> glimmers();
            case "swim", "board" -> move();
            default -> throw new IllegalArgumentException("Unknown cove action: " + action);
        }
    }

    @Override public boolean isComplete() { return action.equals("await") ? ready : tick >= duration; }

    private void move() {
        if (actor == null) throw new IllegalStateException("Cove actor is missing: " + action);
        double part = Math.min(1, tick / (double)duration);
        double eased = part * part * (3 - 2 * part);
        double arc = Math.sin(part * Math.PI) * lift;
        var pos = origin.lerp(destination, eased).add(0, arc, 0);
        actor.setPos(pos);
        if (passenger != null) {
            var heading = destination.subtract(origin);
            var yaw = (float)Math.toDegrees(Math.atan2(-heading.x, heading.z));
            float turn = Mth.rotLerp(Math.min(1, tick / 16f), startYaw, yaw);
            face(actor, turn);
            passenger.setPos(pos.add(0, SEAT, 0));
            face(passenger, turn);
        }
        if (wake && tick % 4 == 0 && Minecraft.getInstance().level != null) {
            var level = Minecraft.getInstance().level;
            for (int side : new int[]{-1, 1}) {
                var trail = Vec3.directionFromRotation(0, actor.getYRot() + 90).scale(.58 * side);
                level.addParticle(ParticleTypes.FISHING, pos.x + trail.x, WATERLINE + .018,
                        pos.z + trail.z, 0, 0, 0);
            }
        }
    }

    private static void face(Mob actor, float yaw) {
        actor.setYRot(yaw);
        actor.setYBodyRot(yaw);
        actor.setYHeadRot(yaw);
    }

    private void glimmers() {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        for (int i = 0; i < GLIMMERS.length; i++) {
            if ((tick + i * 7) % 43 != 0) continue;
            double x = GLIMMERS[i][0];
            double z = GLIMMERS[i][1];
            level.addParticle(ParticleTypes.GLOW, x, WATERLINE - .29, z, .009, .006, -.019);
            level.addParticle(ParticleTypes.FISHING, x, WATERLINE + .018, z, 0, 0, 0);
        }
        if (tick % 20 == 10) level.addParticle(ParticleTypes.SPLASH,
                123.4, WATERLINE + .025, 161.22, .015, .014, 0);
    }
}
