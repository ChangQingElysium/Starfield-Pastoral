package com.stardew.craft.animal.runtime;

import com.stardew.craft.animal.rule.DuckSwimmingRules;
import com.stardew.craft.building.runtime.BuildingRecord;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.farm.FarmInstance;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.phys.Vec3;

/** The ledger keeps the last completed landing. A reload during a hop resumes there. */
final class DuckSwimming {
    private static final int HOP = 11;
    private static final double FEED_CHANCE = 1 - Math.pow(.998, 3);
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private BlockPos cell, destination;
    private Vec3 from, lastPosition;
    private String pose = "";
    private int elapsed, wait, nextEntry;
    private boolean hungryPeck;

    boolean crossing(BlockPos pos) {
        return pos.equals(cell) || pos.equals(destination);
    }

    private record Visit(BlockPos pos, BlockPos first) {}

    private record Pond(ServerLevel level, FarmInstance farm, BuildingRecord home, EntityDimensions body) {
        boolean allowed(BlockPos p) {
            return farm.containsColumn(p) && level.hasChunkAt(p) && !LivestockHomes.bounds(home).contains(p)
                    && BuildingWorldData.get(level.getServer()).occupying(level.dimension().location(), p) == null;
        }

        boolean water(BlockPos p) {
            if (!allowed(p)) return false;
            var fluid = level.getFluidState(p);
            return fluid.is(FluidTags.WATER) && fluid.isSource() && level.getFluidState(p.above()).isEmpty()
                    && level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                    && clear(surface(p));
        }

        Vec3 surface(BlockPos p) {
            return net.minecraft.world.phys.Vec3.atBottomCenterOf(p).add(0, level.getFluidState(p).getHeight(level, p), 0);
        }

        boolean clear(Vec3 point) {
            return !level.getBlockCollisions(null, body.makeBoundingBox(point.x, point.y, point.z)).iterator().hasNext();
        }

        boolean occupied(BlockPos p) {
            var point = surface(p);
            var box = body.makeBoundingBox(point.x, point.y, point.z);
            // A bird still between cells already needs its landing. Derive this from
            // nearby live controllers so a discarded projection leaves no reservation.
            return !level.getEntitiesOfClass(LivestockEntity.class, box.inflate(2.5, 1, 2.5),
                    bird -> bird.getBoundingBox().intersects(box) || bird.crossingWater(p)).isEmpty();
        }

        boolean bank(BlockPos p) {
            return allowed(p) && LivestockOutdoors.standable(level, farm, p, body);
        }

        // Keep the whole crossing clear, including low fences, overhangs and closed doors.
        boolean passage(Vec3 a, Vec3 b) {
            double y = Math.max(a.y, b.y);
            // The highest authored hop key raises the root by 2.4 model pixels.
            double lift = a.distanceToSqr(b) > 2 ? 2.4 / 16 : 0;
            var box = body.makeBoundingBox(a.x, y, a.z).expandTowards(b.x - a.x, lift, b.z - a.z);
            return !level.getBlockCollisions(null, box).iterator().hasNext();
        }
    }

    private void pose(LivestockEntity duck, String next) {
        pose = next;
        elapsed = 0;
        duck.waterPose(next);
    }

    private void stop(LivestockEntity duck) {
        cell = destination = null;
        lastPosition = null;
        wait = 0;
        hungryPeck = false;
        pose(duck, "");
    }

    private static void splash(ServerLevel level, Vec3 p) {
        level.sendParticles(ParticleTypes.SPLASH, p.x, p.y, p.z, 8, .2, .04, .2, .04);
        level.playSound(null, BlockPos.containing(p), net.minecraft.sounds.SoundEvents.GENERIC_SPLASH,
                net.minecraft.sounds.SoundSource.NEUTRAL, .35f, 1.2f);
    }

    private void face(LivestockEntity duck, Vec3 delta) {
        float yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        duck.setYRot(yaw);
        duck.setYHeadRot(yaw);
        duck.setYBodyRot(yaw);
    }

    boolean seek(ServerLevel level, LivestockEntity duck, FarmInstance farm, BuildingRecord home, LivestockRecord animal) {
        if (!animal.care().petted() || duck.tickCount < nextEntry || !duck.getNavigation().isDone()) return false;
        if (enter(level, duck, farm, home, animal)) return true;
        if (duck.getRandom().nextInt(6) != 0) return false;
        // Try a nearby bank, never a path across the pond floor. Check both water cells
        // before requesting a path and recheck the crossing when the duck arrives.
        var pond = new Pond(level, farm, home, animal.species().dimensions(animal.baby()));
        var start = duck.blockPosition();
        int attempts = 0;
        for (var candidate : BlockPos.withinManhattan(start.below(), 6, 2, 6)) {
            if (!level.hasChunkAt(candidate) || !level.getFluidState(candidate).is(FluidTags.WATER)) continue;
            var near = candidate.immutable();
            if (!pond.water(near)) continue;
            for (var dir : SIDES) {
                var far = near.relative(dir);
                if (!pond.water(far) || pond.occupied(far)) continue;
                var edge = near.relative(dir.getOpposite());
                var bank = pond.bank(edge.above()) ? edge.above() : edge;
                if (bank.equals(start) || !pond.bank(bank)
                        || !pond.passage(net.minecraft.world.phys.Vec3.atBottomCenterOf(bank), pond.surface(far))) continue;
                if (LivestockOutdoors.navigate(duck, farm, home, bank, true)) return true;
                if (++attempts >= 4) return false;
            }
        }
        return false;
    }

    boolean enter(ServerLevel level, LivestockEntity duck, FarmInstance farm, BuildingRecord home, LivestockRecord animal) {
        var start = duck.blockPosition();
        if (!duck.getNavigation().isDone() || !duck.onGround()
                || !DuckSwimmingRules.canSeekWater(animal.species().definition().canSwim(), animal.care().petted(),
                    !LivestockHomes.bounds(home).contains(start), LivestockOutdoors.mayLeave(level, home.id()), farm.containsColumn(start))) return false;
        var pond = new Pond(level, farm, home, animal.species().dimensions(animal.baby()));
        if (!pond.bank(start)) return false;
        for (var dir : SIDES) for (int dy : new int[]{-1, 0}) {
            var near = start.relative(dir).offset(0, dy, 0);
            var far = near.relative(dir);
            if (!pond.water(near) || !pond.water(far) || pond.occupied(far)
                    || !pond.passage(duck.position(), pond.surface(far))) continue;
            cell = start;
            destination = far;
            from = lastPosition = duck.position();
            face(duck, pond.surface(far).subtract(from));
            pose(duck, "enter_water");
            return true;
        }
        return false;
    }

    private record Step(BlockPos first, BlockPos bank, BlockPos inside) {}

    // Search connected surface cells only. A tempting bank on the far side of a fence
    // is useless at dusk unless the animal can continue from it to its own home.
    private static Step shore(Pond pond, BlockPos start, boolean returning) {
        var banks = new LinkedHashMap<BlockPos, Step>();
        var seen = new HashSet<BlockPos>();
        var queue = new ArrayDeque<Visit>();
        queue.add(new Visit(start, null));
        seen.add(start);
        while (!queue.isEmpty() && seen.size() <= 625) {
            var visit = queue.removeFirst();
            var here = visit.pos();
            for (var dir : SIDES) {
                var near = here.relative(dir);
                if (!pond.water(near) || !pond.passage(pond.surface(here), pond.surface(near))) continue;
                if (returning && seen.add(near)) queue.add(new Visit(near, visit.first() == null ? near : visit.first()));
                for (int dy : new int[]{1, 0}) {
                    var bank = near.relative(dir).offset(0, dy, 0);
                    if (!pond.bank(bank) || !pond.passage(pond.surface(here), net.minecraft.world.phys.Vec3.atBottomCenterOf(bank))) continue;
                    if (!returning) return new Step(null, bank, null);
                    banks.putIfAbsent(bank, new Step(visit.first(), bank, null));
                }
            }
        }
        if (banks.isEmpty()) return null;
        var route = LivestockOutdoors.routeHome(pond.level, pond.farm, pond.home, banks.keySet(), pond.body);
        return route == null ? null : new Step(banks.get(route.start()).first(), route.start(), route.end());
    }

    static BlockPos returnFromWater(ServerLevel level, FarmInstance farm, BuildingRecord home, BlockPos pos, LivestockRecord animal) {
        if (animal.species() != LivestockSpecies.DUCK) return null;
        var pond = new Pond(level, farm, home, animal.species().dimensions(animal.baby()));
        if (!pond.water(pos)) return null;
        var route = shore(pond, pos, true);
        return route == null ? null : route.inside();
    }

    private static void remember(Pond pond, LivestockRecord animal, BlockPos pos) {
        var data = LivestockWorldData.get(pond.level.getServer());
        var next = LivestockOutdoors.environment(pond.level, pond.home, animal, pos);
        if (!animal.equals(next)) data.put(next);
    }

    private void move(LivestockEntity duck, Vec3 point) {
        duck.setPos(point);
        lastPosition = point;
    }

    boolean tick(ServerLevel level, LivestockEntity duck, boolean asleep) {
        // Overnight recall and transfers own their teleport. Never replay the old hop
        // or overwrite the new ledger location after another system moved this animal.
        if (lastPosition != null && duck.position().distanceToSqr(lastPosition) > .25) {
            stop(duck);
            return false;
        }
        if (cell == null && !level.getFluidState(duck.blockPosition()).is(FluidTags.WATER)) return false;
        var data = LivestockWorldData.get(level.getServer());
        var animal = data.find(duck.getUUID());
        var buildings = BuildingWorldData.get(level.getServer());
        var home = animal == null ? null : buildings.find(animal.home());
        if (home == null || !animal.livesIn(home) || LivestockHomes.suspended(buildings, home)) {
            stop(duck);
            return false;
        }
        var farm = LivestockOutdoors.farm(level.getServer(), home);
        if (farm == null) { stop(duck); return false; }
        var pond = new Pond(level, farm, home, animal.species().dimensions(animal.baby()));
        if (cell == null) {
            var pos = duck.blockPosition();
            // A projection re-created from the ledger starts at the bottom of the water cell.
            if (!pond.water(pos)) {
                if (!pond.water(pos.above())) return false;
                pos = pos.above();
            }
            cell = pos;
            pose(duck, "float");
        }
        duck.getNavigation().stop();
        duck.setDeltaMovement(Vec3.ZERO);
        if (duck.tickCount % 20 == 0) {
            duck.refresh(animal);
            remember(pond, animal, cell);
            animal = data.find(duck.getUUID());
        }
        elapsed++;
        if (pose.equals("enter_water") || pose.equals("leave_water")) {
            boolean enter = pose.equals("enter_water");
            boolean valid = enter ? pond.water(destination) : pond.bank(destination);
            var end = valid && enter ? pond.surface(destination) : net.minecraft.world.phys.Vec3.atBottomCenterOf(destination);
            var near = new BlockPos((cell.getX() + destination.getX()) >> 1, enter ? destination.getY() : cell.getY(),
                    (cell.getZ() + destination.getZ()) >> 1);
            if (!valid || !pond.water(near) || !pond.passage(from, end)) {
                duck.setPos(from);
                stop(duck);
                return true;
            }
            // The authored root already supplies the arc. Only interpolate the difference in shore height.
            move(duck, from.lerp(end, Math.min(1, elapsed / (double) HOP)));
            if (elapsed >= HOP) {
                cell = destination;
                destination = null;
                remember(pond, animal, cell);
                if (enter) {
                    splash(level, end);
                    pose(duck, "float");
                    wait = 12;
                } else { nextEntry = duck.tickCount + 120; stop(duck); }
            }
            return true;
        }
        if (!pond.water(cell) || duck.position().distanceToSqr(pond.surface(cell)) > 4) {
            stop(duck);
            return false;
        }
        boolean returning = LivestockOutdoors.shouldReturn(level, home.id()) || !animal.care().petted();
        // Convert the original 0.002 per 60 Hz update to one roll per 20 Hz server tick.
        if (!asleep && animal.care().fullness() < 255 && duck.getRandom().nextDouble() < FEED_CHANCE)
            hungryPeck = true;
        if (destination != null) {
            if (!pond.water(destination) || !pond.passage(pond.surface(cell), pond.surface(destination))) {
                destination = null;
                pose(duck, "stop_swim");
            } else {
                var end = pond.surface(destination);
                var delta = end.subtract(duck.position());
                if (pose.equals("start_swim") && elapsed >= 6) pose(duck, "swim");
                if (delta.length() > .055) {
                    move(duck, duck.position().add(delta.normalize().scale(.055)));
                    return true;
                }
                cell = destination;
                destination = null;
                remember(pond, animal, cell);
            }
        }
        move(duck, pond.surface(cell));
        if (pose.equals("stop_swim") || pose.equals("feed_water")) {
            if (elapsed < (pose.equals("feed_water") ? 8 : 6)) return true;
            pose(duck, "float");
        }
        if (wait > 0) { wait--; return true; }
        if (!asleep && hungryPeck && animal.care().fullness() < 255) {
            if (pose.equals("swim")) { pose(duck, "stop_swim"); return true; }
            // The bill extends past the collision box when dipping. Face open water
            // instead of pecking into the bank or the duck immediately in front.
            Direction facing = null;
            double best = Double.NEGATIVE_INFINITY;
            for (var dir : SIDES) {
                var ahead = cell.relative(dir);
                if (!pond.water(ahead) || pond.occupied(ahead)) continue;
                double score = duck.getLookAngle().dot(Vec3.atLowerCornerOf(dir.getNormal()));
                if (score > best) { best = score; facing = dir; }
            }
            if (facing != null) face(duck, Vec3.atLowerCornerOf(facing.getNormal()));
            hungryPeck = false;
            data.put(LivestockOutdoors.feedOutdoors(level, animal, false));
            pose(duck, "feed_water");
            return true;
        }
        if (asleep) {
            if (!pose.equals("float")) pose(duck, "float");
            return true;
        }
        if (returning && data.outdoorsAllowed(home.id())) LivestockOutdoors.entrance(level, home, true);
        var follow = !returning && duck.isBaby() ? followStep(pond, duck, animal) : null;
        var route = returning || follow == null && pose.equals("float") && duck.getRandom().nextInt(9) == 0
                ? shore(pond, cell, returning && data.outdoorsAllowed(home.id())) : null;
        if (route != null && route.first() == null) {
            if (pose.equals("swim")) { pose(duck, "stop_swim"); return true; }
            from = duck.position();
            destination = route.bank();
            face(duck, net.minecraft.world.phys.Vec3.atBottomCenterOf(destination).subtract(from));
            splash(level, from);
            pose(duck, "leave_water");
            return true;
        }
        if (route != null) destination = route.first();
        else if (follow != null) destination = follow.first();
        else if (!returning || !data.outdoorsAllowed(home.id())) {
            int choices = 0;
            for (var dir : SIDES) {
                var next = cell.relative(dir);
                if (!pond.water(next) || !pond.passage(duck.position(), pond.surface(next)) || pond.occupied(next)) continue;
                if (duck.getRandom().nextInt(++choices) == 0) destination = next;
            }
        }
        if (destination == null || (!returning && follow == null && duck.getRandom().nextInt(4) == 0)) {
            destination = null;
            if (pose.equals("swim")) pose(duck, "stop_swim");
            wait = returning ? 60 : 20;
        } else {
            face(duck, pond.surface(destination).subtract(duck.position()));
            if (!pose.equals("swim")) pose(duck, "start_swim");
        }
        return true;
    }

    // Stop one cell from a reachable adult. A dry strip or fence can separate two
    // nearby pools, so straight-line distance alone would make the duckling pace.
    private Visit followStep(Pond pond, LivestockEntity duck, LivestockRecord animal) {
        var data = LivestockWorldData.get(pond.level.getServer());
        var adults = new HashSet<BlockPos>();
        for (var other : pond.level.getEntitiesOfClass(LivestockEntity.class, duck.getBoundingBox().inflate(4, 2, 4))) {
            if (other.isBaby() || !other.isDuck() || !other.afloat()) continue;
            var record = data.find(other.getUUID());
            if (record != null && animal.farm().equals(record.farm())) adults.add(other.blockPosition());
        }
        if (adults.isEmpty()) return null;
        var seen = new HashSet<BlockPos>();
        var queue = new ArrayDeque<Visit>();
        queue.add(new Visit(cell, null));
        seen.add(cell);
        while (!queue.isEmpty()) {
            var visit = queue.removeFirst();
            for (var dir : SIDES) {
                var next = visit.pos().relative(dir);
                if (Math.abs(next.getX() - cell.getX()) > 4 || Math.abs(next.getZ() - cell.getZ()) > 4
                        || !seen.add(next) || !pond.water(next)
                        || !pond.passage(pond.surface(visit.pos()), pond.surface(next))) continue;
                if (adults.contains(next)) return visit;
                if (!pond.occupied(next)) queue.add(new Visit(next, visit.first() == null ? next : visit.first()));
            }
        }
        return null;
    }
}
