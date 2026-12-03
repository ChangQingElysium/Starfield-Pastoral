package com.stardew.craft.npc.runtime;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.BedDecorBlock;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.time.StardewTimeManager;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** A child chooses a new destination at the hour; only the assigned child bed is an evening destination. */
final class ChildToddling {
    static final int IDLE = 0, WALK = 1, SLEEP = 2, SQUAT = 3, SIT = 4;
    private static final int BEDTIME = 19 * 60;
    private static final double SPEED = 4 * 3 / 64.0;
    private SpouseResidence home;
    private final int day;
    private int hour;
    private BlockPos pillow;
    private final ArrayDeque<BlockPos> path = new ArrayDeque<>();
    private BlockPos squareOrigin;
    private int squareDelay;
    private int greetingTicks;
    private java.util.UUID viewer;

    private ChildToddling(SpouseResidence home, int day) {
        this.home = home;
        this.day = day;
        hour = -1;
    }

    static void visit(ServerLevel level, SpouseResidence home, HouseholdChildren.Child child, int day) {
        var existing = level.getEntity(child.id());
        if (existing != null && !(existing instanceof CribInfant)) return;
        var actor = (CribInfant) existing;
        if (actor != null && actor.toddling != null && actor.toddling.day == day) {
            actor.toddling.home = home;
            return;
        }
        var routine = new ChildToddling(home,day);
        var family = HouseholdChildren.get(level.getServer());
        var last = family.floorPosition(child.id(),day);
        var bed = family.childBed(level,home,child);
        boolean night = StardewTimeManager.get().getCurrentTime() >= BEDTIME;
        if (actor == null) {
            actor = com.stardew.craft.entity.ModEntities.CRIB_INFANT.get().create(level);
            if (actor == null) return;
            actor.setUUID(child.id());
            actor.setCustomName(net.minecraft.network.chat.Component.literal(child.name()));
        }
        boolean occupied = bed != null && BedDecorBlock.hasSleepingPlayer(level, bed);
        if (occupied && last != null && mattress(level, bed).distanceToSqr(last) < .01) last = null;
        boolean alreadyInBed = night && bed != null && last != null && mattress(level,bed).distanceToSqr(last)<.01;
        Vec3 feet = alreadyInBed || last != null && routine.walkable(level,BlockPos.containing(last)) ? last : null;
        if (feet == null) {
            var daily = com.stardew.craft.util.StardewDeterministicRandom.createFromDoubles(day,level.getSeed()/2,
                    (int)child.farmer().getLeastSignificantBits()*2,0,0);
            var start = routine.openSpot(level,daily::nextInt,200);
            if (start != null) feet = net.minecraft.world.phys.Vec3.atBottomCenterOf(start);
            else if (bed != null && !occupied) feet = mattress(level,bed);
        }
        if (feet == null) return;
        actor.beginToddling(routine,child,feet);
        if (!night && StardewTimeManager.get().getCurrentTime()%60 != 0)
            routine.hour = StardewTimeManager.get().getCurrentTime()/60;
        if (alreadyInBed || night && bed != null && feet.equals(mattress(level,bed))) {
            routine.pillow = bed;
            routine.settle(level,actor);
            routine.hour = 19;
        }
        if (existing == null) level.addFreshEntity(actor);
        family.rememberFloor(child.id(),day,feet);
    }

    private BlockPos openSpot(ServerLevel level, java.util.function.IntUnaryOperator random, int tries) {
        var floors = com.stardew.craft.farm.FarmhouseInterior.furnishedFloorLocations(level,home).toList();
        if (floors.isEmpty()) return null;
        for (int i=0; i<tries; i++) {
            var pos = floors.get(random.applyAsInt(floors.size()));
            if (walkable(level,pos) && BlockPos.betweenClosedStream(pos.offset(-1,0,-1),pos.offset(1,0,1))
                    .allMatch(p -> walkable(level,p))) return pos;
        }
        return null;
    }

    private boolean walkable(ServerLevel level, BlockPos feet) {
        if (!home.contains(feet) || !level.isPositionEntityTicking(feet)) return false;
        var below = feet.below();
        var support = level.getBlockState(below);
        if (!(support.getBlock() instanceof StairBlock) && !(home.hasChildFloor(level,feet)
                && support.isFaceSturdy(level,below,Direction.UP))) return false;
        var p = net.minecraft.world.phys.Vec3.atBottomCenterOf(feet);
        return level.getFluidState(feet).isEmpty() && level.getFluidState(feet.above()).isEmpty()
                && !level.getBlockCollisions(null,new AABB(p.x-.30,p.y+.001,p.z-.30,p.x+.30,p.y+1.25,p.z+.30)).iterator().hasNext();
    }

    private boolean route(ServerLevel level, BlockPos start, Set<BlockPos> targets) {
        path.clear();
        if (targets.contains(start)) return true;
        var frontier = new ArrayDeque<BlockPos>();
        var from = new HashMap<BlockPos,BlockPos>();
        frontier.add(start);
        from.put(start,start);
        while (!frontier.isEmpty()) {
            var here = frontier.removeFirst();
            for (var dir : Direction.Plane.HORIZONTAL) {
                var next = here.relative(dir);
                if (!walkable(level,next)) {
                    if (level.isPositionEntityTicking(next) && level.getBlockState(next).getBlock() instanceof StairBlock
                            && walkable(level,next.above())) next = next.above();
                    else if (level.getBlockState(here.below()).getBlock() instanceof StairBlock && walkable(level,next.below()))
                        next = next.below();
                    else continue;
                }
                if (from.putIfAbsent(next,here) != null) continue;
                if (targets.contains(next)) {
                    for (var cell=next; !cell.equals(start); cell=from.get(cell)) path.addFirst(cell);
                    return true;
                }
                frontier.addLast(next);
            }
        }
        return false;
    }

    private void pickRoute(ServerLevel level, CribInfant actor, BlockPos bed, boolean night) {
        path.clear();
        pillow = null;
        squareOrigin = null;
        actor.setToddlerState(IDLE);
        var start = actor.blockPosition();
        if (night) {
            if (bed == null) return;
            var beside = new java.util.HashSet<BlockPos>();
            for (var dir : Direction.Plane.HORIZONTAL) {
                var candidate = bed.relative(dir);
                if (walkable(level,candidate)) beside.add(candidate);
            }
            if (!beside.isEmpty() && route(level,start,beside)) pillow = bed;
        } else {
            var target = openSpot(level,actor.crawlRandom()::nextInt,30);
            if (target != null && route(level,start,Set.of(target)) && path.isEmpty()) reachedDaytimeDestination(actor);
        }
    }

    void reachedDaytimeDestination(CribInfant actor) {
        var facing = actor.getDirection();
        actor.setToddlerState(IDLE);
        if (facing == Direction.NORTH) {
            squareOrigin = actor.blockPosition();
            squareDelay = 0;
        } else if (actor.crawlRandom().nextDouble() < .8) {
            actor.setToddlerState(facing == Direction.SOUTH ? SQUAT : SIT);
        }
    }

    private void walkInSquare(ServerLevel level, CribInfant actor) {
        if (squareDelay > 0) squareDelay--;
        if (!path.isEmpty() || squareDelay > 0) return;
        var random = actor.crawlRandom();
        // Vanilla starts counting the 8–14 seconds when it picks the point, including travel.
        squareDelay = 160 + random.nextInt(120);
        var target = squareOrigin.offset(random.nextInt(4)-2,0,random.nextInt(4)-2);
        var step = actor.blockPosition();
        while (!step.equals(target)) {
            if (step.getY()!=target.getY()) break;
            step = step.getX()!=target.getX() ? step.offset(Integer.signum(target.getX()-step.getX()),0,0)
                    : step.offset(0,0,Integer.signum(target.getZ()-step.getZ()));
            if (!walkable(level,step)) break;
            path.addLast(step);
        }
    }

    private static Vec3 mattress(ServerLevel level, BlockPos pillow) {
        var state = level.getBlockState(pillow);
        return ((BedDecorBlock)state.getBlock()).sleepPosition(pillow,state);
    }

    private void settle(ServerLevel level, CribInfant actor) {
        actor.setYRot(level.getBlockState(pillow).getValue(MapDecorStaticBlock.FACING).toYRot());
        actor.setPos(mattress(level,pillow));
        actor.setToddlerState(SLEEP);
    }

    void greet(net.minecraft.server.level.ServerPlayer player) {
        viewer = player.getUUID();
        greetingTicks = 80;
    }

    void tick(ServerLevel level, CribInfant actor) {
        var clock = StardewTimeManager.get();
        var family = HouseholdChildren.get(level.getServer());
        var child = family.child(actor.getUUID());
        if (child == null || child.age(clock.getAbsoluteDay()) != 3) { actor.discard(); return; }
        if (day != clock.getAbsoluteDay()) { actor.discard(); return; }
        int slot = Math.min(clock.getCurrentTime()/60,19);
        if (slot != hour) {
            hour = slot;
            pickRoute(level,actor,slot==19 ? family.childBed(level,home,child) : null,slot==19);
        }
        if (pillow != null && (!level.isPositionEntityTicking(pillow) || !level.getBlockState(pillow).is(ModBlocks.CHILD_BED.get())
                || actor.tickCount%20==0 && !pillow.equals(family.childBed(level,home,child)))) {
            path.clear(); pillow=null; actor.setToddlerState(IDLE);
        }
        if (actor.toddlerState()==SLEEP) return;
        if (greetingTicks > 0) {
            greetingTicks--;
            var player = level.getPlayerByUUID(viewer);
            if (player != null) {
                var dir = player.position().subtract(actor.position());
                actor.setYRot((float)Math.toDegrees(Math.atan2(-dir.x,dir.z)));
                actor.setToddlerState(IDLE);
                return;
            }
        }
        if (squareOrigin != null) walkInSquare(level,actor);
        var next = path.peekFirst();
        if (next == null && pillow != null && BedDecorBlock.hasSleepingPlayer(level, pillow)) return;
        if (next != null && !walkable(level,next)) {
            path.clear(); pillow=null; next=null;
        }
        if (next == null && pillow == null) {
            if (actor.toddlerState()==WALK) actor.setToddlerState(IDLE);
            return;
        }
        var target = next == null ? mattress(level,pillow) : net.minecraft.world.phys.Vec3.atBottomCenterOf(next);
        var delta = target.subtract(actor.position());
        actor.setToddlerState(WALK);
        actor.setYRot((float)Math.toDegrees(Math.atan2(-delta.x,delta.z)));
        boolean arrived = delta.lengthSqr()<=SPEED*SPEED;
        var feet = arrived ? target : actor.position().add(delta.normalize().scale(SPEED));
        if (next != null) {
            // A staircase is two half-height treads per block. Raise the leading foot before
            // crossing the riser, and keep supporting the trailing foot on the way down.
            var bounds = new AABB(feet.x-.31,feet.y+.001,feet.z-.31,feet.x+.31,feet.y+1.25,feet.z+.31);
            double rise = 0;
            for (var shape : level.getBlockCollisions(null,bounds)) {
                for (var box : shape.toAabbs()) if (box.intersects(bounds))
                    rise = Math.max(rise, box.maxY-feet.y);
            }
            if (rise>.51 || rise>0 && level.getBlockCollisions(null,bounds.move(0,rise,0)).iterator().hasNext()) {
                path.clear(); pillow=null; actor.setToddlerState(IDLE); return;
            }
            if (rise>0) feet = feet.add(0,rise,0);
        }
        actor.setPos(feet);
        if (arrived) {
            if (next == null) settle(level,actor);
            else {
                path.removeFirst();
                if (path.isEmpty() && pillow == null && squareOrigin == null) reachedDaytimeDestination(actor);
            }
        }
        family.rememberFloor(child.id(),day,actor.position());
    }

    boolean reserves(BlockPos bed) { return bed.equals(pillow); }
}
