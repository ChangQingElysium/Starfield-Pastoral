package com.stardew.craft.animal.runtime;

import com.stardew.craft.building.runtime.BuildingBounds;
import com.stardew.craft.building.runtime.BuildingRecord;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.entity.ModEntities;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

import java.util.*;

/** One placement pass per loaded home. Existing drops keep their cells when animals walk over them. */
final class LivestockFloor {
    private final ServerLevel level;
    private final BuildingRecord home;
    private final BuildingBounds bounds;
    private final Map<BlockPos, UUID> occupied = new HashMap<>();
    private final Map<UUID, BlockPos> origins = new HashMap<>();
    private final Set<BlockPos> feet = new HashSet<>();

    LivestockFloor(ServerLevel level, BuildingRecord home, List<LivestockRecord> residents,
                   List<LivestockWorldData.Product> existing) {
        this.level = level;
        this.home = home;
        bounds = LivestockHomes.floorBounds(home);
        for (var product : existing) {
            var pos = product.position();
            if (product.home().equals(home.id()) && pos != null && bounds.contains(pos)) occupied.putIfAbsent(pos, product.id());
        }
        for (var animal : residents) {
            if (!animal.livesIn(home)) continue;
            var live = level.getEntity(animal.id());
            var pos = live != null ? live.blockPosition() : animal.location() == null ? null : animal.location().position();
            if (pos != null && bounds.contains(pos)) {
                origins.put(animal.id(), pos);
                feet.add(pos);
            }
        }
    }

    void placeWitchEgg(LivestockWorldData data, UUID id, boolean golden,
                       com.stardew.craft.util.StardewDeterministicRandom random) {
        if (data.egg(id) != null) return;
        // The adapted coop already excludes the map's outer wall margin.
        var min = bounds.min();
        var max = bounds.maxExclusive();
        for (int attempt = 0; attempt < 200; attempt++) {
            int x = min.getX() + random.nextInt(max.getX() - min.getX());
            int z = min.getZ() + random.nextInt(max.getZ() - min.getZ());
            for (int y = min.getY(); y < max.getY(); y++) {
                var pos = new BlockPos(x, y, z);
                if (occupied.containsKey(pos) || feet.contains(pos) || !floor(pos)) continue;
                String item = golden ? "stardewcraft:golden_egg" : "stardewcraft:void_egg";
                var egg = new LivestockWorldData.Product(id, id, home.id(), false, 0, item, 1, pos);
                data.product(egg);
                sync(level, egg);
                return;
            }
        }
    }

    private boolean floor(BlockPos pos) {
        return bounds.contains(pos) && level.hasChunkAt(pos)
                && level.getFluidState(pos).isEmpty()
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos).canBeReplaced() && !LivestockHomes.onEquipment(level, pos);
    }

    LivestockWorldData.Product place(LivestockWorldData.Product product) {
        var old = product.position();
        // Outdoor finds use their dig location, even when their home moves or unloads.
        if (old != null && (product.truffle() || !home.claim().contains(old))) return product;
        if (old != null && product.id().equals(occupied.get(old))) {
            if (floor(old)) return product;
            occupied.remove(old);
        }
        var origin = origins.getOrDefault(product.animal(), LivestockHomes.preferred(home));
        if (!bounds.contains(origin)) origin = LivestockHomes.preferred(home);
        var queue = new ArrayDeque<BlockPos>();
        var seen = new HashSet<BlockPos>();
        queue.add(origin);
        seen.add(origin);
        while (!queue.isEmpty()) {
            var pos = queue.removeFirst();
            if (floor(pos) && !occupied.containsKey(pos) && !feet.contains(pos)
                    && level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty()) {
                occupied.put(pos, product.id());
                return product.at(pos);
            }
            // Search the walkable floor, never the top of a roof or the other side of a wall.
            for (var direction : Direction.Plane.HORIZONTAL) {
                var next = pos.relative(direction);
                if (seen.add(next) && floor(next)) queue.addLast(next);
            }
        }
        // No room yet. Retain the original receipt and retry when a cell becomes available.
        return old == null ? product : product.at(null);
    }

    static void project(MinecraftServer server, BuildingWorldData buildings, LivestockWorldData data) {
        var products = data.eggs();
        if (products.isEmpty()) return;
        var byHome = new LinkedHashMap<UUID, List<LivestockWorldData.Product>>();
        for (var product : products) byHome.computeIfAbsent(product.home(), ignored -> new ArrayList<>()).add(product);
        var residents = new HashMap<UUID, List<LivestockRecord>>();
        for (var animal : data.all()) {
            if (byHome.containsKey(animal.home()))
                residents.computeIfAbsent(animal.home(), ignored -> new ArrayList<>()).add(animal);
        }
        for (var entry : byHome.entrySet()) {
            var home = buildings.find(entry.getKey());
            if (LivestockHomes.suspended(buildings, home)) continue;
            var level = LivestockService.level(server, home);
            if (level == null) continue;
            projectHome(level, data, home, residents.getOrDefault(home.id(), List.of()), entry.getValue());
        }
    }

    static void projectHome(ServerLevel level, LivestockWorldData data, BuildingRecord home,
                            List<LivestockRecord> residents, List<LivestockWorldData.Product> products) {
        var bounds = LivestockHomes.floorBounds(home);
        boolean loaded = level.hasChunksAt(bounds.min(), bounds.maxInclusive());
        LivestockFloor floor = null;
        for (var original : products) {
            var product = original;
            if (product.position() == null || (!product.truffle() && home.claim().contains(product.position()))) {
                if (!loaded) continue;
                if (floor == null) floor = new LivestockFloor(level, home, residents, products);
                product = floor.place(original);
                if (product != original) data.product(product);
            }
            sync(level, product);
        }
    }

    static void sync(ServerLevel level, LivestockWorldData.Product product) {
        var existing = level.getEntity(product.id());
        var spawn = product.position();
        if (spawn == null || !level.hasChunkAt(spawn)) {
            if (existing instanceof LivestockProductEntity) existing.discard();
            return;
        }
        if (existing instanceof LivestockProductEntity pickup) {
            if (!pickup.blockPosition().equals(spawn)) pickup.setPos(Vec3.atBottomCenterOf(spawn));
            return;
        }
        if (existing != null || LivestockProjection.alreadyPresent(level, product.id())) return;
        var stack = LivestockProductEntity.stack(product, level);
        if (stack.isEmpty()) return;
        var pickup = new LivestockProductEntity(ModEntities.LIVESTOCK_PRODUCT.get(), level);
        pickup.setUUID(product.id());
        pickup.setItem(stack);
        pickup.setPos(Vec3.atBottomCenterOf(spawn));
        level.addFreshEntity(pickup);
    }
}
