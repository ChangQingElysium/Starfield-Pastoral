package com.stardew.craft.entity.passive;

import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.model.AnimatedModel;
import com.stardew.craft.model.ModelAnimation;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

public final class ShoreCrab extends Entity implements AnimatedModel {
    private static final EntityDataAccessor<Boolean> WALKING = SynchedEntityData.defineId(ShoreCrab.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long> ALARM = SynchedEntityData.defineId(ShoreCrab.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> DIVE = SynchedEntityData.defineId(ShoreCrab.class, EntityDataSerializers.LONG);
    private double homeX, groundY, height, lift;
    private int direction = 1, changeIn = 1;

    public ShoreCrab(EntityType<? extends ShoreCrab> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData() {
        this.entityData.define(WALKING, false);
        this.entityData.define(ALARM, -1L);
        this.entityData.define(DIVE, -1L);
    }

    public void arrive(BlockPos feet) {
        homeX = feet.getX() + .5;
        groundY = feet.getY();
        setPos(homeX, groundY, feet.getZ() + .5);
    }

    public void startle(double observerX) {
        if (entityData.get(ALARM) >= 0) return;
        direction = observerX > getX() ? -1 : 1;
        entityData.set(ALARM, level().getGameTime());
    }

    public float opacity(float partial) {
        long start = entityData.get(ALARM);
        if (start < 0) return 1;
        return com.stardew.craft.port.PortJava.clamp((100 - (level().getGameTime() - start) - partial) / 20f, 0, 1);
    }

    private static boolean openWater(ServerLevel world, BlockPos feet) {
        return world.getFluidState(feet.below()).is(FluidTags.WATER)
                && world.getBlockState(feet.below()).getCollisionShape(world, feet.below()).isEmpty();
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world)) return;
        boolean alarmed = entityData.get(ALARM) >= 0;
        if (!alarmed && tickCount >= 40 && tickCount % 5 == 0) {
            var visitors = world.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(7),
                    e -> (e instanceof ServerPlayer || e instanceof StardewNpcEntity)
                            && e.isAlive() && !e.isSpectator() && distanceToSqr(e) <= 49);
            if (!visitors.isEmpty()) {
                startle(com.stardew.craft.port.PortJava.getFirst(visitors).getX());
                alarmed = true;
            }
        }
        if (alarmed && opacity(0) <= 0) {
            discard();
            return;
        }
        if (!alarmed && --changeIn <= 0) {
            boolean walking = !entityData.get(WALKING);
            entityData.set(WALKING, walking);
            if (walking) direction = random.nextBoolean() ? -1 : 1;
            changeIn = walking ? random.nextIntBetweenInclusive(3, 10) : random.nextIntBetweenInclusive(4, 20);
        }
        boolean moving = alarmed || entityData.get(WALKING);
        double dx = moving ? direction * (alarmed ? 9.0 : 3.0) / 64 : 0;
        double x = getX() + dx;
        var feet = BlockPos.containing(x, groundY, getZ());
        var ahead = BlockPos.containing(getX() + direction, groundY, getZ());
        if (!world.isPositionEntityTicking(feet) || !world.isPositionEntityTicking(ahead)) {
            discard();
            return;
        }
        boolean diving = entityData.get(DIVE) >= 0;
        if (alarmed && !diving && openWater(world, ahead)) {
            diving = true;
            entityData.set(DIVE, world.getGameTime());
            lift = 7.0 / 64;
        }
        if (!diving && (Math.abs(x - homeX) > 2 && !alarmed || openWater(world, feet)
                || world.getBlockState(feet.below()).getCollisionShape(world, feet.below()).isEmpty()
                || !world.noCollision(this, getBoundingBox().move(dx, groundY-getY(), 0)))) {
            direction = -direction;
            x = getX();
        }
        if (height <= 0 && moving && lift <= 0) lift = (alarmed ? random.nextInt(4) == 0 ? 4 : 2 : 1) / 64.0;
        // The source integrates gravity every 60 Hz frame; one server tick covers three frames.
        for (int i = 0; i < 3; i++) {
            height = Math.max(0, height + lift);
            lift = height == 0 ? 0 : lift - .25 / 64;
        }
        setPos(x, groundY + height, getZ());
        if (diving && height == 0 && openWater(world, feet)) {
            world.sendParticles(ParticleTypes.SPLASH, x, groundY, getZ(), 10, .11, .03, .11, .06);
            world.playSound(null, feet, ModSounds.DROP_ITEM_IN_WATER.get(), SoundSource.AMBIENT, 1, 1);
            discard();
        }
    }

    @Override public ModelAnimation modelAnimation(boolean moving, float partial) {
        long now = level().getGameTime(), alarm = entityData.get(ALARM), dive = entityData.get(DIVE);
        if (dive >= 0) return ModelAnimation.at("dive", (now-dive+partial)/20);
        if (alarm >= 0) return ModelAnimation.loop("scurry").withTime((now-alarm+partial)/20);
        return ModelAnimation.loop(entityData.get(WALKING) ? "sidestep" : "rest").withTime(((now+getId())%120+partial)/20);
    }
    @Override public int modelTransitionTicks() { return 0; }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
