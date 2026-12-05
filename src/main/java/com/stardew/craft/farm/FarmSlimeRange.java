package com.stardew.craft.farm;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.animal.runtime.LivestockHomes;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.monster.GreenSlimeEntity;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.monster.StardewMonsterEntity;
import com.stardew.craft.network.GlobalHudMessagePayload;
import com.stardew.craft.pet.PetEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Farm.DayUpdate counts characters, including unloaded residents, separately from livestock.
 * Record an escape by UUID so a distant farm needs no chunk ticket or replacement entity.
 */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class FarmSlimeRange extends SavedData {
    private record Resident(UUID farm, boolean slime) {}

    private final Map<UUID, Resident> residents = new HashMap<>();
    private final Set<UUID> escaped = new HashSet<>();
    private final Map<UUID, WeakReference<Entity>> loaded = new LinkedHashMap<>();
    private final Map<UUID, String> arrivalOrder = new LinkedHashMap<>();
    private final Map<UUID, Integer> lastDay = new HashMap<>();

    private static FarmSlimeRange get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(FarmSlimeRange::new, FarmSlimeRange::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(FarmSlimeRange::new, FarmSlimeRange::load)),
                "stardew_farm_slime_range");
    }

    private static boolean character(Entity entity) {
        return entity instanceof GreenSlimeEntity || entity instanceof PetEntity || entity instanceof StardewNpcEntity
                || entity instanceof net.minecraft.world.entity.animal.horse.Horse horse
                    && com.stardew.craft.horse.StableHorses.isStableHorse(horse)
                || entity instanceof StardewMonsterEntity && entity.getTags().contains(WildernessFarmMonsterService.MOB_TAG);
    }

    // A previously unloaded escape must disappear before it can move, attack or breed.
    public static boolean escaped(ServerLevel level, UUID id) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY && get(level).escaped.contains(id);
    }

    public static FarmInstance surfaceFarm(ServerLevel level, BlockPos pos) {
        var farm = FarmhouseInterior.farmAt(level, pos);
        if (farm == null || !farm.contains(pos) || FarmhouseInterior.contains(farm, pos)
                || com.stardew.craft.greenhouse.GreenhouseManager.isInGreenhouseInterior(level, pos)) return null;
        var buildings = BuildingWorldData.get(level.getServer());
        var id = buildings.occupying(level.dimension().location(), pos);
        if (id != null) {
            var home = buildings.find(id);
            if (LivestockHomes.accepts(home) && LivestockHomes.housingFamily(home) && LivestockHomes.bounds(home).contains(pos)) return null;
        }
        return farm;
    }

    /** Approximate location.characters insertion order at ten-minute boundaries. A villager
     * walking out of a shop joins behind slimes already in town, even with an older entity ID. */
    public static java.util.Collection<List<Entity>> outdoorCharacters(ServerLevel level) {
        var data = get(level);
        var order = data.arrivalOrder;
        order.keySet().removeIf(id -> !data.loaded.containsKey(id));
        for (var entry : data.loaded.entrySet()) {
            var id = entry.getKey();
            var actor = entry.getValue().get();
            String area = actor == null || !actor.isAlive() || level.getEntity(id) != actor
                    ? null : outdoorArea(level, actor.blockPosition());
            if (area == null) order.remove(id);
            else if (!area.equals(order.get(id))) {
                order.remove(id);
                order.put(id, area);
            }
        }
        var groups = new HashMap<String, List<Entity>>();
        order.forEach((id, area) -> groups.computeIfAbsent(area, key -> new java.util.ArrayList<>()).add(level.getEntity(id)));
        return groups.values();
    }

    private static String outdoorArea(ServerLevel level, BlockPos pos) {
        if (FarmhouseInterior.farmAt(level, pos) != null) {
            var farm = surfaceFarm(level, pos);
            return farm == null ? null : farm.getInstanceId().toString();
        }
        var location = com.stardew.craft.api.v1.world.StardewLocations.find(level, pos);
        if (location.isPresent()) return location.get().indoor() ? null : location.get().id().toString();
        return level.canSeeSky(pos) ? "outdoors" : null;
    }

    public static boolean crowdedOutside(ServerLevel level, GreenSlimeEntity slime) {
        var pos = slime.blockPosition();
        if (SlimeHutchRoom.at(level, pos) != null) return false;
        if (level.dimension() == ModDimensions.STARDEW_VALLEY && FarmhouseInterior.farmAt(level, pos) != null) {
            if (surfaceFarm(level, pos) == null) return false;
        } else {
            var location = com.stardew.craft.api.v1.world.StardewLocations.find(level, pos);
            if (location.isPresent() ? location.get().indoor() : !level.canSeeSky(pos)) return false;
        }
        // Utility.getNumberOfCharactersInRadius tests origins in [x-1,x+2) × [z-1,z+2).
        double x = slime.getX(), z = slime.getZ();
        var area = new net.minecraft.world.phys.AABB(x - 1, slime.getY() - 2, z - 1,
                x + 2, slime.getY() + 2, z + 2);
        return level.getEntities((Entity) null, area, other -> character(other) && other.isAlive()
                && other.getX() >= x - 1 && other.getX() < x + 2
                && other.getZ() >= z - 1 && other.getZ() < z + 2).size() > 4;
    }

    private void observe(ServerLevel level, Entity entity) {
        var id = entity.getUUID();
        if (escaped.contains(id)) return;
        var farm = surfaceFarm(level, entity.blockPosition());
        if (farm == null) {
            if (residents.remove(id) != null) setDirty();
        } else {
            var entry = new Resident(farm.getInstanceId(), entity instanceof GreenSlimeEntity);
            if (!entry.equals(residents.put(id, entry))) setDirty();
        }
    }

    @SubscribeEvent public static void joined(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || !character(event.getEntity())) return;
        // Join may run while a chunk is being read. Defer lookups to the server tick.
        get(level).loaded.put(event.getEntity().getUUID(), new WeakReference<>(event.getEntity()));
    }

    @SubscribeEvent public static void left(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ModDimensions.STARDEW_VALLEY
                || !character(event.getEntity())) return;
        var data = get(level);
        var entity = event.getEntity();
        var id = entity.getUUID();
        // Tracking ends before chunk serialization. MinecraftForge reports a null reason
        // at that point even though the resident will return with the chunk.
        data.arrivalOrder.remove(id);
        var reason = entity.getRemovalReason();
        // Visibility can return before serialization without another join event.
        if (reason != null) data.loaded.remove(id);
        if (reason == null || reason == Entity.RemovalReason.UNLOADED_TO_CHUNK
                || reason == Entity.RemovalReason.UNLOADED_WITH_PLAYER) {
            data.observe(level, entity);
        } else {
            if (data.residents.remove(id) != null) data.setDirty();
            if (data.escaped.remove(id)) data.setDirty();
        }
    }

    static void tick(ServerLevel level, int today, Set<UUID> pendingHatches) {
        var data = get(level);
        for (var entry : List.copyOf(data.loaded.entrySet())) {
            var id = entry.getKey();
            var entity = entry.getValue().get();
            if (entity == null || entity.isRemoved()) {
                data.loaded.remove(id);
                continue;
            }
            if (level.getEntity(id) != entity) continue;
            if (data.escaped.contains(id)) entity.discard();
            else data.observe(level, entity);
        }
        var farms = FarmInstanceRegistry.get(level.getServer());
        for (var farm : farms.getAllFarms()) {
            UUID id = farm.getInstanceId();
            if (pendingHatches.contains(id)) continue;
            Integer previous = data.lastDay.get(id);
            if (previous != null) {
                if (previous >= today) continue;
                for (int day = previous; day < today; day++) data.rollEscapes(level, farm);
            }
            data.lastDay.put(id, today);
            data.setDirty();
        }
    }

    private void rollEscapes(ServerLevel level, FarmInstance farm) {
        var population = residents.entrySet().stream()
                .filter(entry -> entry.getValue().farm().equals(farm.getInstanceId())).toList();
        if (population.size() <= 5) return;
        int count = 0;
        for (var entry : population) {
            if (!entry.getValue().slime() || level.random.nextDouble() >= .035) continue;
            var id = entry.getKey();
            residents.remove(id);
            escaped.add(id);
            count++;
            if (level.getEntity(id) instanceof GreenSlimeEntity slime) slime.discard();
        }
        if (count == 0) return;
        var message = Component.translatable(count == 1 ? "stardewcraft.slime.escape.one" : "stardewcraft.slime.escape.many", count);
        for (var player : level.getServer().getPlayerList().getPlayers())
            if (farm.isFarmer(player.getUUID())) GlobalHudMessagePayload.sendTo(player, message);
    }

    @Override public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        var days = new CompoundTag();
        lastDay.forEach((id, day) -> days.putInt(id.toString(), day));
        tag.put("Days", days);
        var rows = new ListTag();
        residents.forEach((id, resident) -> {
            var row = new CompoundTag();
            row.putUUID("Id", id);
            row.putUUID("Farm", resident.farm());
            row.putBoolean("Slime", resident.slime());
            rows.add(row);
        });
        tag.put("Residents", rows);
        var gone = new ListTag();
        escaped.forEach(id -> gone.add(net.minecraft.nbt.NbtUtils.createUUID(id)));
        tag.put("Escaped", gone);
        return tag;
    }

    private static FarmSlimeRange load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new FarmSlimeRange();
        var days = tag.getCompound("Days");
        for (var id : days.getAllKeys()) data.lastDay.put(UUID.fromString(id), days.getInt(id));
        for (var value : tag.getList("Residents", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) value;
            data.residents.put(row.getUUID("Id"), new Resident(row.getUUID("Farm"), row.getBoolean("Slime")));
        }
        for (var value : tag.getList("Escaped", Tag.TAG_INT_ARRAY))
            data.escaped.add(net.minecraft.nbt.NbtUtils.loadUUID(value));
        return data;
    }
}
