package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.entity.ModEntities;
import com.stardew.craft.entity.passive.PerchFlightPath;
import com.stardew.craft.entity.passive.PerchingEntity;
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
public final class CoveParrot extends PerchingEntity {
    private record Perch(BlockPos support, String block, Vec3 feet) {
        Perch shift(BlockPos offset) {
            return offset.equals(BlockPos.ZERO) ? this : new Perch(support.offset(offset), block, feet.add(Vec3.atLowerCornerOf(offset)));
        }
        boolean available(ServerLevel level) {
            if (!level.hasChunkAt(support) || !level.isPositionEntityTicking(support)) return false;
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
    private static Perch perchAt(ServerLevel level, int index, BlockPos offset) {
        var site = PERCHES.get(index);
        var palm = PALM.support.offset(offset);
        // Existing islands keep their original low vault and its established cable landing.
        if (site == PALM && level.hasChunkAt(palm) && level.isPositionEntityTicking(palm)
                && level.getBlockState(palm.above()).is(ModBlocks.MINE_EARTH_WALL.get())) return OLD_BANK_CORD.shift(offset);
        return site.shift(offset);
    }

    /** Offset of the island copy this bird belongs to (always ZERO in the valley). */
    private BlockPos site() { return IslandInstanceSlots.translation(level(), blockPosition()); }

    private static List<Vec3> corridor(BlockPos offset) {
        if (offset.equals(BlockPos.ZERO)) return CORRIDOR;
        var shift = Vec3.atLowerCornerOf(offset);
        return CORRIDOR.stream().map(p -> p.add(shift)).toList();
    }

    private static final AABB ROOM = new AABB(233,46,1885,273,57,1926);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(CoveParrot.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MOTION = SynchedEntityData.defineId(CoveParrot.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> SINCE = SynchedEntityData.defineId(CoveParrot.class, EntityDataSerializers.LONG);
    public enum Motion { PERCHED, TAKEOFF, FLAP, GLIDE, LAND }
    private static final Motion[] MOTIONS = Motion.values();
    private int perch, waitFrames, lookFrames, retryTick;
    private static final double STARTLE = 200.0 / 64;

    public CoveParrot(EntityType<? extends CoveParrot> type, Level level) {
        super(type, level);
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
        populate(level, BlockPos.ZERO, party);
    }

    static void populate(ServerLevel level, BlockPos offset, boolean party) {
        var flock = level.getEntitiesOfClass(CoveParrot.class, ROOM.move(Vec3.atLowerCornerOf(offset)));
        if (!party || level.players().stream().noneMatch(p -> SoutheastBeachPassage.insideCove(p.blockPosition().subtract(offset)))) {
            flock.forEach(Entity::discard);
            return;
        }
        var free = freePerches(level, offset, flock, false);
        for (int i = flock.size(); i < 3 && !free.isEmpty(); i++) {
            var bird = new CoveParrot(ModEntities.COVE_PARROT.get(), level);
            bird.perch = free.remove(level.random.nextInt(free.size()));
            bird.setPos(perchAt(level,bird.perch,offset).feet);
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
            case 2 -> position().distanceToSqr(PALM.shift(site()).feet) < 1e-6 ? 90 : 0;
            default -> 0;
        };
        setYRot(yaw + (random.nextBoolean() ? 180 : 0));
    }

    private static List<Integer> freePerches(ServerLevel level, BlockPos offset, List<CoveParrot> flock, boolean avoidPlayers) {
        var free = new ArrayList<Integer>();
        for (int i = 0; i < PERCHES.size(); i++) {
            var p = perchAt(level,i,offset);
            int index = i;
            if (flock.stream().anyMatch(b -> b.perch == index) || !p.available(level)) continue;
            if (!avoidPlayers || !startled(level,offset,p.feet)) free.add(i);
        }
        return free;
    }

    private static boolean startled(ServerLevel level, BlockPos offset, Vec3 point) {
        for (var player : level.players()) {
            if (player.isSpectator() || !player.isAlive()
                    || !SoutheastBeachPassage.insideCove(player.blockPosition().subtract(offset))) continue;
            double dx = player.getX()-point.x, dz = player.getZ()-point.z;
            if (dx*dx+dz*dz < STARTLE*STARTLE) return true;
        }
        return false;
    }

    @Override protected void flightMotion(FlightMotion action) {
        motion(switch (action) {
            case TAKEOFF -> Motion.TAKEOFF;
            case FLAP -> Motion.FLAP;
            case GLIDE -> Motion.GLIDE;
            case LAND -> Motion.LAND;
        });
    }

    @Override protected void landed() {
        motion(Motion.PERCHED);
        facePerch();
        waitFrames = 350 + random.nextInt(150) + (random.nextFloat()<.75F ? 200+random.nextInt(100) : 0);
    }

    @Override protected void perchedTick(ServerLevel level) {
        var offset = site();
        if (tickCount % 10 == 0) {
            var site = perchAt(level,perch,offset);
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
        if (tickCount >= retryTick && (waitFrames <= 0 || tickCount % 5 == 0 && startled(level,offset,position()))) {
            var free = freePerches(level,offset,level.getEntitiesOfClass(CoveParrot.class,ROOM.move(Vec3.atLowerCornerOf(offset))),true);
            while (!free.isEmpty()) {
                int next = free.remove(random.nextInt(free.size()));
                var path = PerchFlightPath.route(position(), perchAt(level,next,offset).feet, corridor(offset), p -> clear(level, p));
                if (path.isEmpty()) continue;
                perch = next; // Reserve on departure, before another bird receives its tick.
                takeOff(path);
                return;
            }
            waitFrames = 800 + random.nextInt(400);
            retryTick = tickCount + 20;
        }
    }

    private static boolean clear(ServerLevel level, Vec3 p) {
        if (!level.hasChunkAt(BlockPos.containing(p))) return false;
        var bounds = new AABB(p.x-.42,p.y+.015,p.z-.42,p.x+.42,p.y+1.065,p.z+.42);
        return !level.getBlockCollisions(null,bounds).iterator().hasNext();
    }

    @Override protected boolean flightClear(ServerLevel level, Vec3 pos) { return clear(level,pos); }
}
