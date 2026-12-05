package com.stardew.craft.horse;

import com.stardew.craft.animal.model.AnimalNameRules;
import com.stardew.craft.building.runtime.*;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Variant;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.portal.PortalInfo;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.EntityTickEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Each prefab stable owns one persistent horse. Its entity UUID is also its building UUID. */
@EventBusSubscriber(modid = "stardewcraft")
public final class StableHorses extends SavedData {
    private static final String MARK = "stardewcraft.stable_horse";
    // Vanilla POST_TELEPORT expires after five ticks, before the first 20-tick
    // home check or the end of a flute call. Never pin a distant farm permanently.
    private static final TicketType<UUID> RETURN = TicketType.create("stardewcraft:stable_return", UUID::compareTo, 60);
    private record Entry(UUID owner, ResourceKey<Level> dimension, ChunkPos chunk, int lastHomeDay, String name, String ownerName, boolean released) {}
    private final Map<UUID, Entry> horses = new HashMap<>();
    // The source entity may still be loading when a move is replayed. Keep the
    // original stall until we can tell whether the horse was parked there.
    private final Map<UUID, BuildingBounds> movedFrom = new HashMap<>();
    private final Map<UUID, Integer> nextWake = new HashMap<>();

    private final Map<UUID, Integer> wakingUntil = new HashMap<>();

    public static boolean isStableHorse(Horse horse) {
        return horse.getTags().contains(MARK);
    }

    public static StableHorses get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(StableHorses::new, StableHorses::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(StableHorses::new, StableHorses::load)), "stardew_stable_horses");
    }

    public void describe(MinecraftServer server, UUID building, CompoundTag tag) {
        var entry = horses.get(building);
        if (entry == null) return;
        tag.putString("HorseName",entry.name());
        if (entry.owner() == null) return;
        tag.putString("HorseOwner",entry.ownerName());
        var online = server.getPlayerList().getPlayer(entry.owner());
        if (online != null) tag.putString("HorseOwner",online.getGameProfile().getName());
        else if (server.getProfileCache() != null) server.getProfileCache().get(entry.owner())
                .ifPresent(profile -> tag.putString("HorseOwner",profile.getName()));
    }

    private static String horseName(Horse horse) {
        return horse.hasCustomName() ? horse.getCustomName().getString() : "";
    }

    public void addFarmNames(BuildingWorldData buildings, UUID farm, java.util.Set<String> names) {
        horses.forEach((stable,entry) -> {
            var building = buildings.find(stable);
            if (building != null && farm.equals(building.farmId()) && !entry.name().isEmpty())
                names.add(entry.name());
        });
    }

    public UUID ownedBy(UUID player) {
        for (var e : horses.entrySet()) if (player.equals(e.getValue().owner)) return e.getKey();
        return null;
    }

    public Horse find(MinecraftServer server, UUID id) {
        var e = horses.get(id);
        if (e == null) return null;
        var level = server.getLevel(e.dimension);
        return level != null && level.getEntity(id) instanceof Horse horse && horse.getTags().contains(MARK) ? horse : null;
    }

    /** Keep a slow disk read alive until the horse is accessible, with a hard deadline. */
    public void requestSource(MinecraftServer server, UUID id) {
        var e = horses.get(id);
        if (e == null || find(server, id) != null) return;
        var level = server.getLevel(e.dimension);
        if (level == null) return;
        if (wakingUntil.putIfAbsent(id, server.getTickCount() + 400) != null) return;
        level.getChunkSource().addRegionTicket(RETURN, e.chunk, 2, id);
    }

    public void retryLoads(MinecraftServer server) {
        if (wakingUntil.isEmpty()) return;
        var buildings = BuildingWorldData.peek(server);
        for (var id : java.util.List.copyOf(wakingUntil.keySet())) {
            var e = horses.get(id);
            if (e == null || server.getTickCount() >= wakingUntil.get(id)) {
                wakingUntil.remove(id);
                // Do not pin a missing entity's chunk. Explicit calls can retry immediately.
                if (e != null) nextWake.put(id, server.getTickCount() + 1200);
                continue;
            }
            var level = server.getLevel(e.dimension);
            if (level == null) continue;
            var horse = find(server, id);
            if (horse == null) {
                level.getChunkSource().addRegionTicket(RETURN, e.chunk, 2, id);
                continue;
            }
            // A tracked entity can be accessible before its chunk starts ticking.
            wakingUntil.remove(id);
            if (buildings != null) checkHome(horse, level, buildings);
        }
    }

    static Vec3 home(BuildingRecord record) {
        var tier = PrefabDefinitions.get(record.family()).tier(1);
        var pos = PrefabDefinitions.world(tier.animalSpawn(), tier.anchor(), record.anchor(), PrefabDefinitions.rotation(record.facing()));
        return Vec3.atBottomCenterOf(pos);
    }

    public static void ensurePresent(ServerLevel level, BuildingRecord record) {
        if (!UtilityBuildings.STABLE.equals(record.family()) || record.phase() != BuildingRecord.Phase.READY) return;
        var data = get(level.getServer());
        var dest = home(record);
        if (!level.areEntitiesLoaded(new ChunkPos(BlockPos.containing(dest)).toLong())) return;
        var entry = data.horses.get(record.id());
        if (entry != null) {
            if (!data.due(record.id(), entry)) return;
            var horse = data.find(level.getServer(), record.id());
            if (horse != null) data.returnHome(horse, level, record);
            else if (data.canWake(level.getServer(), record.id())) data.requestSource(level.getServer(), record.id());
            return;
        }
        if (level.getEntity(record.id()) instanceof Horse horse && horse.getTags().contains(MARK)) {
            data.observe(level, horse);
            return;
        }
        var horse = EntityType.HORSE.create(level);
        if (horse == null) return;
        horse.setUUID(record.id());
        horse.addTag(MARK);
        horse.setVariant(Variant.CHESTNUT);
        horse.setTamed(true);
        horse.setInvulnerable(true);
        horse.setPersistenceRequired();
        horse.equipSaddle(null);
        horse.moveTo(dest.x, dest.y, dest.z, record.facing().toYRot(), 0);
        if (clearStall(level, horse, dest) && level.addFreshEntity(horse)) data.observe(level, horse);
    }

    public static void remove(ServerLevel level, BuildingRecord record) {
        if (!UtilityBuildings.STABLE.equals(record.family())) return;
        get(level.getServer()).forget(level.getServer(), record.id());
    }

    private void forget(MinecraftServer server, UUID id) {
        var horse = find(server, id);
        movedFrom.remove(id);
        nextWake.remove(id);
        wakingUntil.remove(id);
        if (horses.remove(id) != null) setDirty();
        if (horse != null) horse.discard();
    }

    // Reconcile after building recovery and membership changes, including old saves
    // where an unloaded horse still occupies a former farmer's only ownership slot.
    public void reconcile(MinecraftServer server, BuildingWorldData buildings) {
        var farms = FarmInstanceRegistry.get(server);
        for (var id : java.util.List.copyOf(horses.keySet())) {
            var home = buildings.find(id);
            if (home == null || !UtilityBuildings.STABLE.equals(home.family())) {
                forget(server, id);
                continue;
            }
            var e = horses.get(id);
            if (e.owner == null) continue;
            var farm = farms.getFarmByInstanceId(home.farmId());
            if (farm == null || farm.isFarmer(e.owner)) continue;
            horses.put(id, new Entry(null, e.dimension, e.chunk, e.lastHomeDay, e.name, "", true));
            setDirty();
            var horse = find(server, id);
            if (horse != null) horse.setOwnerUUID(null);
        }
    }

    private void observe(ServerLevel level, Horse horse) {
        var prior = horses.get(horse.getUUID());
        // An unloaded entity can still carry the old owner after membership changed.
        boolean released = prior != null && prior.released;
        if (released && horse.getOwnerUUID() != null) horse.setOwnerUUID(null);
        if (prior != null && prior.dimension == level.dimension() && prior.chunk.equals(horse.chunkPosition())
                && java.util.Objects.equals(prior.owner, horse.getOwnerUUID()) && prior.name.equals(horseName(horse))) return;
        horses.put(horse.getUUID(), new Entry(horse.getOwnerUUID(), level.dimension(), horse.chunkPosition(),
                prior == null ? StardewTimeManager.get().getAbsoluteDay() : prior.lastHomeDay, horseName(horse),
                prior == null ? "" : prior.ownerName(), released));
        setDirty();
    }

    public static Horse warp(Horse horse, ServerLevel target, Vec3 dest) {
        if (horse.level() == target) {
            horse.teleportTo(dest.x, dest.y, dest.z);
        } else {
            var moved = horse.changeDimension(target, new net.minecraftforge.common.util.ITeleporter() {
                @Override public PortalInfo getPortalInfo(net.minecraft.world.entity.Entity entity, ServerLevel destination,
                        java.util.function.Function<ServerLevel, PortalInfo> unused) {
                    return new PortalInfo(dest, Vec3.ZERO, entity.getYRot(), 0);
                }
                @Override public net.minecraft.world.entity.Entity placeEntity(net.minecraft.world.entity.Entity entity, ServerLevel current,
                        ServerLevel destination, float rotation, java.util.function.Function<Boolean, net.minecraft.world.entity.Entity> reposition) {
                    return reposition.apply(false);
                }
            });
            if (!(moved instanceof Horse replacement)) return null;
            horse = replacement;
        }
        horse.getNavigation().stop();
        horse.setDeltaMovement(Vec3.ZERO);
        horse.fallDistance = 0;
        var data = get(target.getServer());
        data.movedFrom.remove(horse.getUUID());
        data.nextWake.remove(horse.getUUID());
        data.wakingUntil.remove(horse.getUUID());
        data.observe(target, horse);
        var previous = data.horses.get(horse.getUUID());
        data.horses.put(horse.getUUID(), new Entry(horse.getOwnerUUID(), target.dimension(),
                horse.chunkPosition(), StardewTimeManager.get().getAbsoluteDay(), horseName(horse), previous.ownerName(), previous.released));
        data.setDirty();
        return horse;
    }

    @SubscribeEvent public static void join(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof Horse horse && isStableHorse(horse)) {
            // Do not wait for entity ticks to retire an unloaded mount. An empty
            // valley can stay paused even after the chunk becomes accessible.
            // Only consult the already recovered registry inside the join callback.
            var buildings = BuildingWorldData.peek(level.getServer());
            if (event.loadedFromDisk() && buildings != null && buildings.find(horse.getUUID()) == null) {
                event.setCanceled(true);
                return;
            }
            var entry = get(level.getServer()).horses.get(horse.getUUID());
            if (entry != null && entry.released) horse.setOwnerUUID(null);
            StableHorseCare.sync(horse);
            // A parked mount waits where the rider left it. Preserve riding, looking
            // at players and swimming. Idle glances are part of the authored pose.
            horse.removeAllGoals(goal -> goal instanceof RandomStrollGoal || goal instanceof RandomLookAroundGoal
                    || goal instanceof TemptGoal || goal instanceof BreedGoal);
        }
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getEntity().getRemovalReason() == net.minecraft.world.entity.Entity.RemovalReason.CHANGED_DIMENSION) return;
        if (event.getEntity() instanceof Horse horse && horse.getTags().contains(MARK) && event.getLevel() instanceof ServerLevel level
                && get(level.getServer()).horses.containsKey(horse.getUUID())) get(level.getServer()).observe(level, horse);
    }

    @SubscribeEvent public static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Horse horse) || !horse.getTags().contains(MARK)
                || !(horse.level() instanceof ServerLevel level)) return;
        var server = level.getServer();
        var registry = BuildingWorldData.peek(server);
        if (registry == null) registry = BuildingWorldData.get(server);
        StableHorseCare.tick(horse);
        var data = get(server);
        data.observe(level, horse);
        if (data.wakingUntil.remove(horse.getUUID()) != null || horse.tickCount % 20 == 0
                || registry.find(horse.getUUID()) == null) data.checkHome(horse, level, registry);
    }

    private void checkHome(Horse horse, ServerLevel level, BuildingWorldData registry) {
        var server = level.getServer();
        var record = registry.find(horse.getUUID());
        if (record == null || !UtilityBuildings.STABLE.equals(record.family())) {
            horse.discard();
            forget(server, horse.getUUID());
            return;
        }
        if (horse.isVehicle() || registry.hiddenForMove(record.id()) || registry.transfer(record.id()) != null) return;
        if (!due(record.id(), horses.get(record.id()))) return;
        var target = server.getLevel(ResourceKey.create(Registries.DIMENSION, record.dimension()));
        if (target != null) returnHome(horse, target, record);
    }

    private boolean due(UUID id, Entry entry) {
        return movedFrom.containsKey(id) || entry.lastHomeDay != StardewTimeManager.get().getAbsoluteDay();
    }

    private boolean canWake(MinecraftServer server, UUID id) {
        int now = server.getTickCount();
        if (now < nextWake.getOrDefault(id, 0)) return false;
        nextWake.put(id, now + 200);
        return true;
    }

    public static boolean parked(ServerLevel level, BuildingRecord record, Horse horse) {
        return UtilityBuildings.STABLE.equals(record.family()) && isStableHorse(horse)
                && record.id().equals(horse.getUUID()) && horse.level() == level
                && record.claim().contains(horse.blockPosition());
    }

    public static void moved(ServerLevel level, BuildingRecord before, BuildingRecord after) {
        if (!UtilityBuildings.STABLE.equals(before.family())) return;
        var data = get(level.getServer());
        var horse = data.find(level.getServer(), before.id());
        if (horse == null && level.getEntity(before.id()) instanceof Horse existing && isStableHorse(existing)) {
            data.observe(level, existing);
            horse = existing;
        }
        if (!data.horses.containsKey(before.id())) return;
        data.movedFrom.putIfAbsent(before.id(), before.claim());
        data.setDirty();
        if (horse != null) data.returnHome(horse, level, after);
    }

    private void returnHome(Horse horse, ServerLevel target, BuildingRecord record) {
        var id = record.id();
        var source = movedFrom.remove(id);
        if (source != null) {
            // Once identified, retry even if the old floor disappears or the new
            // stall is temporarily occupied. An outing on the same day continues.
            if (!horse.isVehicle() && horse.level() == target && source.contains(horse.blockPosition())) {
                var e = horses.get(id);
                horses.put(id, new Entry(e.owner, e.dimension, e.chunk, Integer.MIN_VALUE, e.name, e.ownerName, e.released));
            }
            setDirty();
        }
        if (horse.isVehicle() || !horse.isAlive() || !due(id, horses.get(id))) return;
        var dest = home(record);
        var pos = BlockPos.containing(dest);
        var chunk = new ChunkPos(pos);
        if (!target.areEntitiesLoaded(chunk.toLong())) {
            if (canWake(target.getServer(), id))
                target.getChunkSource().addRegionTicket(RETURN, chunk, 2, id);
            return;
        }
        if (!clearStall(target, horse, dest)) return;
        var arrived = warp(horse, target, dest);
        if (arrived != null) {
            arrived.setYRot(record.facing().toYRot());
            arrived.setYBodyRot(arrived.getYRot());
            arrived.setYHeadRot(arrived.getYRot());
        }
    }

    private static boolean clearStall(ServerLevel level, Horse horse, Vec3 dest) {
        var box = horse.getBoundingBox().move(dest.subtract(horse.position()));
        return level.getWorldBorder().isWithinBounds(box) && level.noCollision(horse, box)
                && level.getBlockCollisions(null, box.move(0, -.0625, 0)).iterator().hasNext()
                && level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, box,
                        other -> other != horse && other.isAlive() && !other.isSpectator()).isEmpty();
    }

    private static boolean claimable(ServerPlayer player, Horse horse) {
        var entry = get(player.server).horses.get(horse.getUUID());
        return entry != null && entry.owner == null;
    }

    public static boolean mayName(ServerPlayer player, Horse horse) {
        if (!horse.getTags().contains(MARK) || !claimable(player, horse) || horse.isVehicle() || !horse.isAlive()
                || player.distanceToSqr(horse) > 36 || player.isPassenger() || player.isSpectator()) return false;
        var building = BuildingWorldData.get(player.server).find(horse.getUUID());
        if (building == null || building.phase() != BuildingRecord.Phase.READY) return false;
        var farm = FarmInstanceRegistry.get(player.server).getFarmByInstanceId(building.farmId());
        return farm != null && farm.isFarmer(player.getUUID()) && get(player.server).ownedBy(player.getUUID()) == null;
    }

    @SubscribeEvent public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Horse horse) || !isStableHorse(horse)) return;
        if (event.getEntity() instanceof ServerPlayer player) {
            if (claimable(player, horse)) {
                if (event.getHand() == InteractionHand.MAIN_HAND && mayName(player, horse))
                    PacketDistributor.sendToPlayer(player, new HorseNaming.Open(horse.getId()));
            } else if (!StableHorseCare.interact(player, horse, event.getHand())) return;
        } else if (horse.hasCustomName()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    public static void name(ServerPlayer player, int entity, String raw) {
        if (!(player.serverLevel().getEntity(entity) instanceof Horse horse) || !mayName(player, horse)) return;
        String name = AnimalNameRules.normalize(raw);
        if (!AnimalNameRules.isValidExplicitName(name) || name.codePoints().anyMatch(Character::isISOControl)) return;
        horse.setOwnerUUID(player.getUUID());
        horse.setCustomName(Component.literal(name));
        var data = get(player.server);
        data.horses.put(horse.getUUID(), new Entry(player.getUUID(),player.level().dimension(),
                horse.chunkPosition(),StardewTimeManager.get().getAbsoluteDay(),name,player.getGameProfile().getName(),false));
        data.setDirty();
    }

    @Override public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        var list = new ListTag();
        horses.forEach((id, e) -> {
            var row = new CompoundTag();
            row.putUUID("Stable", id);
            var from = movedFrom.get(id);
            if (from != null) {
                row.putLong("FromMin", from.min().asLong());
                row.putLong("FromMax", from.maxExclusive().asLong());
            }
            if (e.released) row.putBoolean("Released", true);
            if (e.owner != null) row.putUUID("Owner", e.owner);
            row.putString("Name",e.name());
            row.putString("OwnerName",e.ownerName());
            row.putString("Dimension", e.dimension.location().toString());
            row.putLong("Chunk", e.chunk.toLong()); row.putInt("HomeDay", e.lastHomeDay); list.add(row);
        });
        tag.put("Horses", list); return tag;
    }

    private static StableHorses load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new StableHorses();
        for (var value : tag.getList("Horses", Tag.TAG_COMPOUND)) {
            var row = (CompoundTag) value;
            if (row.hasUUID("Stable") && row.contains("FromMin") && row.contains("FromMax")) {
                var min = BlockPos.of(row.getLong("FromMin"));
                var max = BlockPos.of(row.getLong("FromMax"));
                if (min.getX() < max.getX() && min.getY() < max.getY() && min.getZ() < max.getZ())
                    data.movedFrom.put(row.getUUID("Stable"), new BuildingBounds(min, max));
            }
            var dimension = ResourceLocation.tryParse(row.getString("Dimension"));
            if (row.hasUUID("Stable") && dimension != null) data.horses.put(row.getUUID("Stable"), new Entry(
                    row.hasUUID("Owner") ? row.getUUID("Owner") : null, ResourceKey.create(Registries.DIMENSION, dimension),
                    new ChunkPos(row.getLong("Chunk")), row.getInt("HomeDay"), row.getString("Name"), row.getString("OwnerName"), row.getBoolean("Released")));
        }
        return data;
    }
}
