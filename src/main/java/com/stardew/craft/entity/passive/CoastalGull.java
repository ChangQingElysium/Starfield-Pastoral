package com.stardew.craft.entity.passive;

import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.model.AnimatedModel;
import com.stardew.craft.model.ModelAnimation;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class CoastalGull extends Mob implements AnimatedModel {
    enum Action { STAND, WALK, PREEN, REST, HOP, FLOAT, ESCAPE }
    private static final Action[] ACTIONS = Action.values();
    private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(CoastalGull.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START = SynchedEntityData.defineId(CoastalGull.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> DURATION = SynchedEntityData.defineId(CoastalGull.class, EntityDataSerializers.INT);
    // Seagull.update moves 2 or 4 pixels per 60 Hz update; a source tile is 64 pixels.
    private static final double WALK_STEP = 6.0 / 64, FLY_STEP = 12.0 / 64;
    private static final double START_CHANCE = 1 - Math.pow(.997, 3), STOP_CHANCE = 1 - Math.pow(.995, 3);
    private double homeX, groundY;
    private int sign;
    private boolean placed;

    public CoastalGull(EntityType<? extends CoastalGull> type, Level level) {
        super(type, level);
        setNoAi(true);
        setNoGravity(true);
        setInvulnerable(true);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ACTION, Action.STAND.ordinal());
        this.entityData.define(START, 0L);
        this.entityData.define(DURATION, 0);
    }

    void arrive(BeachGulls.Surface site) {
        setPos(site.feet());
        homeX = getX();
        groundY = getY();
        face(random.nextBoolean() ? 1 : -1);
        begin(site.water() ? Action.FLOAT : Action.STAND, 0);
        placed = true;
    }

    private void face(int direction) {
        sign = direction;
        float yaw = direction > 0 ? -90 : 90;
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    private void begin(Action action, int duration) {
        entityData.set(ACTION, action.ordinal());
        entityData.set(DURATION, duration);
        entityData.set(START, level().getGameTime());
    }

    Action action() { return ACTIONS[entityData.get(ACTION)]; }
    public boolean floating() { return action() == Action.FLOAT; }

    public double waterPhase(float partial) {
        return (Math.floorMod(level().getGameTime() + (int)Math.floor(getX() * 5.12), 40) + partial) / 40.0;
    }

    private void escape(LivingEntity intruder) {
        if (intruder != null) {
            face(intruder.getX() > getX() ? -1 : 1);
            if (random.nextFloat() < .25F)
                level().playSound(null, blockPosition(), ModSounds.SEAGULLS.get(), SoundSource.AMBIENT, .8F, 1F);
        }
        begin(Action.ESCAPE, 0);
    }

    private LivingEntity intruder(ServerLevel world) {
        var nearby = world.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(4),
                who -> who.isAlive() && !who.isSpectator() && (who instanceof StardewNpcEntity || who instanceof ServerPlayer)
                        && who.position().subtract(position()).horizontalDistanceSqr() <= 16);
        for (var who : nearby) if (who instanceof StardewNpcEntity) return who;
        return nearby.isEmpty() ? null : com.stardew.craft.port.PortJava.getFirst(nearby);
    }

    private void choose() {
        switch (random.nextInt(4)) {
            case 0 -> begin(Action.PREEN, 12 + 8 * random.nextInt(5));
            case 1 -> begin(Action.REST, random.nextIntBetweenInclusive(10, 79));
            case 2 -> begin(Action.HOP, 14 + 4 * random.nextInt(3));
            default -> {
                face(random.nextFloat() < .33F ? (getX() > homeX ? -1 : 1) : (random.nextBoolean() ? 1 : -1));
                begin(Action.WALK, 0);
            }
        }
    }

    private void walk(ServerLevel world) {
        double x = getX() + WALK_STEP * sign;
        var next = BlockPos.containing(x, groundY, getZ());
        if (world.isPositionEntityTicking(next)) {
            var surface = BeachGulls.surface(world, next.getX(), next.getZ());
            if (surface != null && !surface.water() && Math.abs(surface.feet().y - groundY) <= .51
                    && world.noCollision(this, getBoundingBox().move(x-getX(), surface.feet().y-groundY+.001, 0))) {
                groundY = surface.feet().y;
                setPos(x, groundY, getZ());
            }
        }
        if (random.nextDouble() < STOP_CHANCE) begin(Action.STAND, 0);
    }

    private void fly(ServerLevel world) {
        var beach = StardewLocations.get(BeachGulls.BEACH).orElse(null);
        double dx = FLY_STEP * sign, dy = FLY_STEP / 2;
        var next = BlockPos.containing(getX()+dx, getY()+dy, getZ());
        if (beach == null || next.getX() < beach.min().getX()-2 || next.getX() > beach.max().getX()
                || next.getY() >= world.getMaxBuildHeight() || !world.isPositionEntityTicking(next)) {
            discard();
            return;
        }
        if (!world.noCollision(this, getBoundingBox().move(dx,dy,0))) {
            if (world.noCollision(this, getBoundingBox().move(0,dy,0))) dx = 0;
            else if (world.noCollision(this, getBoundingBox().move(dx,0,0))) dy = 0;
            else { face(-sign); return; }
        }
        setPos(getX()+dx,getY()+dy,getZ());
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world)) return;
        if (!placed) { discard(); return; }
        if (action() != Action.ESCAPE && tickCount % 4 == 0) {
            var who = intruder(world);
            if (who != null) escape(who);
            else if (tickCount % 20 == 0) {
                var support = BeachGulls.surface(world, getBlockX(), getBlockZ());
                if (support == null || support.water() != floating() || Math.abs(support.feet().y-groundY) > .12) escape(null);
            }
        }
        long age = world.getGameTime() - entityData.get(START);
        switch (action()) {
            case ESCAPE -> fly(world);
            case WALK -> walk(world);
            case STAND -> { if (random.nextDouble() < START_CHANCE) choose(); }
            case FLOAT -> { }
            case PREEN, REST -> { if (age >= entityData.get(DURATION)) begin(Action.STAND,0); }
            case HOP -> {
                double frames = com.stardew.craft.port.PortJava.clamp((age-10) * 3.0, 0, 32);
                setPos(getX(), groundY + frames * (4 - frames / 8) / 64, getZ());
                if (frames == 32 && age >= entityData.get(DURATION)) begin(Action.STAND,0);
            }
        }
        setYBodyRot(getYRot());
    }

    @Override public ModelAnimation modelAnimation(boolean moving, float partial) {
        double t = Math.max(0, level().getGameTime()-entityData.get(START)+partial)/20;
        return switch (action()) {
            case STAND -> ModelAnimation.loop("stand").withTime(t);
            case WALK -> ModelAnimation.loop("walk").withTime(t);
            case REST -> ModelAnimation.loop("rest").withTime(t);
            case PREEN -> {
                double end = entityData.get(DURATION)/20.0;
                double phase = t < .2 ? t*1.85 : t >= end-.2 ? .72+com.stardew.craft.port.PortJava.clamp((t-end+.2)/.2,0,1)*.43
                        : .37 + (.2-Math.abs((t-.2)%.4-.2))*1.75;
                yield ModelAnimation.at("preen", phase);
            }
            case HOP -> t < .5 ? ModelAnimation.at("rest",0) : ModelAnimation.at("hop", (t-.5)*.79);
            case FLOAT -> ModelAnimation.loop("float").withTime(waterPhase(partial)*2);
            case ESCAPE -> t < .32 ? ModelAnimation.at("takeoff", t) : ModelAnimation.loop("fly").withTime(t-.32);
        };
    }

    @Override public void travel(Vec3 input) {}
    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(Entity entity) {}
    @Override protected void pushEntities() {}
    @Override public boolean canBeLeashed(net.minecraft.world.entity.player.Player player) { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
}
