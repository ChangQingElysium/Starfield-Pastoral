package com.stardew.craft.entity.monster;

import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.monster.MonsterDamageSource;
import com.stardew.craft.monster.MonsterDefinition;
import com.stardew.craft.monster.MonsterSpawnContext;
import com.stardew.craft.monster.MonsterStatResolver;
import com.stardew.craft.monster.SourceGroundMovement;
import com.stardew.craft.monster.StardewMonsterEntity;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Shooter.cs: one cardinal bolt, fixed firing pose and short-range retreat. */
public final class MineShadowSniperEntity extends StardewMonsterEntity {
    public static final int FREE = 0, AIM = 1, RECOVER = 2;
    public static final float WIDTH = .72F, HEIGHT = 1.65F;
    public static final double BOLT_HEIGHT = 15.0 / 16;
    private final SourceGroundMovement movement = new SourceGroundMovement(this, 3, 2);
    private int remaining = 20;
    private double fallSpeed;

    public MineShadowSniperEntity(EntityType<? extends MineShadowSniperEntity> type, Level level) {
        super(type, level);
        addTag("sd_mob_shadow_sniper");
    }

    public static net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 300).add(Attributes.ATTACK_DAMAGE, 18)
                .add(Attributes.MOVEMENT_SPEED, .25).add(Attributes.FOLLOW_RANGE, 64).add(com.stardew.craft.port.PortAttributes.STEP_HEIGHT.get(), 0);
    }

    @Override protected void registerGoals() {}
    @Override protected ResourceLocation definitionId() { return new ResourceLocation("stardewcraft:shadow_sniper"); }

    @Override protected void configureSpawn(MonsterDefinition definition, MonsterSpawnContext context) {
        var stats = MonsterStatResolver.base(definition, context, random);
        setInitialHealth(stats.initialHealth());
        replaceCombatStats(stats.combat());
    }

    @Override protected int sourceBaseDifficulty() { return 1; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    private boolean valid(Player player) {
        var owner = monsterState().context();
        return player.isAlive() && !player.isCreative() && !player.isSpectator()
                && !player.hasEffect(ModMobEffects.AVOID_MONSTERS.get())
                && (owner.generation() == null || owner.isOnFloor(player.blockPosition()));
    }

    static boolean aligned(int dx, int dz) {
        return dx <= 8 && dz <= 8 && (dx < 2 || dz < 2);
    }

    @Override protected void customServerAiStep() {
        var server = (ServerLevel) level();
        if (!initialized()) initialize(MonsterSpawnContext.capture(server, MonsterSpawnContext.Source.WORLD, 1));
        var player = server.getNearestPlayer(getX(), getY(), getZ(), 64, e -> e instanceof Player p && valid(p));
        setTarget(player);
        if (remaining > 0) remaining--;
        switch (phase()) {
            case AIM -> {
                if (remaining == 0) {
                    fire(server);
                    startAction(RECOVER, false);
                    remaining = 20;
                }
            }
            case RECOVER -> {
                if (remaining == 0) {
                    remaining = 40;
                    startAction(FREE, false);
                }
            }
            default -> moveOrAim(player);
        }
        for (var other : server.players()) {
            if (valid(other) && getBoundingBox().intersects(other.getBoundingBox())) {
                var attack = MonsterDamageSource.contact(this);
                other.hurt(attack, attack.baseDamage());
            }
        }
    }

    private void moveOrAim(Player player) {
        if (player == null || Math.abs(player.getY() - getY()) > 1.25) {
            movement.halt();
            for (int i = 0; i < 3; i++) movement.tick(null, false, 0, false, 0, () -> {});
            return;
        }
        int dx = Math.abs(player.getBlockX() - getBlockX()), dz = Math.abs(player.getBlockZ() - getBlockZ());
        if (remaining == 0 && aligned(dx, dz) && hasLineOfSight(player)) {
            movement.halt();
            movement.faceTarget(player);
            startAction(AIM, false);
            remaining = 5;
            return;
        }
        if (dx < 5 && dz < 5) {
            movement.faceTarget(player);
            int retreat = (movement.facing() + 2) % 4;
            for (int i = 0; i < 3; i++) {
                movement.direction(retreat);
                movement.tick(null, false, 0, false, 0, () -> {});
            }
        } else {
            boolean follows = dx <= 8 && dz <= 8;
            for (int i = 0; i < 3; i++) movement.tick(player, follows, 8, follows, .1, () -> {});
        }
    }

    private void fire(ServerLevel server) {
        Direction direction = switch (movement.facing()) {
            case 0 -> Direction.NORTH;
            case 1 -> Direction.EAST;
            case 3 -> Direction.WEST;
            default -> Direction.SOUTH;
        };
        var bolt = ModEntities.SHADOW_BOLT.get().create(server);
        if (bolt != null) {
            bolt.launch(this, direction);
            server.addFreshEntity(bolt);
            playSound(ModSounds.COWBOY_GUNSHOT.get(), .75F, 1);
        }
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && isAlive()) {
            startAction(FREE, false);
            remaining = Math.max(10, remaining);
            playSound(ModSounds.SHADOW_HIT.get(), 1, getVoicePitch());
        }
        return super.hurt(source, amount);
    }

    @Override public void knockback(double strength, double x, double z) {
        super.knockback(strength, x, z);
        var delta = getDeltaMovement();
        movement.knockback(delta.x * 64 / 3, delta.z * 64 / 3);
        setDeltaMovement(Vec3.ZERO);
    }

    @Override public void travel(Vec3 input) {
        fallSpeed = isNoGravity() ? 0 : onGround() ? -.08 : Math.max(-3.9, (fallSpeed - .08) * .98);
        move(MoverType.SELF, new Vec3(0, fallSpeed, 0));
        setDeltaMovement(Vec3.ZERO);
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.MONSTER_BAT_HIT.get(); }
    @Override protected SoundEvent getDeathSound() { return ModSounds.SHADOW_DIE.get(); }

    @Override public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server && (deathTime == 3 || deathTime == 6)) {
            int distance = deathTime / 3;
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                server.sendParticles(new DustParticleOptions(new Vector3f(.31F, .34F, .4F), .8F),
                        getX() + direction.getStepX() * distance, getY() + .22, getZ() + direction.getStepZ() * distance,
                        8, .12, .16, .12, .025);
            }
        }
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("NextShot", remaining);
        tag.put("SniperMovement", movement.save());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        remaining = tag.contains("NextShot") ? Math.max(0, tag.getInt("NextShot")) : 20;
        movement.load(tag.getCompound("SniperMovement"));
    }
}
