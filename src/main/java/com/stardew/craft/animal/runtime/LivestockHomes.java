package com.stardew.craft.animal.runtime;

import com.stardew.craft.building.runtime.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.function.Predicate;

public final class LivestockHomes {
    private LivestockHomes() {}
    /** A hidden move preview has the same unavailable facilities as a pending transfer. */
    public static boolean suspended(BuildingWorldData buildings, BuildingRecord home) {
        return home == null || home.phase() == BuildingRecord.Phase.MISSING || !PrefabDefinitions.available(home)
                || buildings.pendingLivestock(home.id()) || buildings.transfer(home.id()) != null || buildings.hiddenForMove(home.id());
    }
    // A visible move preview keeps residents active but reserves the home against new purchases and transfers.
    static boolean receivingBlocked(BuildingWorldData buildings, BuildingRecord home) {
        return suspended(buildings, home) || buildings.moveLift(home.id()) != null;
    }

    public static com.stardew.craft.animal.model.AnimalBuildingTierDefinition rules(BuildingRecord home) {
        String family=home.family().getNamespace().equals("stardewcraft")?home.family().getPath():home.family().toString();
        return com.stardew.craft.animal.model.AnimalBuildingTierDefinitions.find(family,home.tier());
    }
    public static int capacity(BuildingRecord home) { var rules=rules(home);return rules==null?0:rules.capacity(); }
    public static boolean allowsPregnancy(BuildingRecord home) {var rules=rules(home);return rules!=null&&rules.allowsPregnancy();}
    public static boolean automaticFeed(BuildingRecord home) {var rules=rules(home);return rules!=null&&rules.automaticFeed();}
    public static int capacity(ServerLevel level,BuildingRecord home) {
        var rule=com.stardew.craft.api.v1.agriculture.StardewAgricultureDataApi.building(level,home.manager(),level.getBlockState(home.manager()));
        return rule==null?capacity(home):Math.max(0,rule.capacity());
    }
    public static boolean accepts(ServerLevel level,BuildingRecord home,LivestockSpecies species) {
        if(!accepts(home,species))return false;
        var rule=com.stardew.craft.api.v1.agriculture.StardewAgricultureDataApi.building(level,home.manager(),level.getBlockState(home.manager()));
        if(rule==null||rule.acceptedAnimals().isEmpty())return true;
        var entity=species.entityType();return entity!=null&&rule.acceptedAnimals().contains(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(entity));
    }
    public static void describe(net.minecraft.nbt.CompoundTag row,ServerLevel level,BuildingRecord home) {
        var allowed=new net.minecraft.nbt.ListTag();
        for(var species:LivestockSpecies.values())if(accepts(level,home,species))allowed.add(net.minecraft.nbt.StringTag.valueOf(species.id()));
        row.put("AllowedSpecies",allowed);
        row.putString("HomeMode", home.mode().name());
        row.putString("HomeDimension", home.dimension().toString());
        var title=home.title();if(title.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents translated)row.putString("TitleKey",translated.getKey());else row.putString("Title",title.getString());
    }
    public static boolean offered(net.minecraft.nbt.CompoundTag home,net.minecraft.nbt.CompoundTag animal) {
        return home.getList("AllowedSpecies",8).stream().anyMatch(id->id.getAsString().equals(animal.getString("Species")));
    }
    public static int capacity(int tier) { return tier * 4; }
    public static boolean housingFamily(BuildingRecord home) {
        for (var species : LivestockSpecies.values())
            if (species.known() && home.family().equals(species.family())) return true;
        return false;
    }

    public static boolean accepts(BuildingRecord home) {
        return home != null && !UtilityBuildings.SLIME_HUTCH.equals(home.family())
                && !UtilityBuildings.supported(home.family()) && PrefabDefinitions.available(home)
                && (home.phase() == BuildingRecord.Phase.READY || home.phase() == BuildingRecord.Phase.UPGRADING)
                && home.residence() == BuildingRecord.Residence.VALID;
    }
    public static boolean accepts(BuildingRecord home, LivestockSpecies species) {
        return species.known() && accepts(home) && home.family().equals(species.family());
    }
    /** Living space for residents and indoor equipment. The construction claim also includes the yard. */
    public static BuildingBounds bounds(BuildingRecord home) {
        if (home.mode() == BuildingRecord.Mode.SELF_BUILT) return home.claim();
        var tier = PrefabDefinitions.get(home.family()).tier(home.tier());
        var room = tier.animalRoom() == null ? tier.bounds() : tier.animalRoom();
        return PrefabDefinitions.transform(room, home.anchor(), PrefabDefinitions.rotation(home.facing()));
    }

    /** Jumping above a floor is still indoors. New arrivals and eggs belong on the actual floor. */
    static BuildingBounds floorBounds(BuildingRecord home) {
        var room = bounds(home);
        if (!hasFixedFloor(home)) return room;
        return new BuildingBounds(room.min(), new BlockPos(room.maxExclusive().getX(),
                room.min().getY() + 1, room.maxExclusive().getZ()));
    }

    static boolean hasFixedFloor(BuildingRecord home) {
        return home.mode() != BuildingRecord.Mode.SELF_BUILT
                && PrefabDefinitions.get(home.family()).tier(home.tier()).animalRoom() != null;
    }

    // A shelf is inside for weather and bedtime, but is not a destination or a saved landing.
    static boolean aboveFloor(BuildingRecord home, BuildingBounds room, BlockPos pos) {
        return pos.getY() > room.min().getY() && room.contains(pos) && hasFixedFloor(home);
    }

    public static boolean hasWitchSpace(ServerLevel level, BuildingRecord home) {
        var data = LivestockWorldData.get(level.getServer());
        if (data.occupancy(home) >= capacity(home)) return false;
        var room = bounds(home);
        long count = data.eggs().stream().filter(egg -> egg.home().equals(home.id())
                && egg.position() != null && room.contains(egg.position())).count();
        return belowWitchLimit(level, room, count);
    }

    static boolean belowWitchLimit(ServerLevel level, BuildingBounds room, long count) {
        if (count >= 50) return false;
        for (var pos : BlockPos.betweenClosed(room.min(), room.maxInclusive())) {
            var state = level.getBlockState(pos);
            if (state.isAir()) continue;
            var block = state.getBlock();
            var part = com.stardew.craft.block.decor.MapDecorStaticBlock.PART;
            if (state.hasProperty(part) && state.getValue(part) != com.stardew.craft.block.decor.MapDecorStaticBlock.Part.MAIN)
                continue;
            // Machine extensions share the root item but have no block entity.
            var entity = level.getBlockEntity(pos);
            boolean craftable = block.asItem().builtInRegistryHolder().is(com.stardew.craft.core.ModTags.Items.BIG_CRAFTABLES)
                    && (entity != null || state.hasProperty(part) || !(block instanceof net.minecraft.world.level.block.EntityBlock));
            if (craftable || block instanceof com.stardew.craft.block.decor.RuralFenceBlock
                    || block instanceof com.stardew.craft.block.decor.FarmFenceGateBlock
                    || block instanceof com.stardew.craft.block.utility.SprinklerBlock
                    || entity instanceof com.stardew.craft.blockentity.WoodSignBlockEntity
                    || entity instanceof com.stardew.craft.blockentity.TimedProductionBlockEntity
                    || entity instanceof net.minecraft.world.Container
                    || entity instanceof com.stardew.craft.blockentity.WickedStatueBlockEntity) {
                if (++count >= 50) return false;
            }
        }
        return true;
    }

    public static void placeWitchEgg(ServerLevel level, BuildingRecord home, java.util.UUID id,
                                     boolean golden, com.stardew.craft.util.StardewDeterministicRandom random) {
        var data = LivestockWorldData.get(level.getServer());
        new LivestockFloor(level, home, data.all(), data.eggs()).placeWitchEgg(data, id, golden, random);
    }

    public static BlockPos preferred(BuildingRecord home) {
        if (home.mode() == BuildingRecord.Mode.SELF_BUILT) return home.manager().relative(home.facing());
        var tier = PrefabDefinitions.get(home.family()).tier(home.tier());
        return PrefabDefinitions.world(tier.animalSpawn(), tier.anchor(), home.anchor(), PrefabDefinitions.rotation(home.facing()));
    }
    // The feet can straddle a cell boundary while the centre is over air. Check
    // actual support, including partial-height equipment, before moving a resident.
    static boolean standingOnEquipment(ServerLevel level, net.minecraft.world.entity.Entity resident) {
        var body = resident.getBoundingBox();
        var feet = new net.minecraft.world.phys.AABB(body.minX, body.minY - .001, body.minZ,
                body.maxX, body.minY, body.maxZ);
        return level.findSupportingBlock(resident, feet)
                .filter(pos -> com.stardew.craft.api.v1.agriculture.StardewAnimalFacilities.occupiesFloor(level, pos))
                .isPresent();
    }

    static boolean onEquipment(ServerLevel level, BlockPos feet) {
        return com.stardew.craft.api.v1.agriculture.StardewAnimalFacilities.occupiesFloor(level, feet)
                || com.stardew.craft.api.v1.agriculture.StardewAnimalFacilities.occupiesFloor(level, feet.below());
    }

    public static boolean safe(ServerLevel level, BuildingBounds bounds, BlockPos pos) {
        return safe(level, bounds, pos, LivestockSpecies.WHITE_CHICKEN.dimensions(false));
    }
    public static boolean safe(ServerLevel level, BuildingBounds bounds, BlockPos pos, net.minecraft.world.entity.EntityDimensions body) {
        return bounds.contains(pos) && level.hasChunkAt(pos) && level.getFluidState(pos).isEmpty()
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                && !onEquipment(level, pos)
                && level.noCollision(body.makeBoundingBox(pos.getX() + .5, pos.getY() + .01, pos.getZ() + .5));
    }
    public static BlockPos spawn(ServerLevel level, BuildingRecord home) {
        return spawn(level, home, LivestockSpecies.WHITE_CHICKEN, false);
    }
    public static BlockPos spawn(ServerLevel level, BuildingRecord home, LivestockSpecies species, boolean baby) {
        var body = species.dimensions(baby);
        return nearest(level, home, body, pos -> !occupied(level, pos, body));
    }

    private static BlockPos nearest(ServerLevel level, BuildingRecord home, net.minecraft.world.entity.EntityDimensions body,
                                    Predicate<BlockPos> available) {
        var bounds = floorBounds(home); var preferred = preferred(home);
        if (safe(level, bounds, preferred, body) && available.test(preferred)) return preferred;
        BlockPos best = null;
        double distance = Double.MAX_VALUE;
        for (var pos : BlockPos.betweenClosed(bounds.min(), bounds.maxInclusive())) {
            double candidate = pos.distSqr(preferred);
            if (candidate >= distance || !safe(level, bounds, pos, body) || !available.test(pos)) continue;
            best = pos.immutable();
            if (candidate == 0) return best;
            distance = candidate;
        }
        return best;
    }

    /** Reserve unchanged landings first. Replay uses the journal, never half-moved live entities. */
    public static Map<UUID, Vec3> transferLandings(ServerLevel level, BuildingRecord home,
                                                    Map<LivestockRecord, Vec3> targets, Set<UUID> following) {
        if (targets.isEmpty()) return Map.of();
        var reserved = new ArrayList<AABB>();
        var result = new HashMap<UUID, Vec3>();
        var bounds = floorBounds(home);
        for (var entry : targets.entrySet()) {
            var animal = entry.getKey();
            if (following.contains(animal.id())) continue;
            var position = entry.getValue();
            var box = animal.species().dimensions(animal.baby()).makeBoundingBox(position);
            // A larger or overlapping shell can put a wall through an outdoor resident.
            // Leave distant grazing animals alone, including those in unloaded chunks.
            if (BuildingPlacementService.aabb(home.claim()).intersects(box)
                    && level.getBlockCollisions(null, box).iterator().hasNext()) continue;
            result.put(animal.id(), position);
            reserved.add(box);
        }
        for (var entry : targets.entrySet()) {
            var animal = entry.getKey();
            if (!following.contains(animal.id())) continue;
            var position = entry.getValue();
            var body = animal.species().dimensions(animal.baby());
            var box = body.makeBoundingBox(position);
            if (!safe(level, bounds, BlockPos.containing(position), body) || !level.noCollision(box)
                    || reserved.stream().anyMatch(box::intersects)) continue;
            result.put(animal.id(), position);
            reserved.add(box);
        }
        for (var animal : targets.keySet()) {
            if (result.containsKey(animal.id())) continue;
            var body = animal.species().dimensions(animal.baby());
            var cell = nearest(level, home, body, pos -> {
                var box = body.makeBoundingBox(Vec3.atBottomCenterOf(pos));
                return reserved.stream().noneMatch(box::intersects);
            });
            if (cell == null) continue;
            var position = Vec3.atBottomCenterOf(cell);
            reserved.add(body.makeBoundingBox(position));
            result.put(animal.id(), position);
        }
        return result;
    }

    static boolean occupied(ServerLevel level, BlockPos pos, net.minecraft.world.entity.EntityDimensions body) {
        var box = body.makeBoundingBox(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
        return !level.getEntitiesOfClass(net.minecraft.world.entity.PathfinderMob.class, box,
                mob -> mob instanceof LivestockEntity || mob instanceof com.stardew.craft.entity.animal.BaseCoopAnimalEntity).isEmpty();
    }
    /**
     * Unloaded-livestock simulation reads these chunks every 100 ticks. Without a ticket each
     * synchronous load was dropped right after and read back from disk on the next pass, a
     * recurring main-thread stall. The non-ticking (level 33) ticket refreshes on every load
     * and expires 15 s after the last one, so no random ticks, entities or spawning are added.
     */
    private static final net.minecraft.server.level.TicketType<net.minecraft.world.level.ChunkPos> SIMULATION =
            net.minecraft.server.level.TicketType.create("stardewcraft_livestock_simulation",
                    Comparator.comparingLong(net.minecraft.world.level.ChunkPos::toLong), 300);

    public static void load(ServerLevel level, BuildingBounds bounds) {
        for (int x = bounds.min().getX() >> 4; x <= bounds.maxInclusive().getX() >> 4; x++)
            for (int z = bounds.min().getZ() >> 4; z <= bounds.maxInclusive().getZ() >> 4; z++) {
                var chunk = new net.minecraft.world.level.ChunkPos(x, z);
                level.getChunkSource().addRegionTicket(SIMULATION, chunk, 0, chunk);
                level.getChunk(x, z);
            }
    }
}
