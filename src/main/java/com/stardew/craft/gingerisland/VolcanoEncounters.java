package com.stardew.craft.gingerisland;

import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.entity.monster.MagmaSpriteEntity;
import com.stardew.craft.event.MineMonsterSpawnHandler;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One shared encounter roll per room/day. Visiting twice does not refill defeated enemies. */
final class VolcanoEncounters {
    private int day = Integer.MIN_VALUE;
    private int trapDay = Integer.MIN_VALUE;
    private int bucket = -1;
    private long lastVisitTick = Long.MIN_VALUE;
    static final String BORN_DAY = "VolcanoSpawnDay";

    enum Birth {
        SPRITE("magma_sprite", true), SPARKER("magma_sparker", true), CAP("false_magma_cap", false), DUGGY("magma_duggy", false),
        LURK("lava_lurk", false), HEAD("hot_head", false), TIGER("tiger_slime", false);
        final String species;
        final boolean airborne;
        Birth(String species, boolean airborne) { this.species = species; this.airborne = airborne; }
        int encode(int site) { return ordinal() * 4096 + site; }
    }
    int[] plannedBirths;
    boolean sourceMarks;

    private void spawnPlanned(ServerLevel level, BlockPos origin, int floor) {
        for (int entry : plannedBirths) {
            Birth birth = Birth.values()[entry / 4096];
            var at = origin.offset(entry & 63, 5, (entry >> 6) & 63);
            if (birth == Birth.LURK ? !VolcanoMarkedEncounters.openPool(level,at) : !clear(level,at)) continue;
            MineMonsterSpawnHandler.spawnConfiguredMonster(level, birth.species,
                    Vec3.atBottomCenterOf(at).add(0, birth.airborne ? .8 : 0, 0), level.random.nextFloat() * 360, floor, mob -> {
                        mob.getPersistentData().putInt(BORN_DAY, day);
                        mob.getPersistentData().putInt("VolcanoFloor", floor);
                        mob.setPersistenceRequired();
                    });
        }
    }

    void load(CompoundTag tag) {
        if (tag.contains("EncounterDay")) day = tag.getInt("EncounterDay");
        if (tag.contains("TrapDay")) trapDay = tag.getInt("TrapDay");
        sourceMarks = tag.getBoolean("VolcanoSourceMarks");
        plannedBirths = tag.contains("VolcanoPopulation") ? tag.getIntArray("VolcanoPopulation") : null;
        bucket = tag.getInt("EncounterBucket");
    }
    void save(CompoundTag tag) {
        tag.putBoolean("VolcanoSourceMarks", sourceMarks);
        if (plannedBirths != null) tag.putIntArray("VolcanoPopulation", plannedBirths);
        tag.putInt("TrapDay", trapDay);
        tag.putInt("EncounterDay", day);
        tag.putInt("EncounterBucket", bucket);
    }
    boolean update(ServerLevel level, BlockPos origin, int floor, BlockPos start, BlockPos end, String plan, int generationDay, boolean dailyDirt) {
        boolean mushroom=plan.startsWith("mushroom_");
        var clock = StardewTimeManager.get();
        int now = clock.getCurrentTime() / 10;
        long tick = level.getGameTime();
        boolean alreadyOccupied = lastVisitTick == tick || lastVisitTick == tick - 1;
        lastVisitTick = tick;
        if (day == generationDay && bucket == now && trapDay == generationDay) return false;
        boolean fresh = day != generationDay;
        if (fresh) {
            var bounds = new AABB(Vec3.atLowerCornerOf(origin), Vec3.atLowerCornerOf(origin.offset(64, 16, 64)));
            for (var mob : level.getEntitiesOfClass(Mob.class, bounds, mob ->
                    mob.getPersistentData().contains(BORN_DAY)
                            && mob.getPersistentData().getInt(BORN_DAY) != generationDay)) {
                mob.discard();
            }
        }
        day = generationDay;
        bucket = now;
        if (level.getDifficulty() == Difficulty.PEACEFUL) { trapDay=generationDay; return true; }
        if (trapDay != generationDay) {
            trapDay = generationDay;
            for (var trap : VolcanoDailyPieces.plan(plan).traps()) {
                var pos = origin.offset(trap.position());
                var state = level.getBlockState(pos);
                var surface = state.getCollisionShape(level,pos);
                if (!surface.isEmpty() && surface.max(net.minecraft.core.Direction.Axis.Y) > .25) continue;
                if (!level.getBlockState(pos.above()).isAir() || level.getBlockState(pos.below()).isAir()) continue;
                double offset = surface.isEmpty() ? 0 : surface.max(net.minecraft.core.Direction.Axis.Y);
                MineMonsterSpawnHandler.spawnConfiguredMonster(level, "spiker", Vec3.atBottomCenterOf(pos).add(0,offset,0),
                        0, floor, mob -> {
                            ((com.stardew.craft.entity.monster.SpikerEntity)mob).setHeading(trap.heading());
                            mob.getPersistentData().putInt(BORN_DAY,generationDay);
                            mob.getPersistentData().putInt("VolcanoFloor",floor);
                            mob.setPersistenceRequired();
                        });
            }
        }
        if (fresh) {
            var rng = RandomSource.create(IslandInstanceSlots.generationSeed(level, origin) ^ origin.subtract(IslandInstanceSlots.translation(level, origin)).asLong() ^ (generationDay * 2654435761L));
            if (plannedBirths != null) {
                spawnPlanned(level, origin, floor);
                if (!sourceMarks) VolcanoMarkedEncounters.spawn(level, origin, floor, plan, rng, generationDay);
                return true;
            }
            double chance = mushroom ? .025 : .0008 + rng.nextInt(70) / 10000.0;
            if (plan.startsWith("monster_")) chance *= 2;
            if (VolcanoPassages.onlineFarmers(level, origin).stream().anyMatch(p -> p.hasEffect(ModMobEffects.MONSTER_MUSK.get())))
                chance *= 2;
            if (floor==0) {
                VolcanoMarkedEncounters.spawn(level,origin,0,plan,rng,generationDay);
                return true;
            }
            if (dailyDirt) {
                // GenerateDirtTiles has its own Duggy roll, including on mushroom floors.
                // Keep it independent of monster musk and the later population roll.
                var dirtRng = RandomSource.create(IslandInstanceSlots.generationSeed(level, origin) ^ origin.subtract(IslandInstanceSlots.translation(level, origin)).asLong() ^ (generationDay * 2654435761L) ^ 25L);
                var layout = VolcanoDailyPieces.plan(plan);
                for (int x = 0; x < 64; x++) for (int z = 0; z < 64; z++) {
                    if (!VolcanoMinerals.plain(layout,z*64+x) || near(x,z,start,2) || near(x,z,end,2)
                            || dirtRng.nextDouble() >= .015) continue;
                    var pos = origin.offset(x,5,z);
                    if (level.getBlockState(pos.below()).is(com.stardew.craft.block.ModBlocks.MINE_LAVA_SOIL.get())
                            && clear(level,pos)) spawn(level,pos,floor,false,false,dirtRng);
                }
            }
            for (int x = 0; x < 64; x++) for (int z = 0; z < 64; z++) {
                if (near(x, z, start, 5) || near(x, z, end, 5) || rng.nextDouble() >= chance) continue;
                var pos = origin.offset(x, 5, z);
                if (!clear(level,pos)) continue;
                if (mushroom && level.getBlockState(pos.below()).is(com.stardew.craft.block.ModBlocks.MINE_LAVA_SOIL.get())) continue;
                spawn(level, pos, floor, false, mushroom, rng);
            }
            VolcanoMarkedEncounters.spawn(level,origin,floor,plan,rng,generationDay);
        } else if (alreadyOccupied && floor>0 && level.random.nextDouble() < .1) {
            var visitors = level.players().stream().filter(p -> VolcanoPassages.inside(p.blockPosition(), origin)).toList();
            var bounds = new AABB(Vec3.atLowerCornerOf(origin), Vec3.atLowerCornerOf(origin.offset(64, 16, 64)));
            if (level.getEntitiesOfClass(MagmaSpriteEntity.class, bounds, Mob::isAlive).size() < visitors.size() * 4) {
                // Solid 3D cave walls replace the source map edge. Approach along the most distant open shoreline.
                var edge = switch (level.random.nextInt(4)) {
                    case 0 -> origin.offset(level.random.nextInt(64), 5, 0);
                    case 1 -> origin.offset(63, 5, level.random.nextInt(64));
                    case 2 -> origin.offset(level.random.nextInt(64), 5, 63);
                    default -> origin.offset(0, 5, level.random.nextInt(64));
                };
                for (var candidate : BlockPos.spiralAround(edge, 64, net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.SOUTH)) {
                    if (VolcanoPassages.inside(candidate, origin) && level.hasChunkAt(candidate)
                            && visitors.stream().noneMatch(p -> p.distanceToSqr(Vec3.atCenterOf(candidate)) < 12 * 12)
                            && clear(level, candidate)) {
                        if (spawn(level, candidate, floor, true, false, level.random)) {
                            for (var visitor : visitors) visitor.playNotifySound(
                                    com.stardew.craft.sound.ModSounds.MAGMA_SPRITE_SPOT.get(),
                                    net.minecraft.sounds.SoundSource.HOSTILE, 1, 1);
                        }
                        break;
                    }
                }
            }
        }
        return true;
    }
    private static boolean near(int x, int z, BlockPos marker, int radius) {
        return Math.abs(x - marker.getX()) <= radius && Math.abs(z - marker.getZ()) <= radius;
    }
    static boolean occupied(ServerLevel level, BlockPos feet) {
        var space = new AABB(feet).expandTowards(0, 1, 0);
        return !level.getEntitiesOfClass(LivingEntity.class, space, entity -> entity.isAlive() && !entity.isSpectator()
                && (entity instanceof Mob || entity instanceof Player)).isEmpty();
    }
    private static boolean clear(ServerLevel level, BlockPos pos) {
        var ground = level.getBlockState(pos.below()).getBlock();
        return (ground == com.stardew.craft.block.ModBlocks.MINE_LAVA_SOIL.get()
                || ground == GingerIslandBlocks.get("ginger_volcano_floor")
                || ground == GingerIslandBlocks.get("ginger_volcano_bridge_deck"))
                && level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir() && !occupied(level,pos);
    }
    private boolean spawn(ServerLevel level, BlockPos pos, int floor, boolean focused, boolean mushroom, RandomSource rng) {
        String kind;
        boolean burrowing = !focused && level.getBlockState(pos.below()).is(com.stardew.craft.block.ModBlocks.MINE_LAVA_SOIL.get());
        if (mushroom) kind = "false_magma_cap";
        else if (burrowing) kind = "magma_duggy";
        else kind = floor > 5 && rng.nextBoolean() ? "magma_sparker" : "magma_sprite";
        return MineMonsterSpawnHandler.spawnConfiguredMonster(level, kind, Vec3.atBottomCenterOf(pos).add(0, burrowing || mushroom ? 0 : .8, 0),
                level.random.nextFloat() * 360, floor, mob -> {
                    mob.getPersistentData().putInt(BORN_DAY, day);
                    mob.getPersistentData().putInt("VolcanoFloor",floor);
                    mob.setPersistenceRequired();
                    if (focused) ((MagmaSpriteEntity) mob).focusOnFarmers();
                }) != null;
    }
}
