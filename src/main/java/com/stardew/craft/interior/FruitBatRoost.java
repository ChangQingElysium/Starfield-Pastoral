package com.stardew.craft.interior;

import com.stardew.craft.sound.ModSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A presentation shared by the visitors to one fruit cave. Paths use local cave coordinates. */
public final class FruitBatRoost extends Entity {
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(FruitBatRoost.class, EntityDataSerializers.LONG);
    private static final int MAX_FLIGHT = 66;
    private static final double STRAIGHT_CHANCE = 1 - Math.pow(1 - .002, 3);
    private static final double EDGE_CHANCE = 1 - Math.pow(1 - .005, 3);
    private final List<Flight> flights = new ArrayList<>();
    private long lastTick = -1;

    public record Flight(long start, boolean straight, boolean fromLeft, double x, int across, int climb, boolean calls, int duration) {
        static Flight create(long tick, boolean straight, boolean left, double x, int across, int climb, boolean calls) {
            var path = new Flight(tick,straight,left,x,across,climb,calls,MAX_FLIGHT);
            int end = 0;
            while (end < MAX_FLIGHT && path.visible(path.at(end))) end++;
            return new Flight(tick,straight,left,x,across,climb,calls,end);
        }
        public Vec3 at(double age) {
            double frames = 3 * age;
            if (straight) return new Vec3(x + Math.sin(age * Math.PI / 20), 5.15 + .018 * age, 12.65 - 8 * frames / 64);
            double side = across * frames / 64;
            return new Vec3(fromLeft ? 4.3 + side : 12.65 - side, 5.3 + .028 * age,
                    10.25 + (climb * frames - .05 * frames * (frames - 1)) / 64);
        }
        public boolean visible(Vec3 p) {
            return p.x >= 4.25 && p.x <= 12.7 && p.z >= 6.45 && p.z <= 12.8;
        }
    }

    public FruitBatRoost(EntityType<?> type, Level level) { super(type, level); setNoGravity(true); }
    public void arrive(BlockPos origin) {
        setPos(origin.getX(), origin.getY(), origin.getZ());
        entityData.set(START, level().getGameTime());
    }
    public List<Flight> flights() { return flights; }
    public long sceneStart() { return entityData.get(START); }
    @Override protected void defineSynchedData(SynchedEntityData.Builder data) { data.define(START, -1L); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    static Flight roll(long seed, long time) {
        var random = RandomSource.create(seed ^ Mth.getSeed((int)time, (int)(time >>> 32), 9737));
        if (random.nextDouble() < STRAIGHT_CHANCE)
            return Flight.create(time, true, false, 6.4 + random.nextDouble() * 4, 0, 0, random.nextFloat() < .15);
        if (random.nextDouble() < EDGE_CHANCE)
            return Flight.create(time, false, random.nextBoolean(), 0, 1 + random.nextInt(7), 3 + random.nextInt(4), false);
        return null;
    }

    @Override public void tick() {
        super.tick();
        long now = level().getGameTime(), start = sceneStart();
        if (start < 0 || lastTick == now) return;
        long seed = Mth.getSeed(blockPosition()) ^ start;
        // Reconstruct already-visible flights for a late client or a skipped tick.
        for (long t = Math.max(start, Math.max(lastTick + 1, now - MAX_FLIGHT)); t <= now; t++) {
            var flight = roll(seed, t);
            if (flight != null) flights.add(flight);
        }
        lastTick = now;
        flights.removeIf(f -> now - f.start >= (f.straight ? Math.max(25, f.duration) : f.duration));
        if (level() instanceof ServerLevel world) {
            for (var flight : flights) {
                int age = (int)(now-flight.start);
                if (!flight.straight) continue;
                var p = position().add(flight.at(Math.min(age,flight.duration-1)));
                if (age == 0 && flight.calls)
                    world.playSound(null,p.x,p.y,p.z,ModSounds.BAT_SCREECH.get(),SoundSource.AMBIENT,.45f,1);
                if (age == 5 || age == 11 || age == 18 || age == 24)
                    world.playSound(null,p.x,p.y,p.z,SoundEvents.PARROT_FLY,SoundSource.AMBIENT,.35f,1.25f);
            }
        }
    }
}
