package com.stardew.craft.combat.skill.handler;

import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.equipment.EquipmentMobEffectHandler;
import com.stardew.craft.combat.equipment.EquipmentNegativeStatusProtection;
import com.stardew.craft.combat.skill.SkillContext;
import com.stardew.craft.combat.skill.WeaponDamageSnapshot;
import com.stardew.craft.combat.skill.WeaponSkillDamage;
import com.stardew.craft.combat.skill.WeaponSkillAnimationDispatcher;
import com.stardew.craft.combat.skill.WeaponGroundContact;
import com.stardew.craft.combat.skill.runtime.DeferredSkillCooldown;
import com.stardew.craft.combat.skill.runtime.SkillExecutionContext;
import com.stardew.craft.combat.skill.runtime.SkillInstance;
import com.stardew.craft.combat.skill.runtime.SkillTickResult;
import com.stardew.craft.combat.skill.runtime.WeaponSkillRuntime;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

/** One charged Femur Slam and its deferred cooldown transaction. */
final class FemurSlamExecutionState
        implements SkillInstance.ExecutionState {
    private final long fireTick;
    private final DeferredSkillCooldown cooldown;
    private final Set<UUID> eligibleHitTargets = new LinkedHashSet<>();
    private final Map<UUID, LivingEntity> appliedTargets =
            new LinkedHashMap<>();
    private boolean collectingAppliedHits;
    private boolean settled;
    private boolean advancing;

    FemurSlamExecutionState(
            long nowTick,
            int chargeTicks,
            DeferredSkillCooldown cooldown
    ) {
        this.fireTick = nowTick + Math.max(1, chargeTicks);
        this.cooldown = Objects.requireNonNull(cooldown, "cooldown");
    }

    SkillTickResult advance(SkillExecutionContext context) {
        if (settled) {
            return SkillTickResult.COMPLETE;
        }
        if (advancing) {
            return SkillTickResult.CONTINUE;
        }

        advancing = true;
        try {
            return switch (tickDecision(
                    fireTick,
                    context.nowTick(),
                    context.player().isUsingItem()
            )) {
                case WAIT -> SkillTickResult.CONTINUE;
                case CANCEL -> {
                    cancel(context.player());
                    yield SkillTickResult.CANCEL;
                }
                case FIRE -> fire(context);
            };
        } finally {
            advancing = false;
        }
    }

    void cancel(ServerPlayer player) {
        if (settled) {
            player.stopUsingItem();
            return;
        }
        settled = true;
        try {
            WeaponSkillRuntime.abandonDeferredCooldown(cooldown);
        } finally {
            player.stopUsingItem();
        }
    }

    static TickDecision tickDecision(
            long fireTick,
            long nowTick,
            boolean usingItem
    ) {
        if (nowTick >= fireTick) {
            return TickDecision.FIRE;
        }
        return usingItem ? TickDecision.WAIT : TickDecision.CANCEL;
    }

    static SkillContext createHitContext(
            String skillId,
            float damageMultiplier
    ) {
        return SkillContext.builder()
                .skillId(skillId)
                .tier(SkillContext.SkillTier.MINOR)
                .damageMultiplier(damageMultiplier)
                .defaultKnockback(false)
                .build();
    }

    private SkillTickResult fire(SkillExecutionContext context) {
        settled = true;
        try {
            try {
                handleSlam(context);
            } finally {
                WeaponSkillRuntime.commitDeferredCooldown(
                        context.player(),
                        cooldown,
                        context.nowTick()
                );
            }
        } finally {
            context.player().stopUsingItem();
        }
        return SkillTickResult.COMPLETE;
    }

    private void handleSlam(SkillExecutionContext context) {
        ServerPlayer player = context.player();
        player.swing(InteractionHand.MAIN_HAND, true);
        player.stopUsingItem();

        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }

        WeaponSkillAnimationDispatcher.sendSkillAnim(player, context.weaponId().getPath(), "femur_slam", 8);
        List<LivingEntity> targets = findTargetsInArc(
                player,
                FemurSlamSkillHandler.RANGE,
                FemurSlamSkillHandler.MIN_DOT
        );
        if (!targets.isEmpty()) {
            beginAppliedHitCollection(targets);
            WeaponDamageSnapshot weaponSnapshot = context.weaponSnapshot();
            try {
                for (LivingEntity target : targets) {
                    SkillContext hitContext = createHitContext(
                            context.skillData().getId(),
                            context.skillData().getDamagePercent() / 100.0F
                    );
                    WeaponSkillDamage.apply(
                            player,
                            target,
                            hitContext,
                            weaponSnapshot,
                            context.nowTick()
                                    + FemurSlamSkillHandler
                                            .HIT_CONTEXT_LIFETIME_TICKS,
                            WeaponSkillDamage.AttackGatePolicy
                                    .RESPECT_AT_IMPACT,
                            WeaponSkillDamage.HitCooldownPolicy.RESPECT_VANILLA
                    );
                }
            } finally {
                try {
                    settleAppliedControls(player);
                } finally {
                    clearAppliedHitCollection();
                }
            }
        }
        Vec3 look = player.getLookAngle();
        Vec3 forward = new Vec3(look.x, 0, look.z).normalize();
        var contact = WeaponGroundContact.find(level, player, player.position().add(forward.scale(0.85)));
        if (contact != null) {
            Vec3 point = contact.getLocation();
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new MeleeImpactPayload(
                    player.getId(), -1, context.nowTick(), MeleeImpactPayload.Kind.GROUND, context.weaponId().getPath(),
                    point.x, point.y, point.z, false));
        }

        level.playSound(
                null,
                player.blockPosition(),
                SoundEvents.IRON_GOLEM_ATTACK,
                SoundSource.PLAYERS,
                0.85F,
                0.9F
        );
        level.playSound(
                null,
                player.blockPosition(),
                SoundEvents.GENERIC_EXPLODE,
                SoundSource.PLAYERS,
                0.55F,
                0.85F
        );
    }

    boolean recordAppliedHit(LivingEntity target) {
        if (!collectingAppliedHits
                || target == null
                || !eligibleHitTargets.contains(target.getUUID())) {
            return false;
        }
        return appliedTargets.putIfAbsent(
                target.getUUID(),
                target
        ) == null;
    }

    private void beginAppliedHitCollection(List<LivingEntity> targets) {
        eligibleHitTargets.clear();
        appliedTargets.clear();
        targets.forEach(target ->
                eligibleHitTargets.add(target.getUUID())
        );
        collectingAppliedHits = true;
    }

    private void settleAppliedControls(ServerPlayer player) {
        boolean singleAppliedTarget = appliedTargets.size() == 1;
        for (LivingEntity target : appliedTargets.values()) {
            applyControl(player, target, singleAppliedTarget);
        }
    }

    private void clearAppliedHitCollection() {
        collectingAppliedHits = false;
        eligibleHitTargets.clear();
        appliedTargets.clear();
    }

    private static void applyControl(
            ServerPlayer player,
            LivingEntity target,
            boolean singleAppliedTarget
    ) {
        EquipmentNegativeStatusProtection.Decision protection =
                EquipmentNegativeStatusProtection.decide(
                        target,
                        FemurSlamSkillHandler.SLOW_TICKS
                );
        if (!protection.resisted()) {
            EquipmentMobEffectHandler.addPreAdjustedEffect(
                    target,
                    new MobEffectInstance(
                            MobEffects.MOVEMENT_SLOWDOWN,
                            protection.durationTicks(),
                            FemurSlamSkillHandler.SLOW_AMPLIFIER,
                            false,
                            true,
                            true
                    )
            );
            if (singleAppliedTarget) {
                int staggerTicks = protection.adjustRelatedDurationTicks(
                        FemurSlamSkillHandler.STAGGER_TICKS
                );
                if (staggerTicks > 0) {
                    EquipmentMobEffectHandler.addPreAdjustedEffect(
                            target,
                            new MobEffectInstance(
                                    MobEffects.DIG_SLOWDOWN,
                                    staggerTicks,
                                    FemurSlamSkillHandler.STAGGER_AMPLIFIER,
                                    false,
                                    true,
                                    true
                            )
                    );
                    target.setDeltaMovement(
                            0.0D,
                            target.getDeltaMovement().y,
                            0.0D
                    );
                    target.hasImpulse = true;
                }
            }
        }

        float knockback = singleAppliedTarget
                ? FemurSlamSkillHandler.KNOCKBACK_SINGLE
                : FemurSlamSkillHandler.KNOCKBACK_MULTI;
        applyKnockback(player, target, knockback);
    }

    private static void applyKnockback(
            Player player,
            LivingEntity target,
            float strength
    ) {
        double deltaX = player.getX() - target.getX();
        double deltaZ = player.getZ() - target.getZ();
        if (deltaX * deltaX + deltaZ * deltaZ > 0.0001D) {
            target.knockback(strength, deltaX, deltaZ);
        }
    }

    private static List<LivingEntity> findTargetsInArc(
            Player player,
            double range,
            double minimumDot
    ) {
        Vec3 origin = player.position();
        Vec3 look = player.getLookAngle();
        Vec3 flatLook = new Vec3(look.x, 0.0D, look.z).normalize();
        AABB bounds = player.getBoundingBox().inflate(
                range,
                1.25D,
                range
        );
        List<LivingEntity> targets = player.level().getEntitiesOfClass(
                LivingEntity.class,
                bounds,
                entity -> entity.isPickable() && entity != player
        );

        targets.removeIf(entity -> {
            Vec3 toTarget = entity.position().subtract(origin);
            double distanceSquared = toTarget.x * toTarget.x
                    + toTarget.z * toTarget.z;
            if (distanceSquared > range * range) {
                return true;
            }
            Vec3 flatToTarget = new Vec3(
                    toTarget.x,
                    0.0D,
                    toTarget.z
            );
            if (flatToTarget.lengthSqr() < 0.0001D) {
                return true;
            }
            return flatToTarget.normalize().dot(flatLook) < minimumDot;
        });

        targets.sort((first, second) -> Double.compare(
                first.distanceToSqr(player),
                second.distanceToSqr(player)
        ));
        return List.copyOf(targets);
    }

    enum TickDecision {
        WAIT,
        FIRE,
        CANCEL
    }
}
