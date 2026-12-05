package com.stardew.craft.animal.runtime;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import com.stardew.craft.building.runtime.*;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.animal.rule.AnimalParityRules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;

/** Shared movement/controller for builtin and addon entity projections. */
public final class LivestockBrain {
    private final PathfinderMob entity;
    private DuckSwimming swimming;
    boolean crossingWater(BlockPos pos) { return swimming != null && swimming.crossing(pos); }
    private BlockPos lastCell;
    private BlockPos grassTarget;
    // Only the approach is transient. Nothing is reserved or owed until contact.
    private record Bite(BlockPos patch, UUID home, LivestockSpecies species, boolean baby, int day, int tick) {}
    private Bite bite;
    private int eatingUntil, diggingUntil;
    private BlockPos digSite;
    private boolean returning;
    private UUID followTarget;
    private BlockPos followPosition;
    private int nextFollowScan;
    public LivestockBrain(PathfinderMob entity){this.entity=entity;}
    private void eating(boolean value){
        if(entity instanceof LivestockEntity builtin)builtin.setEating(value);
        else if(value&&entity instanceof com.stardew.craft.entity.animal.BaseCoopAnimalEntity addon)addon.triggerForageAnimation();
    }
    private void recordCrossing(ServerLevel level, BlockPos cell) {
        var buildings = BuildingWorldData.peek(level.getServer());
        if (buildings == null) return;
        var data = LivestockWorldData.get(level.getServer());
        var animal = data.find(entity.getUUID());
        if (animal == null || animal.location() == null || !animal.species().hasDefaultBehavior()) return;
        var home = buildings.find(animal.home());
        if (!animal.livesIn(home) || LivestockHomes.suspended(buildings, home)
                || !level.dimension().location().equals(home.dimension())) return;
        boolean outside = !LivestockHomes.bounds(home).contains(cell);
        if (outside != animal.location().outside())
            data.put(LivestockOutdoors.environment(level, home, animal, cell));
    }

    private boolean canBite(ServerLevel level, BlockPos patch) {
        if (entity.blockPosition().getY() != patch.getY()) return false;
        if (entity.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(patch))) return true;
        if (!(entity instanceof LivestockEntity resident)) return false;
        var motion = LivestockMotion.forAnimal(resident.species(), resident.isBaby());
        if (motion == null || motion.grazingReach() <= 0) return false;
        var target = Vec3.atBottomCenterOf(patch);
        if (entity.position().distanceToSqr(target) > motion.grazingReach() * motion.grazingReach()) return false;
        var hit = level.clip(new ClipContext(entity.position().add(0, .45, 0), target.add(0, .25, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(patch);
    }

    private void facePatch(BlockPos patch) {
        double dx = patch.getX() + .5 - entity.getX(), dz = patch.getZ() + .5 - entity.getZ();
        if (dx * dx + dz * dz < .04) return;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        entity.setYRot(yaw);
        entity.setYBodyRot(yaw);
        entity.setYHeadRot(yaw);
    }

    private void stopEating() {
        bite = null;
        eatingUntil = 0;
        eating(false);
    }

    private void tickBite(ServerLevel level, boolean asleep) {
        var pending = bite;
        if (pending == null) return;
        if (asleep || entity.isInWater() || !canBite(level, pending.patch())
                || entity instanceof LivestockEntity resident && resident.inHarvestAnimation()) {
            stopEating();
            return;
        }
        facePatch(pending.patch());
        if (entity.tickCount < pending.tick()) return;
        bite = null;
        // Re-read both ledgers and the actual patch. Another resident can finish first,
        // and a player can move the animal, close the door or repair the barn mid-clip.
        var data = LivestockWorldData.get(level.getServer());
        var animal = data.find(entity.getUUID());
        var buildings = BuildingWorldData.get(level.getServer());
        var home = buildings.find(pending.home());
        if (animal == null || !animal.livesIn(home) || LivestockHomes.suspended(buildings, home)
                || data.pendingHome(pending.home()) || !level.dimension().location().equals(home.dimension())
                || animal.species() != pending.species() || animal.baby() != pending.baby()
                || StardewTimeManager.get().getAbsoluteDay() != pending.day()
                || LivestockHomes.bounds(home).contains(entity.blockPosition())
                || LivestockOutdoors.shouldReturn(level, home.id()) || animal.care().fullness() >= 195) {
            stopEating();
            return;
        }
        var fed = LivestockOutdoors.graze(level, animal, pending.patch());
        if (fed.equals(animal)) stopEating();
        else data.put(fed);
    }

    void startDig() {
        digSite = entity.blockPosition();
        diggingUntil = entity.tickCount + 30;
        grassTarget = null;
        eatingUntil = 0;
        entity.getNavigation().stop();
        eating(false);
        if (entity instanceof LivestockEntity resident) resident.startRooting();
        else eating(true);
    }

    private void finishDig(boolean found) {
        digSite = null;
        diggingUntil = 0;
        if (entity instanceof LivestockEntity resident) resident.finishRooting(found);
        else eating(false);
    }

    public void tick(){
        if (!(entity.level() instanceof ServerLevel level)) return;
        boolean asleep = AnimalParityRules.shouldSleep(StardewTimeManager.get().getCurrentTime());
        if (entity instanceof LivestockEntity builtin) builtin.updateRest(asleep);
        tickBite(level, asleep);
        if (entity instanceof LivestockEntity duck && duck.isDuck()) {
            if (swimming == null) swimming = new DuckSwimming();
            if (swimming.tick(level, duck, asleep)) return;
        }
        // Navigation runs every tick. A player can close the door or go to bed as soon
        // as a resident crosses it, before the next one-second behavior update.
        var cell = entity.blockPosition();
        boolean moved = !cell.equals(lastCell);
        lastCell = cell;
        // A peck can end between the one-second decisions. Clear its signal without
        // rolling another movement or grazing decision early.
        if (eatingUntil > 0 && entity.tickCount >= eatingUntil) stopEating();
        // The original six frames take 30 ticks. Waiting for the next one-second
        // decision used to settle at tick 40 and left the pig playing a grazing pose.
        if (digSite != null) {
            if (asleep || !digSite.equals(cell)) finishDig(false);
            else {
                int elapsed = 30 + entity.tickCount - diggingUntil;
                if (elapsed == 9 || elapsed == 18 || elapsed == 27)
                    entity.playSound(net.minecraft.sounds.SoundEvents.GRAVEL_HIT, .55f, .85f);
            }
        }
        // Stop on approach, before a long-necked animal walks over its target.
        if (entity.tickCount % 20 != 0 && (digSite == null || entity.tickCount < diggingUntil)
                && (grassTarget == null || !canBite(level, grassTarget))) {
            if (moved) recordCrossing(level, cell);
            return;
        }
        var animal = LivestockWorldData.get(level.getServer()).find(entity.getUUID());
        var buildings = BuildingWorldData.get(level.getServer());
        var home = animal == null ? null : buildings.find(animal.home());
        if (animal != null && !animal.species().known()) {entity.discard();return;}
        if (animal == null || !animal.livesIn(home)) { entity.discard(); return; }
        LivestockProjection.refresh(entity,animal);
        if (LivestockHomes.suspended(buildings, home)) { entity.getNavigation().stop(); entity.discard(); return; }
        if (!animal.species().hasDefaultBehavior()) { entity.getNavigation().stop(); return; }
        var bounds = LivestockHomes.bounds(home); var farm = LivestockOutdoors.farm(level.getServer(), home);
        if (farm == null) { entity.getNavigation().stop(); return; }
        // Let jumps and falls finish. A grounded resident on a prefab shelf may have no
        // path down. Retry when a clear landing becomes available without moving other birds.
        if ((entity.onGround() && (LivestockHomes.aboveFloor(home, bounds, cell)
                || bounds.contains(cell) && LivestockHomes.standingOnEquipment(level, entity)))
                || !farm.containsColumn(entity.blockPosition())
                || level.getBlockCollisions(entity, entity.getBoundingBox()).iterator().hasNext()) {
            var safe = LivestockHomes.spawn(level, home, animal.species(), animal.baby()); entity.getNavigation().stop();
            if (safe != null) { entity.teleportTo(safe.getX() + .5, safe.getY(), safe.getZ() + .5); grassTarget = null; }
        }
        var data = LivestockWorldData.get(level.getServer());
        var changed = LivestockOutdoors.environment(level, home, animal, entity.blockPosition()); if (!changed.equals(animal)) data.put(changed); animal = changed;
        boolean outside = !bounds.contains(entity.blockPosition());
        if (asleep) {
            entity.getNavigation().stop(); entity.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            grassTarget = null; stopEating(); if (digSite != null) finishDig(false); returning = false; clearFollow();
            return;
        }
        if (entity instanceof LivestockEntity resident && resident.inHarvestAnimation()) return;
        if (outside && LivestockOutdoors.shouldReturn(level, home.id())) {
            if (!returning) entity.getNavigation().stop();
            returning = true; grassTarget = null; stopEating(); if (digSite != null) finishDig(false); clearFollow();
            if (data.outdoorsAllowed(home.id()) && entity.getNavigation().isDone()) {
                LivestockOutdoors.entrance(level, home, true);
                LivestockOutdoors.walkHome(entity, farm, home, animal.species().dimensions(animal.baby()));
            }
            return;
        }
        returning = false;
        if (digSite != null) {
            entity.getNavigation().stop();
            if (entity.tickCount >= diggingUntil)
                finishDig(digSite.equals(entity.blockPosition()) && LivestockTruffles.dig(level, animal, home, digSite, entity.getDirection()));
            return;
        }
        if (entity.tickCount >= eatingUntil && LivestockTruffles.eligible(level, animal, home, entity.blockPosition())
                && LivestockTruffles.roll(level, 20)) {
            startDig();
            return;
        }
        eating(entity.tickCount < eatingUntil);
        if (entity.tickCount < eatingUntil) { entity.getNavigation().stop(); return; }
        boolean canLeave = LivestockOutdoors.mayLeave(level, home.id());
        if (!outside && canLeave) LivestockOutdoors.entrance(level, home, true);
        if (!outside && !canLeave) {
            grassTarget = null;
            var path = entity.getNavigation().getPath();
            if (path != null && !path.isDone() && !bounds.contains(path.getTarget())) entity.getNavigation().stop();
        }
        if (outside && animal.care().fullness() < 195 && animal.species().grassAmount() > 0
                && level.getBlockState(entity.blockPosition()).getBlock() instanceof com.stardew.craft.block.nature.PastureGrassBlock) {
            grassTarget = entity.blockPosition();
        }
        if (outside && grassTarget != null && canBite(level, grassTarget)) {
            if (!farm.containsColumn(grassTarget) || bounds.contains(grassTarget)
                    || !(level.getBlockState(grassTarget).getBlock() instanceof com.stardew.craft.block.nature.PastureGrassBlock)) {
                grassTarget = null;
                return;
            }
            facePatch(grassTarget);
            var motion = LivestockMotion.forAnimal(animal.species(), animal.baby());
            int delay = motion == null ? 4 : motion.biteTicks();
            bite = new Bite(grassTarget, home.id(), animal.species(), animal.baby(),
                    StardewTimeManager.get().getAbsoluteDay(), entity.tickCount + delay);
            eatingUntil = entity.tickCount + (motion == null ? 20 : (int) Math.round(motion.grazingSeconds() * 20));
            grassTarget = null;
            entity.getNavigation().stop();
            eating(true);
            return;
        }
        if (grassTarget != null && !entity.getNavigation().isDone()) return;
        grassTarget = null;
        if (entity.getNavigation().isDone() && canLeave && animal.species().grassAmount() > 0 && animal.care().fullness() < 195 && entity.getRandom().nextInt(3) == 0) {
            grassTarget = LivestockOutdoors.reachableGrass(level, farm, home, entity.blockPosition(), animal.species().dimensions(animal.baby()));
            if (grassTarget != null && LivestockOutdoors.navigate(entity, farm, home, grassTarget, true)) { clearFollow(); return; }
            grassTarget = null;
        }
        if (outside && canLeave && swimming != null && entity instanceof LivestockEntity duck
                && swimming.seek(level, duck, farm, home, animal)) {
            clearFollow();
            return;
        }
        if (follow(level, farm, home, animal, outside)) return;
        if (!entity.getNavigation().isDone() || entity.getRandom().nextInt(3) != 0) return;
        if (canLeave && !outside) {
            var exit = LivestockOutdoors.reachableOutside(level, farm, home, entity.blockPosition(),
                    animal.species().dimensions(animal.baby()), false);
            if (exit != null && LivestockOutdoors.navigate(entity, farm, home, exit, true)) return;
        }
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
        var here = entity.blockPosition();
        boolean nearby = withinFollowRange(here, adultPos);
        if (followPosition != null && withinFollowRange(followPosition, adultPos)
                && (!entity.getNavigation().isDone() || nearby)) return true;
        entity.getNavigation().stop();
        followPosition = null;
        if (!nearby) {
            // A random point beyond the adult can send a lagging baby around the entire
            // group. Approach the near shoulder first, leaving the adult's cell free.
            int dx = Integer.compare(here.getX(), adultPos.getX());
            int dz = Integer.compare(here.getZ(), adultPos.getZ());
            if (followTo(farm, home, adultPos.offset(dx, 0, dz))) return true;
        }
        for (int attempt = 0; attempt < 12; attempt++) {
            var target = adultPos.offset(entity.getRandom().nextInt(5) - 2, 0, entity.getRandom().nextInt(5) - 2);
            if (!target.equals(adultPos) && followTo(farm, home, target)) break;
        }
        return true;
    }

    private static boolean withinFollowRange(BlockPos a, BlockPos b) {
        return Math.abs(a.getX() - b.getX()) <= 2 && Math.abs(a.getZ() - b.getZ()) <= 2
                && Math.abs(a.getY() - b.getY()) <= 2;
    }

    private boolean followTo(com.stardew.craft.farm.FarmInstance farm, BuildingRecord home, BlockPos target) {
        if (LivestockHomes.bounds(home).contains(target) || target.distToCenterSqr(entity.position()) < 1
                || !LivestockOutdoors.navigate(entity, farm, home, target, true)) return false;
        followPosition = target;
        return true;
    }

    private boolean validAdult(ServerLevel level, com.stardew.craft.farm.FarmInstance farm, LivestockRecord baby, LivestockRecord adult, net.minecraft.world.entity.Entity projection) {
        if (adult == null || adult.baby() || adult.species() != baby.species() || !adult.farm().equals(baby.farm())
                || projection == null || !projection.isAlive() || !farm.containsColumn(projection.blockPosition())) return false;
        var buildings = BuildingWorldData.get(level.getServer()); var home = buildings.find(adult.home());
        return adult.livesIn(home) && !LivestockHomes.suspended(buildings, home) && !LivestockHomes.bounds(home).contains(projection.blockPosition());
    }
}
