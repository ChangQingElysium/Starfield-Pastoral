package com.stardew.craft.entity.monster;

import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.monster.*;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Bat(-555). A waiting sprite notices a farmer within six tiles and keeps pursuing. */
public final class MagmaSpriteEntity extends StardewMonsterEntity {
    private static final ResourceLocation ID = new ResourceLocation("stardewcraft:magma_sprite");
    private static final EntityDataAccessor<Integer> FLIGHT_SPEED =
            SynchedEntityData.defineId(MagmaSpriteEntity.class, EntityDataSerializers.INT);
    private final Flight flight = new Flight();
    private static final ResourceLocation SPARKER = new ResourceLocation("stardewcraft:magma_sparker");
    private boolean seen;
    private int nextLunge = 3000, charge, recovery;
    private boolean lunging;
    // Five client ticks cover the eight 60 Hz source positions at every partial tick.
    private final Vec3[] trail;
    private int trailSamples;

    public boolean sparker() { return getType() == com.stardew.craft.entity.ModEntities.MAGMA_SPARKER.get(); }

    private static final class Flight extends MonsterFlightMotion {
        Flight() { super(3, 7, 7, 0); }
        void aim(Vec3 offset, double speed) { setVelocity(offset.normalize().scale(speed)); }
        boolean decelerate() {
            var v = velocity();
            setVelocity(new Vec3(Mth.approach((float) v.x, 0, .5F), Mth.approach((float) v.y, 0, .5F), Mth.approach((float) v.z, 0, .5F)));
            return velocity().lengthSqr() > 0;
        }
        void parameters(int speed, int slip) {
            configure(3, 7, speed, 0);
            pursuit(3, 1.05, 0);
            slipperiness(slip);
        }
    }

    public MagmaSpriteEntity(EntityType<? extends MagmaSpriteEntity> type, Level level) {
        super(type, level);
        trail = level.isClientSide ? new Vec3[5] : null;
        setNoGravity(true);
        addTag(sparker() ? "sd_mob_magma_sparker" : "sd_mob_magma_sprite");
    }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(FLIGHT_SPEED, 7);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 220)
                .add(Attributes.ATTACK_DAMAGE, 15).add(Attributes.MOVEMENT_SPEED, .25)
                .add(Attributes.FOLLOW_RANGE, 64).add(com.stardew.craft.port.PortAttributes.STEP_HEIGHT.get(), 0);
    }
    @Override protected ResourceLocation definitionId() { return sparker() ? SPARKER : ID; }
    @Override protected void registerGoals() {}
    @Override protected PathNavigation createNavigation(Level level) { return new MonsterFlightRoute(this, level); }
    @Override protected void configureSpawn(MonsterDefinition definition, MonsterSpawnContext context) {
        var resolved = MonsterStatResolver.base(definition, context, random);
        setInitialHealth(resolved.initialHealth());
        replaceCombatStats(resolved.combat());
        flight.parameters(random.nextInt(6, sparker() ? 8 : 9), sparker() ? 3 + random.nextInt(15, 26) : 2 * random.nextInt(15, 26));
        entityData.set(FLIGHT_SPEED, (int) flight.speedLimit());
        MonsterFlightPlacement.ensureSpawnAir(this);
    }
    public void focusOnFarmers() {
        seen = true;
    }
    @Override public void travel(Vec3 input) { setDeltaMovement(Vec3.ZERO); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public boolean isPushable() { return false; }
    private boolean eligible(Player player) {
        return player.isAlive() && !player.isSpectator() && !player.isCreative()
                && !player.hasEffect(ModMobEffects.AVOID_MONSTERS.get())
                && sharesVolcanoRoom(player);
    }
    @Override protected void customServerAiStep() {
        var level = (ServerLevel) level();
        if (!initialized()) initialize(MonsterSpawnContext.capture(level, MonsterSpawnContext.Source.WORLD, 1));
        if (isRemoved()) return;
        var player = level.getNearestPlayer(getX(), getY(), getZ(), getPersistentData().contains("VolcanoFloor") ? -1 : 64,
                entity -> entity instanceof Player p && eligible(p));
        if (player != null && !seen && !withinSixTiles(player)) player = null;
        if (player != getTarget()) setTarget(player);
        var target = getTarget();
        if (target != null && !seen) {
            seen = true;
            playSound(ModSounds.MAGMA_SPRITE_SPOT.get(), 1, 1);
        }
        if (recovery > 0) recovery--;
        var route = (MonsterFlightRoute) getNavigation();
        var waypoint = route.waypoint(target == null ? null : target.getBoundingBox().getCenter().add(0, -.25, 0));
        for (int step = 0; step < 3; step++) {
            int elapsed = step == 2 ? 18 : 16;
            flight.elapsed(elapsed);
            Vec3 aim = target == null ? null : target.getBoundingBox().getCenter().subtract(getBoundingBox().getCenter());
            if (!sparker() || !lungeStep(aim, elapsed))
                flight.steer(waypoint == null ? null : waypoint.subtract(position()), target != null,
                        flight.hitMilliseconds() == 0, route.direct());
            var moved = route.move(flight);
            if (moved.horizontalDistanceSqr() > 1e-7) {
                setYRot(Mth.rotLerp(.3F, getYRot(), (float) Math.toDegrees(Math.atan2(-moved.x, moved.z))));
                yBodyRot = getYRot();
                setYHeadRot(getYRot());
            }
            for (var p : level.players()) {
                if (eligible(p) && getBoundingBox().intersects(p.getBoundingBox())) {
                    var contact = MonsterDamageSource.contact(this);
                    p.hurt(contact, contact.baseDamage());
                }
            }
        }
        startAction(lunging ? 3 : charge > 0 ? 2 : recovery > 0 ? 4 : target == null ? 0 : 1, false);
    }
    private boolean withinSixTiles(Player player) {
        return Math.abs(player.getBlockX()-getBlockX()) <= 6 && Math.abs(player.getBlockZ()-getBlockZ()) <= 6;
    }
    private boolean lungeStep(Vec3 aim, int elapsed) {
        if (lunging) {
            if (!flight.decelerate()) { lunging = false; recovery = 5; }
            return true;
        }
        if (aim == null) {
            if (charge > 0) { charge = 0; nextLunge = 3000; }
            return false;
        }
        if (charge > 0) {
            charge = Math.max(0, charge - elapsed);
            if (aim.lengthSqr() < 1e-8) aim = new Vec3(1,0,0);
            flight.aim(aim, charge == 0 ? 25 : .5);
            if (charge == 0) { lunging = true; nextLunge = 3000; }
            return true;
        }
        if (getTarget() instanceof Player player && withinSixTiles(player) && (nextLunge -= elapsed) <= 0) {
            charge = 500;
            playSound(ModSounds.MAGMA_SPRITE_SPOT.get(), 1, 1);
            return true;
        }
        return false;
    }
    @Override public void onAcceptedContact(net.minecraft.server.level.ServerPlayer player) {
        if (!sparker() || random.nextFloat() >= .5F || player.hasEffect(ModMobEffects.SQUID_INK_RAVIOLI.get())
                || com.stardew.craft.item.trinket.TrinketEffectHandler.blocksNegativeEffects(player)) return;
        var protection = com.stardew.craft.combat.equipment.EquipmentNegativeStatusProtection.decideMilliseconds(player, 6000);
        if (!protection.resisted()) com.stardew.craft.combat.equipment.EquipmentMobEffectHandler.addPreAdjustedEffect(
                player, new net.minecraft.world.effect.MobEffectInstance(ModMobEffects.BURNT.get(), protection.durationTicks(), 0));
    }
    /** Position relative to the interpolated body. A teleport starts a new flight trail. */
    public Vec3 trailOffset(float partial, int framesAgo) {
        if (trailSamples < 2) return Vec3.ZERO;
        double age = 1 - partial + framesAgo / 3.0;
        int newer = (int) age;
        if (newer + 1 >= trailSamples) return Vec3.ZERO;
        var past = trail[newer].lerp(trail[newer + 1], age - newer);
        return past.subtract(trail[1].lerp(trail[0], partial));
    }

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        if (isInvisible() || !isAlive()) trailSamples = 0;
        if (isInvisible()) return;
        if (isAlive()) {
            var now = position();
            if (trailSamples > 0 && now.distanceToSqr(trail[0]) > 9) trailSamples = 0;
            System.arraycopy(trail, 0, trail, 1, Math.min(trailSamples, trail.length - 1));
            trail[0] = now;
            trailSamples = Math.min(trail.length, trailSamples + 1);
        }
        var ember = com.stardew.craft.weather.ModParticles.MAGMA_EMBER.get();
        if (isAlive() && (phase() == 2 || tickCount % 2 == 0)) {
            // Source velocities are pixels per 60 Hz step; MC integrates particles at 20 Hz.
            boolean charging = phase() == 2;
            double scale = 3.0 / 64;
            double side = charging ? random.nextInt(-30, 31) / 10.0 * scale : 0;
            double rise = entityData.get(FLIGHT_SPEED) * scale / (charging ? 2 : 8);
            double yaw = getYRot() * Math.PI / 180;
            level().addParticle(ember, getRandomX(.45), getY(.7), getRandomZ(.45),
                    side * Math.cos(yaw), rise, side * Math.sin(yaw));
        } else if (deathTime >= 1 && deathTime <= 4) {
            for (int i = 0; i < 5; i++)
                level().addParticle(ember, getRandomX(.7), getY(.4), getRandomZ(.7),
                        (random.nextDouble() - .5) * .24, .28, (random.nextDouble() - .5) * .24);
        }
        if (deathTime == 1 || deathTime == 3 || deathTime == 5 || deathTime == 6 || deathTime == 9 || deathTime == 11)
            level().addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE,
                    getRandomX(.8), getY(.45), getRandomZ(.8), 0, .025, 0);
    }
    @Override public boolean hurt(DamageSource source, float damage) {
        float health = getHealth();
        boolean result = super.hurt(source, damage);
        if (!level().isClientSide && getHealth() < health) {
            if (sparker()) {
                nextLunge = charge > 0 ? 3000 : Math.max(1000, nextLunge);
                if (lunging || charge > 0) flight.stop();
                lunging = false; charge = 0; recovery = 0;
            }
            flight.hit();
            if (source.getEntity() instanceof Player) seen = true;
        }
        return result;
    }
    @Override public void knockback(double strength, double dx, double dz) {
        super.knockback(strength, dx, dz);
        if (!level().isClientSide) {
            var impulse = getDeltaMovement().scale(64.0 / 3);
            flight.knockback(impulse.x, impulse.z);
            setDeltaMovement(Vec3.ZERO);
        }
    }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.MAGMA_SPRITE_HIT.get(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.MAGMA_SPRITE_DIE.get(); }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (sparker()) {
            tag.putInt("NextLunge", nextLunge);
            tag.putInt("Charge", charge);
            tag.putBoolean("Lunging", lunging);
        }
        tag.putBoolean("SeenFarmer", seen);
        tag.put("SpriteFlight", flight.save());
        tag.putInt("SpriteSpeed", (int) flight.speedLimit());
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (sparker() && tag.contains("NextLunge")) {
            nextLunge = com.stardew.craft.port.PortJava.clamp(tag.getInt("NextLunge"), 0, 3000);
            charge = com.stardew.craft.port.PortJava.clamp(tag.getInt("Charge"), 0, 500);
            lunging = tag.getBoolean("Lunging");
        }
        seen = tag.getBoolean("SeenFarmer");
        if (tag.contains("SpriteFlight")) {
            var saved = tag.getCompound("SpriteFlight");
            flight.load(saved);
            flight.parameters(com.stardew.craft.port.PortJava.clamp(tag.getInt("SpriteSpeed"), 6, sparker() ? 7 : 8), com.stardew.craft.port.PortJava.clamp(saved.getInt("Slipperiness"), sparker() ? 18 : 30, sparker() ? 28 : 50));
            entityData.set(FLIGHT_SPEED, (int) flight.speedLimit());
        }
    }
}
