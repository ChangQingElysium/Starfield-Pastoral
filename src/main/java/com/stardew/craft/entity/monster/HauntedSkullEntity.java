package com.stardew.craft.entity.monster;

import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.monster.MonsterDamageSource;
import com.stardew.craft.monster.MonsterDefinition;
import com.stardew.craft.monster.MonsterFlightMotion;
import com.stardew.craft.monster.MonsterFlightPlacement;
import com.stardew.craft.monster.MonsterFlightRoute;
import com.stardew.craft.monster.MonsterSpawnContext;
import com.stardew.craft.monster.MonsterStatResolver;
import com.stardew.craft.monster.StardewMonsterEntity;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Bat(77377). The flying skull wakes in place and keeps its own identity and drops. */
public final class HauntedSkullEntity extends StardewMonsterEntity {
    public static final String ID = "haunted_skull";
    public static final float WIDTH = .63F, HEIGHT = .74F;
    private static final ResourceLocation DEFINITION = new ResourceLocation("stardewcraft:" + ID);
    private static final EntityDataAccessor<Boolean> COLD =
            SynchedEntityData.defineId(HauntedSkullEntity.class, EntityDataSerializers.BOOLEAN);
    private static final String FOCUSED = "sd_focused_on_farmers";
    private static final int CHASE = 1;
    private final Flight flight = new Flight();
    private final Vec3[] trail;
    private int trailSamples, steeringPauseMillis;

    private static final class Flight extends MonsterFlightMotion {
        Flight() { super(4, 8, 8, 0); }
        void setSlipperiness(int value) { slipperiness(value); }
        void brakeWhileTurning(Vec3 aim) {
            if (aim != null && aim.lengthSqr() > .05 && heading().dot(aim.normalize()) < .35) {
                // Its source steering still turns gradually, while the 3D body stays out of the adjacent wall.
                setVelocity(velocity().scale(.42));
            }
        }
    }

    public HauntedSkullEntity(EntityType<? extends HauntedSkullEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        addTag("sd_mob_haunted_skull");
        trail = level.isClientSide ? new Vec3[5] : null;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 160).add(Attributes.ATTACK_DAMAGE, 15)
                .add(Attributes.MOVEMENT_SPEED, .25).add(Attributes.FOLLOW_RANGE, 64).add(com.stardew.craft.port.PortAttributes.STEP_HEIGHT.get(), 0);
    }

    @Override protected ResourceLocation definitionId() { return DEFINITION; }
    @Override protected void registerGoals() {}
    @Override protected PathNavigation createNavigation(Level level) { return new MonsterFlightRoute(this, level); }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(COLD, false);
    }

    public boolean dangerous() { return entityData.get(COLD); }
    public boolean seenPlayer() { return phase() == CHASE; }
    private MonsterFlightRoute route() { return (MonsterFlightRoute) getNavigation(); }

    @Override protected void configureSpawn(MonsterDefinition definition, MonsterSpawnContext context) {
        var resolved = MonsterStatResolver.base(definition, context, random);
        // The >999 constructor doubles current health only. Additional difficulty still uses the source maximum.
        setInitialHealth(resolved.initialHealth() * 2);
        replaceCombatStats(resolved.combat());
        flight.setSlipperiness(random.nextInt(15, 26));
        setPos(position().add(0, .74, 0));
        MonsterFlightPlacement.ensureSpawnAir(this);
    }

    @Override protected void onDangerousSpawn(MonsterSpawnContext context) {
        entityData.set(COLD, true);
    }

    private boolean eligible(Player player) {
        return com.stardew.craft.mining.QuarryPopulation.canTarget(this,player)
                && player.isAlive() && !player.isSpectator() && !player.isCreative()
                && !player.hasEffect(ModMobEffects.AVOID_MONSTERS.get())
                && (monsterState().context().generation() == null || monsterState().context().isOnFloor(player.blockPosition()));
    }

    private boolean notices(Player player) {
        return Math.abs(player.getBlockX() - getBlockX()) <= 6 && Math.abs(player.getBlockZ() - getBlockZ()) <= 6;
    }

    @Override protected void customServerAiStep() {
        var server = (ServerLevel) level();
        if (!initialized()) initialize(MonsterSpawnContext.capture(server, MonsterSpawnContext.Source.WORLD, 1));
        if (isRemoved()) return;
        var next = server.getNearestPlayer(getX(), getY(), getZ(), 64,
                candidate -> candidate instanceof Player player && eligible(player)
                        && (seenPlayer() || getTags().contains(FOCUSED) || notices(player)));
        if (next != getTarget()) {
            setTarget(next);
            route().invalidate();
        }
        var target = getTarget();
        if (target != null && !seenPlayer()) startAction(CHASE, true);
        var waypoint = route().waypoint(target == null ? null : target.getBoundingBox().getCenter().add(0, -getBbHeight() / 2, 0));
        for (int step = 0; step < BatFlight.STEPS_PER_TICK; step++) {
            int elapsed = step == 2 ? 18 : 16;
            boolean paused = steeringPauseMillis > 0;
            steeringPauseMillis = Math.max(0, steeringPauseMillis - elapsed);
            flight.elapsed(elapsed);
            var aim = paused || waypoint == null ? null : waypoint.subtract(position());
            boolean direct = route().direct();
            flight.steer(aim, target != null, !paused, direct);
            if (!direct) flight.brakeWhileTurning(aim);
            var moved = route().move(flight);
            if (moved.horizontalDistanceSqr() > 1e-7) {
                float yaw = (float) Math.toDegrees(Math.atan2(-moved.x, moved.z));
                setYRot(Mth.rotLerp(.3F, getYRot(), yaw));
                yBodyRot = getYRot();
                setYHeadRot(getYRot());
            }
            for (var player : server.players()) {
                if (eligible(player) && getBoundingBox().intersects(player.getBoundingBox())) {
                    var contact = MonsterDamageSource.contact(this);
                    player.hurt(contact, contact.baseDamage());
                }
            }
        }
    }

    @Override public void travel(Vec3 input) { setDeltaMovement(Vec3.ZERO); }
    @Override public boolean isPushable() { return false; }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public AABB getBoundingBoxForCulling() { return super.getBoundingBoxForCulling().inflate(1); }

    @Override public void knockback(double strength, double dx, double dz) {
        if (level().isClientSide || dx * dx + dz * dz < 1e-6) return;
        super.knockback(strength, dx, dz);
        var impulse = getDeltaMovement();
        flight.knockback(impulse.x * 64 / BatFlight.STEPS_PER_TICK, impulse.z * 64 / BatFlight.STEPS_PER_TICK);
        setDeltaMovement(Vec3.ZERO);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        float before = getHealth();
        boolean result = super.hurt(source, amount);
        if (!level().isClientSide && getHealth() < before) {
            flight.hit();
            boolean dagger = source.getEntity() instanceof Player player
                    && com.stardew.craft.combat.WeaponStats.fromItemStack(player.getMainHandItem()).getWeaponType()
                        == com.stardew.craft.combat.WeaponType.DAGGER;
            steeringPauseMillis = dagger ? 150 : 225;
            if (isAlive() && !seenPlayer()) startAction(CHASE, true);
        }
        return result;
    }

    @Override protected SoundEvent getHurtSound(DamageSource damage) { return ModSounds.HIT_ENEMY.get(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.ROCK_GOLEM_HIT.get(); }

    @Override protected void onFinalDeath(DamageSource damage) {
        flight.stop();
        if (level() instanceof ServerLevel server) {
            var bone = dangerous() ? new Vector3f(.54F, .77F, .91F) : new Vector3f(.86F, .72F, .59F);
            server.sendParticles(new DustParticleOptions(bone, .67F), getX(), getY() + .32, getZ(), 12, .24, .17, .24, .065);
            server.sendParticles(new DustParticleOptions(new Vector3f(.43F, .12F, .37F), .88F),
                    getX(), getY() + .38, getZ(), 8, .27, .18, .27, .03);
        }
    }

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) return;
        if (!isAlive() || isInvisible() || !seenPlayer()) {
            trailSamples = 0;
            return;
        }
        var now = position();
        if (trailSamples > 0 && now.distanceToSqr(trail[0]) > 4) trailSamples = 0;
        System.arraycopy(trail, 0, trail, 1, Math.min(trailSamples, trail.length - 1));
        trail[0] = now;
        trailSamples = Math.min(trail.length, trailSamples + 1);
    }

    /** A renderer can sample the original eight 60 Hz history points between MC updates. */
    public Vec3 trailOffset(float partial, int framesAgo) {
        double age = 1 - partial + framesAgo / 3.0;
        int newer = (int) age;
        if (trailSamples < 2 || newer + 1 >= trailSamples) return Vec3.ZERO;
        return trail[newer].lerp(trail[newer + 1], age - newer).subtract(getPosition(partial));
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("SkullFlight", flight.save());
        tag.putInt("SkullSteeringPause", steeringPauseMillis);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("SkullFlight")) flight.load(tag.getCompound("SkullFlight"));
        steeringPauseMillis = com.stardew.craft.port.PortJava.clamp(tag.getInt("SkullSteeringPause"), 0, 225);
        entityData.set(COLD, initialized() && monsterState().stats().isDangerous());
        route().invalidate();
    }
}
