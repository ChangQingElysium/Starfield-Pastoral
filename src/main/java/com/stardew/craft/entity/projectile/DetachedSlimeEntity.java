package com.stardew.craft.entity.projectile;

import com.stardew.craft.combat.debuff.DebuffType;
import com.stardew.craft.combat.equipment.EquipmentMobEffectHandler;
import com.stardew.craft.combat.equipment.EquipmentNegativeStatusProtection;
import com.stardew.craft.combat.equipment.YobaProtectionState;
import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.monster.GreenSlimeEntity;
import com.stardew.craft.item.trinket.TrinketEffectHandler;
import com.stardew.craft.monster.MonsterDamageSource;
import com.stardew.craft.monster.MonsterProjectileMovement;
import com.stardew.craft.monster.MonsterSpace;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.weather.ModParticles;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** GreenSlime.OnAttacked emits a BasicProjectile with a short melee grace period. */
public final class DetachedSlimeEntity extends Projectile {
    private static final EntityDataAccessor<Integer> COLOR =
            SynchedEntityData.defineId(DetachedSlimeEntity.class, EntityDataSerializers.INT);
    private MineProjectileBinding binding;
    private int damage, frames;
    private int bounces = 3;
    private boolean slimed;

    public DetachedSlimeEntity(EntityType<? extends DetachedSlimeEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    public static void launch(ServerLevel level, GreenSlimeEntity slime, Vec3 direction) {
        var shot = new DetachedSlimeEntity(ModEntities.DETACHED_SLIME.get(), level);
        shot.setOwner(slime);
        shot.binding = MineProjectileBinding.from(slime.monsterState().context());
        shot.setPos(slime.getX(), slime.getY() + .375 - shot.getBbHeight() / 2, slime.getZ());
        Vec3 horizontal = direction.multiply(1, 0, 1).normalize();
        shot.setDeltaMovement(horizontal.lengthSqr() == 0 ? new Vec3(0, 0, -.25) : horizontal.scale(.25));
        shot.entityData.set(COLOR, slime.color());
        shot.damage = (int) slime.getAttributeValue(Attributes.ATTACK_DAMAGE) / 3 * 2;
        shot.slimed = slime.getRandom().nextBoolean();
        level.addFreshEntity(shot);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(COLOR, 0xffffff);
    }

    public int color() { return entityData.get(COLOR); }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            setPos(position().add(getDeltaMovement().scale(3)));
            return;
        }
        if (binding != null && !binding.exists(level) || !level.hasChunkAt(blockPosition()) || frames >= 3600) {
            discard();
            return;
        }
        for (int step = 0; step < 3 && !isRemoved(); step++) {
            boolean active = ++frames * 16 > 100;
            var wall = MonsterProjectileMovement.step(this, getDeltaMovement(), active,
                    binding == null ? null : binding.room(), this::hitPlayer, active);
            if (wall == null) continue;
            if (bounces == 0) {
                burst(level);
                discard();
                return;
            }
            bounces--;
            setDeltaMovement(MonsterSpace.reflect(getDeltaMovement(), wall.normal()));
            hurtMarked = true;
        }
    }

    private boolean hitPlayer(ServerPlayer player) {
        if (player.invulnerableTime > 0 || YobaProtectionState.isActive(player, level().getGameTime())
                || player.isUsingItem() && player.getUseItem().getUseAnimation() == UseAnim.EAT) return false;
        if (slimed && !player.hasEffect(ModMobEffects.SQUID_INK_RAVIOLI)
                && !TrinketEffectHandler.blocksNegativeEffects(player)) {
            var protection = EquipmentNegativeStatusProtection.decideMilliseconds(player, DebuffType.SLIMED.getDefaultDuration());
            if (!protection.resisted()) {
                EquipmentMobEffectHandler.addPreAdjustedEffect(player,
                        new MobEffectInstance(ModMobEffects.SLIMED, protection.durationTicks(), 0));
                playSound(ModSounds.DEBUFF_HIT.get(), 1, 1);
            }
        }
        var hit = new MonsterDamageSource(damageSources().mobProjectile(this, null),
                MonsterDamageSource.Kind.PROJECTILE, damage);
        player.hurt(hit, hit.baseDamage());
        burst(player.serverLevel());
        discard();
        return true;
    }

    public void breakByWeapon() {
        if (frames < 6 || isRemoved() || !(level() instanceof ServerLevel level)) return;
        burst(level);
        discard();
    }

    private void burst(ServerLevel level) {
        level.sendParticles(ModParticles.SQUID_FIREBALL_IMPACT.get(), getX(), getY() + .54, getZ(), 1, 0, 0, 0, 0);
        level.sendParticles(new DustParticleOptions(new Vector3f(1), .22f),
                getX(), getY() + .54, getZ(), 6, .07, .07, .07, .08);
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Color", color());
        tag.putInt("Damage", damage);
        tag.putInt("Frames", frames);
        tag.putInt("Bounces", bounces);
        tag.putBoolean("Slimed", slimed);
        if (binding != null) binding.save(tag);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(COLOR, tag.getInt("Color"));
        damage = tag.getInt("Damage");
        frames = tag.getInt("Frames");
        bounces = tag.getInt("Bounces");
        slimed = tag.getBoolean("Slimed");
        binding = MineProjectileBinding.load(tag, blockPosition());
    }
}
