package com.stardew.craft.npc.runtime;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Child.dayUpdate, tenMinuteUpdate and resetForPlayerEntry for the crawling age. */
final class ChildCrawling {
    static final int SLEEP = 6;
    private static final Direction[] DIRECTIONS = {Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
    private SpouseResidence home;
    private final int day;
    private int lastSlot;
    private boolean inNurseryBed;

    private ChildCrawling(SpouseResidence home,int day,int slot) {
        this.home = home;
        this.day = day;
        lastSlot = slot;
    }

    static void visit(ServerLevel level,SpouseResidence home,HouseholdChildren.Child child,int day,boolean entered) {
        var entity = level.getEntity(child.id());
        if (entity != null && !(entity instanceof CribInfant)) return;
        var baby = (CribInfant)entity;
        int minutes = StardewTimeManager.get().getCurrentTime();
        boolean sleep = minutes >= 1080;
        if (baby != null && baby.crawling != null && baby.crawling.day == day) {
            var routine = baby.crawling;
            routine.home = home;
            if (sleep && entered) routine.bedtime(level,baby);
            return;
        }
        var routine = new ChildCrawling(home,day,minutes/10);
        var family = HouseholdChildren.get(level.getServer());
        var last = family.floorPosition(child.id(),day);
        Vec3 spawn = sleep ? null : last != null && routine.canStand(level,last) ? last : routine.openSpot(level,child);
        boolean atBed = spawn == null;
        if (atBed) spawn = routine.bedSpot(level);
        if (spawn == null) return;
        if (baby == null) {
            baby = com.stardew.craft.entity.ModEntities.CRIB_INFANT.get().create(level);
            if (baby == null) return;
            baby.setUUID(child.id());
            baby.setCustomName(net.minecraft.network.chat.Component.literal(child.name()));
            baby.setDark(child.dark());
        }
        baby.beginCrawling(routine,spawn);
        routine.inNurseryBed = atBed;
        if (sleep) routine.sleepOnMattress(level,baby);
        else routine.choose(baby);
        if (entity == null) level.addFreshEntity(baby);
        if (!atBed) family.rememberFloor(child.id(),day,spawn);
    }

    private Vec3 openSpot(ServerLevel level,HouseholdChildren.Child child) {
        var random = StardewDeterministicRandom.createFromDoubles(day,level.getSeed()/2,
                (int) child.farmer().getLeastSignificantBits()*2,0,0);
        for (int i=0;i<200;i++) {
            int x=random.nextInt(63)-12, z=random.nextInt(35)-17;
            int y = switch (random.nextInt(5)) { case 0,1 -> 4; case 2 -> 7; default -> 1; };
            var pos = home.position(x,y,z);
            if (!floor(level,pos)) continue;
            boolean clear = true;
            for (var neighbor : BlockPos.betweenClosed(pos.offset(-1,0,-1),pos.offset(1,0,1))) {
                if (!canStand(level,Vec3.atBottomCenterOf(neighbor))) { clear = false; break; }
            }
            if (clear) return Vec3.atBottomCenterOf(pos);
        }
        return null;
    }

    private boolean floor(ServerLevel level,BlockPos pos) {
        return home.contains(pos) && level.isPositionEntityTicking(pos) && home.hasChildFloor(level,pos)
                && level.getFluidState(pos).isEmpty() && level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),Direction.UP);
    }

    private boolean canStand(ServerLevel level,Vec3 pos) {
        var box = new AABB(pos.x-.31,pos.y+.001,pos.z-.31,pos.x+.31,pos.y+.64,pos.z+.31);
        for (var cell : BlockPos.betweenClosed(BlockPos.containing(box.minX,pos.y,box.minZ),BlockPos.containing(box.maxX,pos.y,box.maxZ)))
            if (!floor(level,cell)) return false;
        return !level.getBlockCollisions(null,box).iterator().hasNext();
    }

    private Vec3 bedSpot(ServerLevel level) {
        var crib = home.cribPosition();
        var block = level.getBlockState(crib);
        if (block.is(ModBlocks.FARMHOUSE_CRIB.get())) {
            var front = block.getValue(MapDecorStaticBlock.FACING).getOpposite();
            return Vec3.atBottomCenterOf(crib).add(.5*front.getStepX(),1,.5*front.getStepZ());
        }
        for (var near : BlockPos.withinManhattan(crib,3,0,3)) {
            var feet = Vec3.atBottomCenterOf(near);
            if (canStand(level,feet)) return feet;
        }
        return null;
    }

    boolean isInCrib(ServerLevel level, CribInfant baby, BlockPos crib) {
        return inNurseryBed && home.cribPosition().equals(crib)
                && baby.position().distanceToSqr(bedSpot(level)) < .01;
    }

    private void bedtime(ServerLevel level,CribInfant baby) {
        var bed = bedSpot(level);
        if (bed == null) return;
        baby.setPos(bed);
        inNurseryBed = true;
        sleepOnMattress(level,baby);
    }

    private void sleepOnMattress(ServerLevel level,CribInfant baby) {
        baby.setCrawlState(SLEEP);
        var crib = level.getBlockState(home.cribPosition());
        if (crib.is(ModBlocks.FARMHOUSE_CRIB.get())) baby.setYRot(crib.getValue(MapDecorStaticBlock.FACING).toYRot());
    }

    private void choose(CribInfant baby) {
        int previous = baby.crawlState();
        var random = baby.crawlRandom();
        int next = random.nextInt(6);
        if (previous >= 4 && previous < SLEEP && random.nextDouble() < .6) next = previous;
        if (next < 4) {
            while (next == previous) next = random.nextInt(6);
        } else if (previous == 4 || previous == 5) next = previous;
        if (inNurseryBed) next = 4+random.nextInt(2);
        baby.setCrawlState(next);
        if (next < 4) baby.setYRot(DIRECTIONS[next].toYRot());
        else baby.setYRot(0);
    }

    void tick(ServerLevel level,CribInfant baby) {
        var clock = StardewTimeManager.get();
        var family = HouseholdChildren.get(level.getServer());
        var child = family.child(baby.getUUID());
        if (child == null || child.age(clock.getAbsoluteDay()) != 2) { baby.discard(); return; }
        if (day != clock.getAbsoluteDay()) return; // The next residence visit chooses today's open floor.
        int slot = clock.getCurrentTime()/10;
        if (slot != lastSlot) {
            lastSlot = slot;
            if (inNurseryBed && slot >= 108) bedtime(level,baby);
            else choose(baby);
        }
        int state = baby.crawlState();
        if (state >= 0 && state < 4) {
            var dir = DIRECTIONS[state];
            // Original speed is one pixel per 60 Hz update on a 64-pixel tile.
            var next = baby.position().add(dir.getStepX()*3/64.0,0,dir.getStepZ()*3/64.0);
            if (canStand(level,next)) baby.setPos(next);
            else if (slot < 108) choose(baby);
            else baby.setCrawlState(5);
        }
        if (!inNurseryBed && baby.tickCount%20==0) {
            if (!canStand(level,baby.position())) {
                Vec3 clear = openSpot(level,child);
                if (clear != null) baby.setPos(clear);
                else {
                    var bed = bedSpot(level);
                    if (bed == null) { baby.discard(); return; }
                    baby.setPos(bed);
                    inNurseryBed = true;
                    if (slot >= 108) sleepOnMattress(level,baby);
                    else choose(baby);
                    return;
                }
            }
            family.rememberFloor(child.id(),day,baby.position());
        }
    }
}
