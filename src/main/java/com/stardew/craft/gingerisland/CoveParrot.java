package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.entity.ModEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** PerchingBirds in IslandSouthEastCave: three birds share five exclusive landing places. */
public final class CoveParrot extends Entity {
    private record Perch(BlockPos support, String block, Vec3 feet) {
        boolean available(ServerLevel level) {
            if (!level.isPositionEntityTicking(support)) return false;
            var state = level.getBlockState(support);
            boolean present = switch (block) {
                case "cord" -> state.is(ModBlocks.PIRATE_WALL_GLOW.get());
                case "palm" -> state.is(ModBlocks.PIRATE_PARTY_PALM.get())
                        && state.getValue(PiratePartyPalm.SECTION) == PiratePartyPalm.Section.CROWN;
                default -> state.is(GingerIslandBlocks.get(block));
            };
            return present && clear(level, feet);
        }
    }
    private static Perch cord(int x, int y, int z) {
        // Top of the level middle section of the suspended cable, in model pixels.
        return new Perch(new BlockPos(x,y,z), "cord", new Vec3(x+.5,y+8.872583/16,z+.5));
    }
    private static final Perch PALM = new Perch(new BlockPos(258,52,1902), "palm", new Vec3(258.5,52.625,1902.5));
    private static final Perch OLD_BANK_CORD = cord(253,52,1898);
    private static final List<Perch> PERCHES = List.of(cord(244,54,1892),
            new Perch(new BlockPos(267,51,1891), "ginger_pirate_barrel_dark", new Vec3(267.5,52.3125,1891.75)),
            PALM,
            cord(261,54,1891),
            new Perch(new BlockPos(260,51,1894), "ginger_pirate_round_table", new Vec3(260.53,52,1894.35)));
    // Flight corridors below the changing roof height, including the turn around the skull flag.
    private static final List<Vec3> CORRIDOR = List.of(new Vec3(247.2,52.95,1893.1),
            new Vec3(251.5,52.65,1894.55), new Vec3(254.45,52.0,1895.35),
            new Vec3(254.35,51.8,1896.85), new Vec3(258.3,52.62,1894.65),
            new Vec3(262.45,53.10,1892.85), new Vec3(265.65,53.44,1892.4),
            new Vec3(267.5,53.58,1891.75), new Vec3(255.4,51.85,1903.45),
            new Vec3(258.5,52.73,1903.55));
    private static Perch perchAt(ServerLevel level, int index) {
        var site = PERCHES.get(index);
        // Existing islands keep their original low vault and its established cable landing.
        if (site == PALM && level.isPositionEntityTicking(PALM.support)
                && level.getBlockState(PALM.support.above()).is(ModBlocks.MINE_EARTH_WALL.get())) return OLD_BANK_CORD;
        return site;
    }

    private static final AABB ROOM = new AABB(233,46,1885,273,57,1926);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(CoveParrot.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MOTION = SynchedEntityData.defineId(CoveParrot.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> SINCE = SynchedEntityData.defineId(CoveParrot.class, EntityDataSerializers.LONG);
    public enum Motion { PERCHED, TAKEOFF, FLAP, GLIDE, LAND }
    private static final Motion[] MOTIONS = Motion.values();
    private int perch, waitFrames, lookFrames, retryTick;
    private List<Leg> flight = List.of();
    private int segment;
    private double distance, speed, travelled, total;
    private static final double STARTLE = 200.0 / 64;

    public CoveParrot(EntityType<? extends CoveParrot> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override protected void defineSynchedData() {
        this.entityData.define(COLOR, 0); this.entityData.define(MOTION, 0); this.entityData.define(SINCE, 0L);
    }
    public int color() { return entityData.get(COLOR); }
    public Motion motion() { return MOTIONS[entityData.get(MOTION)]; }
    public long since() { return entityData.get(SINCE); }
    private void motion(Motion next) {
        if (motion() == next) return;
        entityData.set(MOTION, next.ordinal());
        entityData.set(SINCE, level().getGameTime());
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    static void populate(ServerLevel level, boolean party) {
        var flock = level.getEntitiesOfClass(CoveParrot.class, ROOM);
        if (!party || level.players().stream().noneMatch(p -> SoutheastBeachPassage.insideCove(p.blockPosition()))) {
            flock.forEach(Entity::discard);
            return;
        }
        var free = freePerches(level, flock, false);
        for (int i = flock.size(); i < 3 && !free.isEmpty(); i++) {
            var bird = new CoveParrot(ModEntities.COVE_PARROT.get(), level);
            bird.perch = free.remove(level.random.nextInt(free.size()));
            bird.setPos(perchAt(level,bird.perch).feet);
            bird.facePerch();
            bird.entityData.set(COLOR,level.random.nextInt(4));
            bird.waitFrames = 100 + level.random.nextInt(200);
            level.addFreshEntity(bird);
        }
    }

    private void facePerch() {
        // Line up with the narrow supports. On the palm, look along the bank under the low roof.
        int yaw = switch (perch) {
            case 0, 3 -> 90;
            case 2 -> position().distanceToSqr(PALM.feet) < 1e-6 ? 90 : 0;
            default -> 0;
        };
        setYRot(yaw + (random.nextBoolean() ? 180 : 0));
    }

    private static List<Integer> freePerches(ServerLevel level, List<CoveParrot> flock, boolean avoidPlayers) {
        var free = new ArrayList<Integer>();
        for (int i = 0; i < PERCHES.size(); i++) {
            var p = perchAt(level,i);
            int index = i;
            if (flock.stream().anyMatch(b -> b.perch == index) || !p.available(level)) continue;
            if (!avoidPlayers || !startled(level,p.feet)) free.add(i);
        }
        return free;
    }

    private static boolean startled(ServerLevel level, Vec3 point) {
        for (var player : level.players()) {
            if (player.isSpectator() || !player.isAlive() || !SoutheastBeachPassage.insideCove(player.blockPosition())) continue;
            double dx = player.getX()-point.x, dz = player.getZ()-point.z;
            if (dx*dx+dz*dz < STARTLE*STARTLE) return true;
        }
        return false;
    }

    private Vec3 clientTarget;
    private float clientYaw;
    private int lerpTicks;

    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        if (!level().isClientSide() || position().distanceToSqr(x, y, z) > 9) {
            super.lerpTo(x, y, z, yaw, pitch, steps, teleport);
            clientTarget = null;
            return;
        }
        clientTarget = new Vec3(x, y, z);
        clientYaw = yaw;
        lerpTicks = com.stardew.craft.port.PortJava.clamp(steps, 1, 3);
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            if (clientTarget != null) {
                setPos(position().lerp(clientTarget, 1.0 / lerpTicks));
                setYRot(net.minecraft.util.Mth.rotLerp(1.0F / lerpTicks, getYRot(), clientYaw));
                if (--lerpTicks == 0) clientTarget = null;
            }
            return;
        }
        if (!flight.isEmpty()) { fly(level); return; }
        if (tickCount % 10 == 0) {
            var site = perchAt(level,perch);
            if (!site.available(level) || position().distanceToSqr(site.feet) > 1e-6) { discard(); return; }
        }
        if ((lookFrames-=3) <= 0) {
            lookFrames = 10 + random.nextInt(20);
            if (random.nextFloat() < .75F) {
                lookFrames += 50 + random.nextInt(50);
                facePerch();
            }
        }
        waitFrames -= 3;
        if (tickCount >= retryTick && (waitFrames <= 0 || tickCount % 5 == 0 && startled(level,position()))) {
            var free = freePerches(level,level.getEntitiesOfClass(CoveParrot.class,ROOM),true);
            while (!free.isEmpty()) {
                int next = free.remove(random.nextInt(free.size()));
                var path = route(level, position(), perchAt(level,next).feet);
                if (path.isEmpty()) continue;
                perch = next; // Reserve on departure, before another bird receives its tick.
                flight = path;
                segment = 0;
                distance = speed = travelled = 0;
                total = flight.stream().mapToDouble(Leg::length).sum();
                motion(Motion.TAKEOFF);
                return;
            }
            waitFrames = 800 + random.nextInt(400);
            retryTick = tickCount + 20;
        }
    }

    private record Leg(Vec3 start, Vec3 end, double length, double arc) {
        Vec3 point(double t) {
            return start.lerp(end,t).add(0, Math.sin(t*Math.PI)*arc, 0);
        }
    }
    private static boolean clear(ServerLevel level, Vec3 p) {
        if (!level.hasChunkAt(BlockPos.containing(p))) return false;
        var bounds = new AABB(p.x-.42,p.y+.015,p.z-.42,p.x+.42,p.y+1.065,p.z+.42);
        return !level.getBlockCollisions(null,bounds).iterator().hasNext();
    }

    private static Leg span(ServerLevel level, Vec3 from, Vec3 to) {
        double length = from.distanceTo(to);
        int steps = (int)Math.ceil(length*4);
        double high = length >= 7 ? 200./64 : length >= 5 ? 150./64 : 20./64;
        for (double arc : new double[]{high,high*.4,0}) {
            var leg = new Leg(from,to,length,arc);
            boolean open = true;
            for (int i=1; i<=steps; i++) {
                if (!clear(level,leg.point((double)i/steps))) { open=false; break; }
            }
            if (open) return leg;
        }
        return null;
    }

    // Breadth-first over the handful of authored bends. A direct, roof-safe arc is tried first.
    private static List<Leg> route(ServerLevel level, Vec3 start, Vec3 end) {
        var nodes = new ArrayList<Vec3>();
        nodes.add(start); nodes.add(end); nodes.addAll(CORRIDOR);
        var seen = new boolean[nodes.size()];
        var queue = new java.util.ArrayDeque<Integer>();
        var pred = new int[nodes.size()];
        var incoming = new Leg[nodes.size()];
        queue.add(0); seen[0]=true;
        while (!queue.isEmpty()) {
            int i = queue.remove();
            for (int j=1; j<nodes.size(); j++) {
                if (seen[j]) continue;
                var leg = span(level,nodes.get(i),nodes.get(j));
                if (leg==null) continue;
                seen[j]=true; pred[j]=i; incoming[j]=leg;
                if (j==1) {
                    var path = new ArrayList<Leg>();
                    for (int k=j; k!=0; k=pred[k]) path.add(0, incoming[k]);
                    return path;
                }
                queue.add(j);
            }
        }
        return List.of();
    }

    private void fly(ServerLevel level) {
        var leg=flight.get(segment);
        boolean last = segment+1==flight.size();
        double remaining = total-travelled;
        // Three source frames per server tick, accelerating to five display pixels per frame.
        for (int i=0; i<3 && remaining>0; i++) {
            speed = remaining>20./64 ? Math.min(5./64,speed+.5/64)
                    : Math.max(1./64,Math.min(remaining*.25,speed));
            double advance=Math.min(speed,leg.length-distance);
            distance+=advance; travelled+=advance; remaining=total-travelled;
            if (distance>=leg.length-1e-7) break;
        }
        var p=leg.point(Math.min(1,distance/leg.length));
        if (!clear(level,p)) { discard(); return; }
        if (leg.start.x!=leg.end.x || leg.start.z!=leg.end.z)
            setYRot((float)Math.toDegrees(Math.atan2(leg.start.x-leg.end.x,leg.end.z-leg.start.z)));
        setPos(p);
        if (distance>=leg.length-1e-7) {
            if (!last) { segment++; distance=0; }
            else {
                flight=List.of(); motion(Motion.PERCHED); facePerch();
                waitFrames=350+random.nextInt(150)+(random.nextFloat()<.75F ? 200+random.nextInt(100) : 0);
            }
        } else if (last && remaining < 1.05) motion(Motion.LAND);
        else if (motion()!=Motion.TAKEOFF || level.getGameTime()-since()>=5)
            motion(travelled/total>.75 ? Motion.GLIDE : Motion.FLAP);
    }
}
