package com.stardew.craft.animal.runtime;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import com.stardew.craft.building.runtime.*;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.animal.rule.AnimalParityRules;
import net.minecraft.core.BlockPos;
import java.util.UUID;

/** Shared movement/controller for builtin and addon entity projections. */
public final class LivestockBrain {
    private final PathfinderMob entity;
    private net.minecraft.core.BlockPos grassTarget;
    private int eatingUntil,diggingUntil;
    private boolean returning;
    private UUID followTarget;
    private BlockPos followPosition;
    private int nextFollowScan;
    public LivestockBrain(PathfinderMob entity){this.entity=entity;}
    private void eating(boolean value){
        if(entity instanceof LivestockEntity builtin)builtin.setEating(value);
        else if(value&&entity instanceof com.stardew.craft.entity.animal.BaseCoopAnimalEntity addon)addon.triggerForageAnimation();
    }
    public void tick(){
        if (!(entity.level() instanceof ServerLevel level) || entity.tickCount % 20 != 0) return;
        var animal = LivestockWorldData.get(level.getServer()).find(entity.getUUID());
        var buildings = BuildingWorldData.get(level.getServer());
        var home = animal == null ? null : buildings.find(animal.home());
        if (animal != null && !animal.species().known()) {entity.discard();return;}
        if (home == null || !home.farmId().equals(animal.farm())) { entity.discard(); return; }
        LivestockProjection.refresh(entity,animal);
        if (LivestockHomes.suspended(buildings, home)) { entity.getNavigation().stop(); entity.discard(); return; }
        if (!animal.species().hasDefaultBehavior()) { entity.getNavigation().stop(); return; }
        var bounds = LivestockHomes.bounds(home); var farm = LivestockOutdoors.farm(level.getServer(), home);
        if (farm == null) { entity.getNavigation().stop(); return; }
        if (!farm.contains(entity.blockPosition())
                || level.getBlockCollisions(entity, entity.getBoundingBox()).iterator().hasNext()) {
            var safe = LivestockHomes.spawn(level, home, animal.species(), animal.baby()); entity.getNavigation().stop();
            if (safe != null) { entity.teleportTo(safe.getX() + .5, safe.getY(), safe.getZ() + .5); grassTarget = null; }
        }
        var data = LivestockWorldData.get(level.getServer());
        var changed = LivestockOutdoors.environment(level, home, animal, entity.blockPosition()); if (!changed.equals(animal)) data.put(changed); animal = changed;
        boolean outside = !bounds.contains(entity.blockPosition());
        if (AnimalParityRules.shouldSleep(StardewTimeManager.get().getCurrentTime())) {
            entity.getNavigation().stop(); entity.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            grassTarget = null; eatingUntil = 0; diggingUntil = 0; returning = false; clearFollow(); eating(false);
            return;
        }
        if (outside && LivestockOutdoors.shouldReturn(level, home.id())) {
            if (!returning) entity.getNavigation().stop();
            returning = true; grassTarget = null; eatingUntil = 0; diggingUntil = 0; clearFollow(); eating(false);
            if (data.outdoorsAllowed(home.id()) && entity.getNavigation().isDone()) {
                var inside = LivestockOutdoors.reachableHome(level, farm, home, entity.blockPosition(), animal.species().dimensions(animal.baby()));
                if (inside != null) LivestockOutdoors.navigate(entity, farm, home, inside, true);
            }
            return;
        }
        returning = false;
        if (diggingUntil > 0) {
            entity.getNavigation().stop();
            if (entity.tickCount < diggingUntil) { eating(true); return; }
            LivestockTruffles.dig(level, animal, home, entity.blockPosition()); diggingUntil = 0; return;
        }
        if (LivestockTruffles.eligible(level, animal, home, entity.blockPosition()) && LivestockTruffles.roll(level, 20)) {
            diggingUntil = entity.tickCount + 30; entity.getNavigation().stop(); eating(true); return;
        }
        eating(entity.tickCount < eatingUntil);
        if (entity.tickCount < eatingUntil) { entity.getNavigation().stop(); return; }
        boolean canLeave = LivestockOutdoors.mayLeave(level, home.id());
        if (grassTarget != null && grassTarget.distToCenterSqr(entity.position()) < 2.5) {
            var fed = LivestockOutdoors.graze(level, animal, grassTarget);
            if (!fed.equals(animal)) { data.put(fed); eatingUntil = entity.tickCount + 20; eating(true); entity.getNavigation().stop(); }
            grassTarget = null; return;
        }
        if (grassTarget != null && !entity.getNavigation().isDone()) return;
        if (entity.getNavigation().isDone() && canLeave && animal.species().grassAmount() > 0 && animal.care().fullness() < 195 && entity.getRandom().nextInt(3) == 0) {
            grassTarget = LivestockOutdoors.reachableGrass(level, farm, home, entity.blockPosition(), animal.species().dimensions(animal.baby()));
            if (grassTarget != null && LivestockOutdoors.navigate(entity, farm, home, grassTarget, true)) { clearFollow(); return; }
            grassTarget = null;
        }
        if (follow(level, farm, home, animal, outside)) return;
        if (!entity.getNavigation().isDone() || entity.getRandom().nextInt(3) != 0) return;
        var target = entity.blockPosition().offset(entity.getRandom().nextInt(9) - 4, entity.getRandom().nextInt(3) - 1, entity.getRandom().nextInt(9) - 4);
        LivestockOutdoors.navigate(entity, farm, home, target, canLeave || outside);
    }

    private void clearFollow() { followTarget = null; followPosition = null; }

    /** FarmAnimal.behaviors/MovePosition: opted-in babies follow a nearby adult of the same type. */
    private boolean follow(ServerLevel level, com.stardew.craft.farm.FarmInstance farm, BuildingRecord home, LivestockRecord animal, boolean outside) {
        if (!outside || !AnimalParityRules.canFollowAdult(animal.species().definition(), animal.baby())) { clearFollow(); return false; }
        if (entity.tickCount < nextFollowScan) return followTarget != null;
        nextFollowScan = entity.tickCount + 20 + entity.getRandom().nextInt(41);
        var data = LivestockWorldData.get(level.getServer());
        boolean wasFollowing = followTarget != null;
        var adult = followTarget == null ? null : data.find(followTarget);
        var projection = adult == null ? null : level.getEntity(adult.id());
        if (!validAdult(level, farm, animal, adult, projection)) {
            if (wasFollowing) entity.getNavigation().stop();
            clearFollow(); projection = null;
        }
        // Grass/return controllers take priority; do not interrupt an unrelated active path.
        if (followTarget == null && !entity.getNavigation().isDone()) return false;
        if (followTarget == null) for (var candidate : data.all()) {
            var target = level.getEntity(candidate.id());
            if (validAdult(level, farm, animal, candidate, target)
                    && Math.abs(target.getX() - entity.getX()) <= 4 && Math.abs(target.getZ() - entity.getZ()) <= 4
                    && Math.abs(target.getY() - entity.getY()) <= 2) {
                followTarget = candidate.id(); projection = target; break;
            }
        }
        if (projection == null) return wasFollowing;
        var adultPos = projection.blockPosition();
        if (followPosition != null && Math.abs(followPosition.getX() - adultPos.getX()) <= 2
                && Math.abs(followPosition.getZ() - adultPos.getZ()) <= 2 && !entity.getNavigation().isDone()) return true;
        entity.getNavigation().stop(); followPosition = null;
        for (int attempt = 0; attempt < 12; attempt++) {
            var target = adultPos.offset(entity.getRandom().nextInt(5) - 2, 0, entity.getRandom().nextInt(5) - 2);
            if (LivestockHomes.bounds(home).contains(target) || target.distToCenterSqr(entity.position()) < 1) continue;
            if (LivestockOutdoors.navigate(entity, farm, home, target, true)) { followPosition = target; break; }
        }
        return true;
    }

    private boolean validAdult(ServerLevel level, com.stardew.craft.farm.FarmInstance farm, LivestockRecord baby, LivestockRecord adult, net.minecraft.world.entity.Entity projection) {
        if (adult == null || adult.baby() || adult.species() != baby.species() || !adult.farm().equals(baby.farm())
                || projection == null || !projection.isAlive() || !farm.contains(projection.blockPosition())) return false;
        var buildings = BuildingWorldData.get(level.getServer()); var home = buildings.find(adult.home());
        return !LivestockHomes.suspended(buildings, home) && !LivestockHomes.bounds(home).contains(projection.blockPosition());
    }
}
