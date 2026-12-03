package com.stardew.craft.npc.runtime;

import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.time.StardewTimeManager;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Temporary actors belonging to a festival's Set-Up cast. The nursery keeps the family's real UUID. */
public final class FestivalChildren {
    private final Map<UUID,UUID> actors = new HashMap<>();
    private final Set<UUID> noRoom = new HashSet<>();

    public void refresh(ServerLevel level, Iterable<StardewNpcEntity> roster) {
        var family = HouseholdChildren.get(level.getServer());
        var wanted = new HashSet<UUID>();
        int day = StardewTimeManager.get().getAbsoluteDay();
        if (!family.hasToddler(day)) {
            clear(level);
            return;
        }
        for (var spouse : roster) {
            var home = SpouseResidence.of(level,spouse.getNpcId());
            if (home == null) continue;
            var occupied = new HashSet<BlockPos>();
            for (var child : family.children(home.id())) {
                if (child.age(day) != 3 || !wanted.add(child.id())) continue;
                var copy = actors.get(child.id());
                if (copy != null && level.getEntity(copy) instanceof CribInfant actor && !actor.isRemoved()) {
                    occupied.add(actor.festivalVisit.anchor);
                    continue;
                }
                if (noRoom.contains(child.id())) continue;
                var site = findSite(level,spouse,occupied);
                if (site == null) {
                    // Vanilla attempts the placement at setup. Retry only while streamed venue chunks are missing.
                    var pos = spouse.blockPosition();
                    if (level.isPositionEntityTicking(pos.offset(-6,0,-6)) && level.isPositionEntityTicking(pos.offset(6,0,-6))
                            && level.isPositionEntityTicking(pos.offset(-6,0,6)) && level.isPositionEntityTicking(pos.offset(6,0,6)))
                        noRoom.add(child.id());
                    continue;
                }
                var baby = ModEntities.CRIB_INFANT.get().create(level);
                if (baby == null) continue;
                baby.festivalVisit = new Visit(child.id(),BlockPos.containing(site));
                baby.beginToddling(null,child,site);
                baby.setCustomName(Component.literal(child.name()));
                baby.setYRot(spouse.getDirection().toYRot());
                if (level.addFreshEntity(baby)) {
                    actors.put(child.id(),baby.getUUID());
                    occupied.add(baby.festivalVisit.anchor);
                }
            }
        }
        noRoom.retainAll(wanted);
        actors.entrySet().removeIf(entry -> {
            if (wanted.contains(entry.getKey())) return false;
            discard(level,entry.getValue());
            return true;
        });
    }

    public void clear(ServerLevel level) {
        if (level != null) actors.values().forEach(id -> discard(level,id));
        actors.clear();
        noRoom.clear();
    }

    private static void discard(ServerLevel level,UUID id) {
        if (level.getEntity(id) instanceof CribInfant actor) actor.discard();
    }

    /** Use the actual walk surface so carpets, slabs and paths keep the same clearance as bare ground. */
    private static Vec3 surface(ServerLevel level,BlockPos column,double y) {
        if (!level.isPositionEntityTicking(column)) return null;
        double x=column.getX()+.5, z=column.getZ()+.5;
        var ray = level.clip(new com.stardew.craft.port.PortClipContext(new Vec3(x,y+.56,z),new Vec3(x,y-.56,z),
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,net.minecraft.world.phys.shapes.CollisionContext.empty()));
        if (ray.getType()!=HitResult.Type.BLOCK || ray.getDirection()!=Direction.UP || ray.isInside()) return null;
        var p = ray.getLocation();
        if (!level.getFluidState(BlockPos.containing(p.add(0,.01,0))).isEmpty()) return null;
        var body = new AABB(x-.31,p.y+.001,z-.31,x+.31,p.y+1.25,z+.31);
        return level.getBlockCollisions(null,body).iterator().hasNext() ? null : p;
    }

    private static Vec3 findSite(ServerLevel level,StardewNpcEntity spouse,Set<BlockPos> occupied) {
        var origin = spouse.blockPosition();
        var facing = spouse.getDirection();
        var side = facing.getAxis()==Direction.Axis.Z ? facing.getCounterClockWise() : facing.getClockWise();
        var order = new Direction[]{facing.getOpposite(),side,side.getOpposite(),facing};
        var queue = new ArrayDeque<BlockPos>();
        var seen = new HashSet<BlockPos>();
        seen.add(origin);
        queue.add(origin);
        Vec3 shared = null;
        for (int ring=1; ring<=5; ring++) {
            for (int i=queue.size(); i>0; i--) {
                var from = queue.removeFirst();
                for (var dir : order) {
                    var next=from.relative(dir);
                    if (!seen.add(next)) continue;
                    var p = surface(level,next,spouse.getY());
                    if (p == null) continue;
                    queue.addLast(next);
                    var clearance = new AABB(next).inflate(.99,.5,.99);
                    if (!level.getEntities((net.minecraft.world.entity.Entity)null,clearance,e -> e.isAlive() && !e.isSpectator()
                            && (e instanceof ServerPlayer || e instanceof StardewNpcEntity && !e.isInvisible())).isEmpty()) continue;
                    boolean clear = BlockPos.betweenClosedStream(next.offset(-1,0,-1),next.offset(1,0,1))
                            .allMatch(cell -> surface(level,cell,p.y)!=null);
                    if (clear && !occupied.contains(BlockPos.containing(p))) return p;
                    if (clear && shared==null) shared=p;
                }
            }
        }
        return shared;
    }

    static final class Visit {
        final UUID child;
        final BlockPos anchor;
        private BlockPos target;
        private int wait;
        private UUID greeted;
        private int greetingTicks;

        Visit(UUID child,BlockPos anchor) { this.child=child; this.anchor=anchor; }

        void greet(ServerPlayer player) { greeted=player.getUUID(); greetingTicks=80; }

        void tick(ServerLevel level,CribInfant actor) {
            if (greetingTicks>0) {
                greetingTicks--;
                var player = level.getPlayerByUUID(greeted);
                if (player!=null && !player.isRemoved()) {
                    var d=player.position().subtract(actor.position());
                    actor.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));
                    actor.setToddlerState(ChildToddling.IDLE);
                    return;
                }
                greetingTicks=0;
            }
            greeted=null;
            if (wait>0) wait--;
            if (target==null && wait==0) {
                var random=actor.crawlRandom();
                target=anchor.offset(random.nextInt(3)-1,0,random.nextInt(3)-1);
                wait=160+random.nextInt(120);
            }
            if (target!=null) {
                var goal=net.minecraft.world.phys.Vec3.atBottomCenterOf(target);
                var pos=actor.position();
                double dx=goal.x-pos.x, dz=goal.z-pos.z;
                if (Math.abs(dx)+Math.abs(dz)>.001) {
                    double x=pos.x+com.stardew.craft.port.PortJava.clamp(dx,-.125,.125);
                    double z=Math.abs(dx)>.001 ? pos.z : pos.z+com.stardew.craft.port.PortJava.clamp(dz,-.125,.125);
                    var floor=surface(level,BlockPos.containing(x,pos.y,z),pos.y);
                    if (floor!=null) {
                        var box=actor.getBoundingBox().move(x-pos.x,floor.y-pos.y+.001,z-pos.z);
                        if (!level.getBlockCollisions(actor,box).iterator().hasNext()
                                && level.getEntitiesOfClass(StardewNpcEntity.class,box,e->!e.isInvisible()).isEmpty()) {
                            actor.setYRot((float)Math.toDegrees(Math.atan2(pos.x-x,z-pos.z)));
                            actor.setPos(x,floor.y,z);
                            actor.setToddlerState(ChildToddling.WALK);
                            return;
                        }
                    }
                }
                target=null;
            }
            actor.setToddlerState(ChildToddling.IDLE);
        }
    }
}
