package com.stardew.craft.combat.skill.runtime;

import com.stardew.craft.entity.monster.RoyalSerpentEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public final class SkillTargeting {
    private SkillTargeting() {}

    /**
     * Exact extraction of the legacy line target selection used by Forest Blessing.
     */
    public static LivingEntity findTargetEntity(Player player, double range) {
        Vec3 eyePosition = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 end = eyePosition.add(look.scale(range));
        AABB box = player.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
                player.level(),
                player,
                eyePosition,
                end,
                box,
                SkillTargeting::isTargetable
        );
        return hit == null ? null : owner(hit.getEntity());
    }

    /**
     * Exact extraction of the legacy forward-volume nearest-target selection.
     */
    public static LivingEntity findNearestTargetInFront(Player player, double range) {
        Vec3 origin = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        AABB box = player.getBoundingBox()
                .expandTowards(look.scale(range))
                .inflate(1.0D, 1.0D, 1.0D);
        LivingEntity closest = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity hitbox : player.level().getEntities(player, box, SkillTargeting::isTargetable)) {
            double distance = aimPoint(hitbox).distanceToSqr(origin);
            if (distance <= range * range && distance < bestDistance) {
                bestDistance = distance;
                closest = owner(hitbox);
            }
        }
        return closest;
    }

    /**
     * Exact extraction of the legacy forward-arc selection used by Crescent Slash.
     */
    public static List<LivingEntity> findTargetsInArc(Player player, double range, double minimumDot) {
        Vec3 origin = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        AABB box = player.getBoundingBox().inflate(range, range * 0.75, range);
        var distance = new LinkedHashMap<LivingEntity, Double>();
        for (Entity hitbox : player.level().getEntities(player, box, SkillTargeting::isTargetable)) {
            Vec3 to = aimPoint(hitbox).subtract(origin);
            if (to.lengthSqr() <= range * range && to.normalize().dot(look) >= minimumDot) {
                distance.merge(owner(hitbox), hitbox.distanceToSqr(player), Math::min);
            }
        }
        var targets = new ArrayList<>(distance.keySet());
        targets.sort(Comparator.comparingDouble(distance::get));
        return targets;
    }

    private static boolean isTargetable(Entity entity) {
        return entity.isPickable() && (entity instanceof LivingEntity || entity instanceof RoyalSerpentEntity.Link);
    }

    private static LivingEntity owner(Entity hitbox) {
        return hitbox instanceof RoyalSerpentEntity.Link link ? link.getParent() : (LivingEntity)hitbox;
    }

    private static Vec3 aimPoint(Entity hitbox) {
        return hitbox instanceof RoyalSerpentEntity.Link ? hitbox.getBoundingBox().getCenter() : hitbox.getEyePosition();
    }
}
