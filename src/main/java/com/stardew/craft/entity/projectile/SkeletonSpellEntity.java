package com.stardew.craft.entity.projectile;

import com.stardew.craft.combat.WeaponCombatIdentity;
import com.stardew.craft.combat.equipment.EquipmentMobEffectHandler;
import com.stardew.craft.combat.equipment.EquipmentNegativeStatusProtection;
import com.stardew.craft.combat.equipment.YobaProtectionState;
import com.stardew.craft.combat.skill.YetiFreezeTracker;
import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.entity.monster.MineSkeletonEntity;
import com.stardew.craft.item.trinket.TrinketEffectHandler;
import com.stardew.craft.mining.MineFloorAddress;
import com.stardew.craft.mining.MineFloorDataManager;
import com.stardew.craft.monster.MonsterDamageSource;
import com.stardew.craft.monster.MonsterProjectileMovement;
import com.stardew.craft.monster.MonsterSpace;
import com.stardew.craft.player.PassOutService;
import java.util.ArrayDeque;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Skeleton.cs spell indices 14 and 9. Each shot keeps its own room and travel state. */
public final class SkeletonSpellEntity extends Projectile {
    private static final EntityDataAccessor<Boolean> FROST =
            SynchedEntityData.defineId(SkeletonSpellEntity.class, EntityDataSerializers.BOOLEAN);
    private static final double SPEED = 24.0 / 64;
    private static final int MAX_FROST_BOUNCES = 4, FREEZE_MS = 2_000;
    private int sourceFrames, bounces;
    private float damage;
    private MineFloorAddress room;
    private UUID generation;
    private final ArrayDeque<Vec3> tail = new ArrayDeque<>(4);
    private Vec3 clientDestination;

    public SkeletonSpellEntity(EntityType<? extends SkeletonSpellEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData() { this.entityData.define(FROST, false); }
    public boolean frost() { return entityData.get(FROST); }
    public int bouncesLeft() { return bounces; }
    public boolean collisionReady() { return sourceFrames * 16 > 100; }
    public List<Vec3> tail() { return List.copyOf(tail); }

    public void launch(MineSkeletonEntity caster, Player player, boolean frost) {
        setOwner(caster);
        entityData.set(FROST, frost);
        bounces = frost ? MAX_FROST_BOUNCES : 0;
        damage = frost ? 0 : 2 * caster.monsterState().stats().getDamage();
        var context = caster.monsterState().context();
        generation = context.generation();
        room = generation == null ? null : context.address();
        Vec3 origin = caster.position().add(0, 22.5 / 16 - getBbHeight() / 2, 0);
        Vec3 reach = Vec3.directionFromRotation(0, caster.getYRot()).scale(3.5 / 16);
        setPos(origin);
        if (MonsterSpace.blocks(this, getBoundingBox(), reach) == null) setPos(origin.add(reach));
        setDeltaMovement(MonsterSpace.aim(position().add(0, getBbHeight() / 2, 0), player.getBoundingBox(), SPEED));
    }

    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        if (level().isClientSide) clientDestination = new Vec3(x, y, z);
        else super.lerpTo(x, y, z, yaw, pitch, steps, teleport);
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) {
            Vec3 previous = new Vec3(xo, yo, zo);
            if (tail.isEmpty() || previous.distanceToSqr(tail.getFirst()) > 1e-6) {
                tail.addFirst(previous);
                if (tail.size() > 4) tail.removeLast();
            }
            if (clientDestination != null) {
                setPos(clientDestination);
                clientDestination = null;
            }
            return;
        }
        if (tickCount > 1200 || !server.hasChunkAt(blockPosition()) || !sameRoom(server, blockPosition())) {
            discard();
            return;
        }
        for (int step = 0; step < 3 && !isRemoved(); step++) {
            Vec3 delta = frost() ? ShamanCurseEntity.spatialStep(getDeltaMovement(), server.getGameTime(), step)
                    : getDeltaMovement().scale(1.0 / 3);
            if (!sameRoom(server, BlockPos.containing(position().add(delta)))) {
                discard();
                return;
            }
            sourceFrames++;
            var wall = MonsterProjectileMovement.step(this, delta, collisionReady(), room, this::hitPlayer);
            if (wall != null) {
                if (bounces == 0) burst(server);
                else {
                    bounces--;
                    var velocity = getDeltaMovement();
                    if (velocity.dot(wall.normal()) < 0) setDeltaMovement(MonsterSpace.reflect(velocity, wall.normal()));
                    hurtMarked = true;
                }
            }
        }
    }

    private boolean sameRoom(ServerLevel level, BlockPos pos) {
        if (room == null) return true;
        if (!room.equals(MineFloorAddress.at(pos))) return false;
        var data = MineFloorDataManager.get(level).getFloorData(room);
        return data != null && generation.equals(data.generationId());
    }

    boolean hitPlayer(ServerPlayer player) {
        if (isRemoved()) return false;
        if (frost()) {
            if (player.hasEffect(ModMobEffects.SQUID_INK_RAVIOLI.get())
                    || TrinketEffectHandler.blocksNegativeEffects(player)) return false;
            var protection = EquipmentNegativeStatusProtection.decideMilliseconds(player, FREEZE_MS);
            if (protection.resisted()) return false;
            YetiFreezeTracker.applyPreAdjusted(player, level().getGameTime(), protection.durationTicks(),
                    YetiFreezeTracker.PresentationPolicy.SYNC_FREEZE_OVERLAY);
            EquipmentMobEffectHandler.addPreAdjustedEffect(player,
                    new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, protection.durationTicks(), 255));
            playSound(SoundEvents.GLASS_BREAK, .6F, 1.45F);
        } else {
            if (player.invulnerableTime <= 0 && !YobaProtectionState.isActive(player, level().getGameTime())
                    && !PassOutService.isKnockedOut(player) && !PassOutService.isInCombatDeathRecovery(player)
                    && !(player.isUsingItem() && player.getUseItem().getUseAnimation() == UseAnim.EAT)) {
                var owner = getOwner() instanceof LivingEntity living ? living : null;
                var attack = new MonsterDamageSource(damageSources().mobProjectile(this, owner),
                        MonsterDamageSource.Kind.PROJECTILE, damage);
                player.hurt(attack, damage);
            }
            playSound(com.stardew.craft.sound.ModSounds.FIREBALL.get(), .7F, 1.2F);
        }
        burst(player.serverLevel());
        return true;
    }

    @Override public boolean isPickable() { return !isRemoved(); }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel) || isRemoved() || !(source.getEntity() instanceof Player player)
                || !(WeaponCombatIdentity.isWeapon(player.getMainHandItem())
                || player.getMainHandItem().getItem() instanceof SwordItem)) return false;
        breakByWeapon();
        return true;
    }

    public void breakByWeapon() {
        if (level() instanceof ServerLevel server && !isRemoved()) burst(server);
    }

    private void burst(ServerLevel server) {
        var color = frost() ? new Vector3f(.17F, .71F, .97F) : new Vector3f(.69F, .88F, 1F);
        server.sendParticles(new DustParticleOptions(color, .72F),
                getX(), getY() + getBbHeight() / 2, getZ(), 8, .16, .15, .16, .04);
        discard();
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Frost", frost());
        tag.putInt("SourceFrames", sourceFrames);
        tag.putInt("Bounces", bounces);
        tag.putFloat("Damage", damage);
        if (room != null) {
            tag.putInt("Floor", room.number());
            tag.putInt("Wing", room.wing());
            tag.putUUID("Generation", generation);
        }
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(FROST, tag.getBoolean("Frost"));
        sourceFrames = Math.max(0, tag.getInt("SourceFrames"));
        bounces = com.stardew.craft.port.PortJava.clamp(tag.getInt("Bounces"), 0, MAX_FROST_BOUNCES);
        damage = tag.getFloat("Damage");
        if (tag.hasUUID("Generation")) {
            room = new MineFloorAddress(tag.getInt("Wing"), tag.getInt("Floor"));
            generation = tag.getUUID("Generation");
        }
    }
}
