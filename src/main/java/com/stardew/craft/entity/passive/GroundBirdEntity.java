package com.stardew.craft.entity.passive;

import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.model.AnimatedModel;
import com.stardew.craft.model.ModelAnimation;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;

/** A transient flock member. The server owns movement and the start of each visible action. */
public final class GroundBirdEntity extends Mob implements AnimatedModel {
    public enum Variant {
        BROWN(25), BLUE(45), ORANGE(165), PURPLE(125), RED(135);

        private final int birdHouseFrame;

        Variant(int birdHouseFrame) {
            this.birdHouseFrame = birdHouseFrame;
        }

        public int birdHouseFrame() {
            return birdHouseFrame;
        }

        private static final Variant[] VALUES = values();

        public static Variant forFarm(ServerLevel world, ServerPlayer viewer, int season) {
            var farm = FarmInstanceRegistry.get(world.getServer()).getFarmForPlayer(viewer.getUUID());
            var owner = farm == null ? viewer.getUUID() : farm.getOwnerUUID();
            return choose(season, PlayerDataManager.getPlayerData(owner).hasMailFlag("Farm_Eternal"), world.random);
        }

        static Variant choose(int season, boolean eternal, RandomSource random) {
            if (random.nextBoolean() && eternal) return season == 2 ? RED : PURPLE;
            if (season == 2) return BLUE;
            return random.nextDouble() < .05 ? ORANGE : BROWN;
        }
    }

    private static final EntityDataAccessor<Integer> VARIANT =
            SynchedEntityData.defineId(GroundBirdEntity.class, EntityDataSerializers.INT);
    private enum Action { IDLE, PECK, WALK, HOP, SLEEP, FLY }
    private static final Action[] ACTIONS = Action.values();
    private static final EntityDataAccessor<Integer> ACTION =
            SynchedEntityData.defineId(GroundBirdEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PECKS =
            SynchedEntityData.defineId(GroundBirdEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START =
            SynchedEntityData.defineId(GroundBirdEntity.class, EntityDataSerializers.LONG);

    private static final int[] ESCAPE_TURNS = {0, 45, -45, 90, -90, 135, -135, 180};
    private Vec3 home;
    private Vec3 heading = Vec3.ZERO;
    private int duration;

    public GroundBirdEntity(EntityType<? extends GroundBirdEntity> type, Level level) {
        super(type, level);
        setNoAi(true);
        setInvulnerable(true);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(VARIANT, Variant.BROWN.ordinal());
        this.entityData.define(ACTION, Action.IDLE.ordinal());
        this.entityData.define(PECKS, 1);
        this.entityData.define(START, 0L);
    }

    public Variant variant() {
        return Variant.VALUES[entityData.get(VARIANT)];
    }

    void setVariant(Variant variant) {
        entityData.set(VARIANT, variant.ordinal());
    }

    private void begin(Action action, int ticks) {
        entityData.set(ACTION, action.ordinal());
        entityData.set(START, level().getGameTime());
        duration = ticks;
    }

    private void face(Vec3 direction) {
        heading = direction.horizontalDistanceSqr() < 1.0e-5
                ? Vec3.directionFromRotation(0, random.nextFloat() * 360)
                : new Vec3(direction.x, 0, direction.z).normalize();
        float yaw = (float) Math.toDegrees(Math.atan2(-heading.x, heading.z));
        setYRot(yaw);
        setYHeadRot(yaw);
        yBodyRot = yaw;
    }

    private void peck() {
        int count = 1 + random.nextInt(4);
        entityData.set(PECKS, count);
        begin(Action.PECK, com.stardew.craft.port.PortJava.ceilDiv(CrowMotion.endPeck(count), 50));
    }

    private void chooseGroundAction() {
        switch (random.nextInt(7)) {
            case 0 -> begin(Action.SLEEP, 35 + random.nextInt(75));
            case 1, 2 -> {
                face(position().distanceToSqr(home) > 4 ? home.subtract(position()) : Vec3.ZERO);
                begin(Action.WALK, 10 + random.nextInt(17));
            }
            case 3 -> {
                face(position().distanceToSqr(home) > 4 ? home.subtract(position()) : Vec3.ZERO);
                setDeltaMovement(heading.scale(.10).add(0, .19, 0));
                begin(Action.HOP, 8);
            }
            default -> peck();
        }
    }

    private void takeOff(LivingEntity intruder) {
        face(intruder == null ? Vec3.ZERO : position().subtract(intruder.position()));
        begin(Action.FLY, 90);
        if (intruder != null && random.nextFloat() < .85F) {
            level().playSound(null, blockPosition(), ModSounds.SPRING_BIRDS.get(), SoundSource.AMBIENT, .55F, 1F);
        }
    }

    private boolean flyPastObstacles() {
        for (int turn : ESCAPE_TURNS) {
            Vec3 direction = turn == 0 ? heading : heading.yRot((float) Math.toRadians(turn));
            Vec3 forward = direction.scale(.28);
            Vec3 step = forward.add(0, .105, 0);
            if (!clearFlight(step)) {
                // Keep moving under an overhang until there is room to climb again.
                if (!clearFlight(forward)) continue;
                step = forward;
            }
            if (turn != 0) face(direction);
            move(MoverType.SELF, step);
            return true;
        }
        Vec3 up = new Vec3(0, .20, 0);
        if (!clearFlight(up)) return false;
        move(MoverType.SELF, up);
        return true;
    }

    private boolean clearFlight(Vec3 step) {
        var corridor = getBoundingBox().expandTowards(step.scale(3)).deflate(.001);
        return !level().getBlockCollisions(this, corridor).iterator().hasNext();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world)) return;
        if (home == null) {
            home = position();
            face(Vec3.directionFromRotation(0, getYRot()));
            peck();
        }
        Action action = ACTIONS[entityData.get(ACTION)];
        if (action != Action.FLY && tickCount % 4 == 0) {
            var intruder = world.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(4),
                    e -> (e instanceof ServerPlayer || e instanceof StardewNpcEntity)
                            && e.isAlive() && !e.isSpectator() && distanceToSqr(e) <= 16)
                    .stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            if (intruder != null || tickCount >= 1200 || isInWater()) {
                takeOff(intruder);
                action = Action.FLY;
            }
        }
        long elapsed = world.getGameTime() - entityData.get(START);
        if (action == Action.FLY) {
            if (elapsed >= duration || getY() >= world.getMaxBuildHeight() - 1 || !flyPastObstacles()) {
                discard();
            } else if (elapsed % 10 == 1) {
                world.playSound(null, blockPosition(), SoundEvents.PARROT_FLY, SoundSource.AMBIENT, .32F, 1.2F);
            }
            return;
        }
        Vec3 step = switch (action) {
            case WALK -> heading.scale(.046);
            case HOP -> heading.scale(.10);
            default -> Vec3.ZERO;
        };
        double vy = Math.max(-.7, getDeltaMovement().y - .04);
        setDeltaMovement(step.x, vy, step.z);
        move(MoverType.SELF, getDeltaMovement());
        if (onGround()) setDeltaMovement(Vec3.ZERO);

        if (action == Action.PECK && CrowMotion.contact((int) elapsed * 50, entityData.get(PECKS))) {
            world.playSound(null, blockPosition(), SoundEvents.CHICKEN_STEP, SoundSource.AMBIENT, .23F, 1.4F);
        }
        if (elapsed >= duration && onGround()) {
            if (action == Action.IDLE) chooseGroundAction();
            else begin(Action.IDLE, 12 + random.nextInt(34));
        }
    }

    @Override public void travel(Vec3 input) { /* Movement is integrated once in the server tick. */ }
    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(Entity entity) {}
    @Override protected void pushEntities() {}
    @Override public boolean canBeLeashed(net.minecraft.world.entity.player.Player player) { return false; }

    @Override
    public ModelAnimation modelAnimation(boolean moving, float partialTick) {
        double seconds = Math.max(0, level().getGameTime() - entityData.get(START) + partialTick) / 20.0;
        return switch (ACTIONS[entityData.get(ACTION)]) {
            case PECK -> ModelAnimation.at("peck_" + entityData.get(PECKS), seconds);
            case HOP -> ModelAnimation.at("hop", seconds);
            case SLEEP -> ModelAnimation.loop("sleep").withTime(seconds);
            case WALK -> ModelAnimation.loop("walk").withTime(seconds);
            case FLY -> ModelAnimation.loop("fly").withTime(seconds);
            case IDLE -> ModelAnimation.loop("idle").withTime(seconds);
        };
    }

    @Override public int modelTransitionTicks() { return 2; }
}
