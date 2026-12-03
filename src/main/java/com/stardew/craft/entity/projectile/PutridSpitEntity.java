package com.stardew.craft.entity.projectile;

import com.stardew.craft.combat.DimensionDamageMapper;
import com.stardew.craft.combat.debuff.DebuffType;
import com.stardew.craft.combat.equipment.EquipmentMobEffectHandler;
import com.stardew.craft.combat.equipment.EquipmentNegativeStatusProtection;
import com.stardew.craft.combat.equipment.YobaProtectionState;
import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.entity.monster.MineGhostEntity;
import com.stardew.craft.item.trinket.TrinketEffectHandler;
import com.stardew.craft.mining.MineFloorAddress;
import com.stardew.craft.mining.MineFloorDataManager;
import com.stardew.craft.monster.MonsterDamageSource;
import com.stardew.craft.monster.MonsterProjectileMovement;
import com.stardew.craft.player.PassOutService;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.sound.ModSounds;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class PutridSpitEntity extends Projectile {
    private static final int MAX_RANGE = 192;
    private static final int STEP = 6;
    private int distance;
    private float damage;
    private MineFloorAddress room;
    private UUID generation;

    public PutridSpitEntity(EntityType<? extends PutridSpitEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData() {}

    public void launch(MineGhostEntity caster, Vec3 heading) {
        setOwner(caster);
        var context = caster.monsterState().context();
        generation = context.generation();
        if (generation != null) room = context.address();
        damage = caster.monsterState().stats().getDamage();
        setPos(caster.position().add(0, MineGhostEntity.SPIT_HEIGHT - getBbHeight() / 2, 0));
        setDeltaMovement(heading.normalize().scale(3D * STEP / 64));
    }

    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        super.lerpTo(x, y, z, yaw, pitch, 1, teleport);
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        if (room != null) {
            var data = MineFloorDataManager.get(server).getFloorData(room);
            if (!room.equals(MineFloorAddress.at(blockPosition())) || data == null || !generation.equals(data.generationId())) {
                discard();
                return;
            }
        }
        for (int substep = 0; substep < 3 && !isRemoved(); substep++) {
            if ((distance += STEP) >= MAX_RANGE) {
                discard();
                break;
            }
            var hitWall = MonsterProjectileMovement.step(this, getDeltaMovement().scale(1D / 3), true,
                    room, this::hitPlayer);
            if (hitWall != null) {
                dissipate();
                break;
            }
        }
    }

    boolean hitPlayer(ServerPlayer player) {
        if (player.invulnerableTime > 0 || YobaProtectionState.isActive(player, level().getGameTime())
                || PassOutService.isKnockedOut(player) || PassOutService.isInCombatDeathRecovery(player)) return false;
        if (player.isUsingItem()) {
            var use = player.getUseItem().getUseAnimation();
            if (use == UseAnim.EAT || use == UseAnim.DRINK) return false;
        }
        var caster = getOwner() instanceof LivingEntity owner ? owner : null;
        var attack = new MonsterDamageSource(player.damageSources().mobProjectile(this, caster),
                MonsterDamageSource.Kind.PROJECTILE, damage);
        // In Stardew dimensions Minecraft's hurt return value can still be true after custom damage was canceled.
        boolean customHealth = DimensionDamageMapper.isInStardewDimension(player);
        int before = customHealth ? PlayerStardewDataAPI.getHealth(player) : 0;
        boolean accepted = player.hurt(attack, damage);
        if (customHealth ? PlayerStardewDataAPI.getHealth(player) >= before : !accepted) return false;
        var protection = EquipmentNegativeStatusProtection.decideMilliseconds(player, DebuffType.NAUSEATED.getDefaultDuration());
        if (!protection.resisted() && !player.hasEffect(ModMobEffects.SQUID_INK_RAVIOLI.get())
                && !TrinketEffectHandler.blocksNegativeEffects(player)) {
            EquipmentMobEffectHandler.addPreAdjustedEffect(player,
                    new MobEffectInstance(ModMobEffects.NAUSEATED.get(), protection.durationTicks(), 0));
            playSound(ModSounds.DEBUFF_HIT.get(), .65F, .95F);
        }
        dissipate();
        return true;
    }

    private void dissipate() {
        ((ServerLevel) level()).sendParticles(new DustParticleOptions(new Vector3f(.58F, .77F, .20F), .65F),
                getX(), getY(), getZ(), 8, .15, .16, .15, .04);
        discard();
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Travel", distance);
        tag.putFloat("Damage", damage);
        if (room != null) {
            tag.putInt("Floor", room.number());
            tag.putInt("Wing", room.wing());
            tag.putUUID("Generation", generation);
        }
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        distance = tag.getInt("Travel");
        damage = tag.getFloat("Damage");
        if (tag.hasUUID("Generation")) {
            room = new MineFloorAddress(tag.getInt("Wing"), tag.getInt("Floor"));
            generation = tag.getUUID("Generation");
        }
    }
}
