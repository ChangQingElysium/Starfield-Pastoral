package com.stardew.craft.gingerisland;

import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A visit-scoped family. Each active offset gets the next buddy appearance in source order. */
public final class CalderaMonkeyEntity extends Entity {
    private static final Vec3[] POOLS = {new Vec3(4.625,93.86,22.4875),
            new Vec3(46.625,93.86,22.4875), new Vec3(16.625,93.86,13.4875)};
    private static final Vec3[] LEGACY_POOLS = {new Vec3(12.625,93.86,22.4875),
            new Vec3(33.625,93.86,22.4875), new Vec3(18.625,93.86,18.4875)};
    private static final Vec3[] OFFSETS = {new Vec3(-1.5,0,1.2), new Vec3(.5,0,2.1), new Vec3(2,0,.7)};
    private static final EntityDataAccessor<Integer> BUDDIES = SynchedEntityData.defineId(CalderaMonkeyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(CalderaMonkeyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FRAME_MS = SynchedEntityData.defineId(CalderaMonkeyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> EPOCH = SynchedEntityData.defineId(CalderaMonkeyEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> BLINK = SynchedEntityData.defineId(CalderaMonkeyEntity.class, EntityDataSerializers.LONG);
    private long nextPhase, nextStroke;
    private boolean leftFoot;

    public CalderaMonkeyEntity(EntityType<? extends CalderaMonkeyEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static void populate(ServerLevel level, BlockPos offset) {
        var pools = level.dimension().equals(com.stardew.craft.core.ModDimensions.LEGACY_CALDERA) ? LEGACY_POOLS : POOLS;
        for (var local : pools) {
            var pos = local.add(Vec3.atLowerCornerOf(offset));
            if (level.random.nextDouble() >= .17 || !lava(level, pos)) continue;
            var family = ModEntities.CALDERA_MONKEY.get().create(level);
            if (family == null) continue;
            family.setPos(pos);
            int buddies = 0;
            for (int i = 0; i < OFFSETS.length; i++) {
                if (level.random.nextBoolean() && lava(level, pos.add(OFFSETS[i]))) buddies |= 1 << i;
            }
            family.entityData.set(BUDDIES, buddies);
            level.addFreshEntity(family);
        }
    }

    private static boolean lava(ServerLevel level, Vec3 at) {
        return level.getFluidState(BlockPos.containing(at)).is(FluidTags.LAVA);
    }

    @Override protected void defineSynchedData() {
        this.entityData.define(BUDDIES, 0);
        this.entityData.define(PHASE, 0);
        this.entityData.define(FRAME_MS, 450);
        this.entityData.define(EPOCH, 0L);
        this.entityData.define(BLINK, -100L);
    }

    public Vec3 buddyOffset(int index) { return OFFSETS[index]; }
    public boolean hasBuddy(int i) { return (entityData.get(BUDDIES) & (1 << i)) != 0; }
    public int phase() { return entityData.get(PHASE); }
    public int frameMs() { return entityData.get(FRAME_MS); }
    public double phaseTime(double now) { return Math.max(0, now - entityData.get(EPOCH)) / 20; }
    public double blinkTime(double now) { return (now - entityData.get(BLINK)) / 20; }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (now >= nextPhase) {
            int phase = phase() == 3 && random.nextDouble() < .2 ? 3 : random.nextInt(4);
            int duration = switch (phase) {
                case 1 -> random.nextInt(3000, 6000);
                case 3 -> random.nextInt(700, 3000);
                default -> random.nextInt(3000, 8000);
            };
            entityData.set(PHASE, phase);
            entityData.set(EPOCH, now);
            entityData.set(FRAME_MS, phase == 1 ? random.nextInt(300, 1200) : random.nextInt(400, 500));
            if (phase == 3) sound(level, ModSounds.CALDERA_MONKEY.get());
            nextPhase = now + (duration + 49) / 50;
            nextStroke = now;
            leftFoot = false;
        }
        if (now < nextStroke || phase() > 1) return;
        nextStroke = now + (frameMs() + 49) / 50;
        if (phase() == 0 && random.nextDouble() < .2) {
            entityData.set(BLINK, now);
            nextStroke = now + 4;
        } else if (phase() == 1) {
            sound(level, ModSounds.WATER_SLOSH.get());
            level.sendParticles(ParticleTypes.DRIPPING_LAVA, getX() + (leftFoot ? .5 : -.125),
                    getY() + .13, getZ() + .75, 3, .09, .06, .08, .01);
            leftFoot = !leftFoot;
        }
    }

    private void sound(ServerLevel level, net.minecraft.sounds.SoundEvent sound) {
        level.playSound(null, getX(), getY(), getZ(), sound, SoundSource.AMBIENT, .8F, 1F);
    }

    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(2.8, .4, 2.8); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
