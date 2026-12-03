package com.stardew.craft.entity.projectile;

import com.stardew.craft.combat.DimensionDamageMapper;
import com.stardew.craft.combat.equipment.EquipmentMobEffectHandler;
import com.stardew.craft.combat.equipment.EquipmentNegativeStatusProtection;
import com.stardew.craft.combat.equipment.YobaProtectionState;
import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.entity.monster.MineShadowSniperEntity;
import com.stardew.craft.item.trinket.TrinketEffectHandler;
import com.stardew.craft.mining.MineFloorAddress;
import com.stardew.craft.mining.MineFloorDataManager;
import com.stardew.craft.monster.MonsterDamageSource;
import com.stardew.craft.monster.MonsterProjectileMovement;
import com.stardew.craft.player.PassOutService;
import com.stardew.craft.player.PlayerStardewDataAPI;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Cardinal twelve-pixel source shot, with continuous collision in the Minecraft room. */
public final class ShadowBoltEntity extends Projectile {
    private static final double SOURCE_STEP = 12.0 / 64;
    private static final int DARKNESS_MS = 5_000;
    private double remaining = 10;
    private float damage;
    private MineFloorAddress room;
    private UUID generation;

    public ShadowBoltEntity(EntityType<? extends ShadowBoltEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    @Override protected void defineSynchedData() {}

    public void launch(MineShadowSniperEntity owner, Direction direction) {
        setOwner(owner);
        var context = owner.monsterState().context();
        generation = context.generation();
        if (generation != null) room = context.address();
        damage = owner.monsterState().stats().getDamage();
        Vec3 heading = Vec3.atLowerCornerOf(direction.getNormal());
        setPos(owner.position().add(heading.scale(.36)).add(0, MineShadowSniperEntity.BOLT_HEIGHT - getBbHeight() / 2, 0));
        setDeltaMovement(heading.scale(3 * SOURCE_STEP));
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
            double distance = Math.min(remaining, SOURCE_STEP);
            var wall = MonsterProjectileMovement.step(this, getDeltaMovement().normalize().scale(distance),
                    true, room, this::hit);
            remaining -= distance;
            if (wall != null) impact(server);
            else if (remaining <= 0) discard();
        }
    }

    private boolean hit(ServerPlayer player) {
        if (player.invulnerableTime <= 0 && !YobaProtectionState.isActive(player, level().getGameTime())
                && !PassOutService.isKnockedOut(player) && !PassOutService.isInCombatDeathRecovery(player)) {
            var owner = getOwner() instanceof LivingEntity mob ? mob : null;
            var attack = new MonsterDamageSource(player.damageSources().mobProjectile(this, owner),
                    MonsterDamageSource.Kind.PROJECTILE, damage);
            boolean stardew = DimensionDamageMapper.isInStardewDimension(player);
            int before = stardew ? PlayerStardewDataAPI.getHealth(player) : 0;
            boolean accepted = player.hurt(attack, damage);
            if ((stardew ? PlayerStardewDataAPI.getHealth(player) < before : accepted)
                    && !player.hasEffect(ModMobEffects.SQUID_INK_RAVIOLI.get())
                    && !TrinketEffectHandler.blocksNegativeEffects(player)) {
                var protection = EquipmentNegativeStatusProtection.decideMilliseconds(player, DARKNESS_MS);
                if (!protection.resisted()) EquipmentMobEffectHandler.addPreAdjustedEffect(player,
                        new MobEffectInstance(MobEffects.DARKNESS, protection.durationTicks(), 0));
            }
        }
        impact(player.serverLevel());
        return true;
    }

    private void impact(ServerLevel level) {
        level.sendParticles(new DustParticleOptions(new Vector3f(.65F, .61F, .75F), .72F),
                getX(), getY() + getBbHeight() / 2, getZ(), 6, .10, .10, .10, .025);
        discard();
    }

    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putDouble("Remaining", remaining);
        tag.putFloat("Damage", damage);
        if (room != null) {
            tag.putInt("Floor", room.number());
            tag.putInt("Wing", room.wing());
            tag.putUUID("Generation", generation);
        }
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        remaining = tag.getDouble("Remaining");
        damage = tag.getFloat("Damage");
        if (tag.hasUUID("Generation")) {
            room = new MineFloorAddress(tag.getInt("Wing"), tag.getInt("Floor"));
            generation = tag.getUUID("Generation");
        }
    }
}
