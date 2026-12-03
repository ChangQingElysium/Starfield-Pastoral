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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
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
    private record Entry(UUID owner, ResourceKey<Level> dimension, ChunkPos chunk, int lastHomeDay, String name, String ownerName) {}
    private final Map<UUID, Entry> horses = new HashMap<>();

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

    /** A short-lived vanilla ticket wakes the saved source chunk when the flute is played. */
    public void requestSource(MinecraftServer server, UUID id) {
        var e = horses.get(id);
        if (e == null || find(server, id) != null) return;
        var level = server.getLevel(e.dimension);
        if (level != null) level.getChunkSource().addRegionTicket(net.minecraft.server.level.TicketType.POST_TELEPORT, e.chunk, 2, id.hashCode());
    }

    private static Vec3 home(BuildingRecord record) {
        var tier = PrefabDefinitions.get(record.family()).tier(1);
        var pos = PrefabDefinitions.world(tier.animalSpawn(), tier.anchor(), record.anchor(), PrefabDefinitions.rotation(record.facing()));
        return Vec3.atBottomCenterOf(pos);
    }

    public static void ensurePresent(ServerLevel level, BuildingRecord record) {
        if (!UtilityBuildings.STABLE.equals(record.family()) || record.phase() != BuildingRecord.Phase.READY) return;
        var data = get(level.getServer());
        if (data.horses.containsKey(record.id())) return;
        var dest = home(record);
        if (!level.areEntitiesLoaded(new ChunkPos(BlockPos.containing(dest)).toLong())) return;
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
        if (level.noCollision(horse, horse.getBoundingBox()) && level.addFreshEntity(horse)) data.observe(level, horse);
    }

    public static void remove(ServerLevel level, BuildingRecord record) {
        if (!UtilityBuildings.STABLE.equals(record.family())) return;
        var data = get(level.getServer());
        var horse = data.find(level.getServer(), record.id());
        if (data.horses.remove(record.id()) != null) data.setDirty();
        if (horse != null) horse.discard();
    }

    private void observe(ServerLevel level, Horse horse) {
        var prior = horses.get(horse.getUUID());
        var entry = new Entry(horse.getOwnerUUID(), level.dimension(), horse.chunkPosition(),
                prior == null ? StardewTimeManager.get().getAbsoluteDay() : prior.lastHomeDay, horseName(horse), prior == null ? "" : prior.ownerName());
        if (!entry.equals(prior)) {
            horses.put(horse.getUUID(), entry);
            setDirty();
        }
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
        var data = get(target.getServer());
        var previous = data.horses.get(horse.getUUID());
        data.horses.put(horse.getUUID(), new Entry(horse.getOwnerUUID(), target.dimension(),
                horse.chunkPosition(), StardewTimeManager.get().getAbsoluteDay(), horseName(horse), previous == null ? "" : previous.ownerName()));
        data.setDirty();
        return horse;
    }

    @SubscribeEvent public static void leave(EntityLeaveLevelEvent event) {
        if (event.getEntity() instanceof Horse horse && horse.getTags().contains(MARK) && event.getLevel() instanceof ServerLevel level
                && get(level.getServer()).horses.containsKey(horse.getUUID())) get(level.getServer()).observe(level, horse);
    }

    @SubscribeEvent public static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Horse horse) || !horse.getTags().contains(MARK)
                || !(horse.level() instanceof ServerLevel level)) return;
        var server = level.getServer();
        var registry = BuildingWorldData.get(server);
        var record = registry.find(horse.getUUID());
        var data = get(server);
        if (record == null) {
            horse.discard();
            data.horses.remove(horse.getUUID());
            data.setDirty();
            return;
        }
        data.observe(level, horse);
        if (horse.tickCount % 20 != 0 || horse.isVehicle() || registry.moveLift(record.id()) != null || registry.transfer(record.id()) != null) return;
        var entry = data.horses.get(record.id());
        int day = StardewTimeManager.get().getAbsoluteDay();
        if (entry.lastHomeDay == day) return;
        var target = server.getLevel(ResourceKey.create(Registries.DIMENSION, record.dimension()));
        if (target == null) return;
        var dest = home(record);
        var pos = BlockPos.containing(dest);
        if (!target.hasChunkAt(pos)) target.getChunkSource().addRegionTicket(net.minecraft.server.level.TicketType.POST_TELEPORT, new ChunkPos(pos), 2, record.id().hashCode());
        else if (target.noCollision(horse, horse.getBoundingBox().move(dest.subtract(horse.position())))) {
            warp(horse, target, dest);
        }
    }

    public static boolean mayName(ServerPlayer player, Horse horse) {
        if (!horse.getTags().contains(MARK) || horse.hasCustomName() || horse.isVehicle() || !horse.isAlive()
                || player.distanceToSqr(horse) > 36 || player.isPassenger() || player.isSpectator()) return false;
        var building = BuildingWorldData.get(player.server).find(horse.getUUID());
        if (building == null || building.phase() != BuildingRecord.Phase.READY) return false;
        var farm = FarmInstanceRegistry.get(player.server).getFarmByInstanceId(building.farmId());
        return farm != null && farm.isFarmer(player.getUUID()) && get(player.server).ownedBy(player.getUUID()) == null;
    }

    @SubscribeEvent public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Horse horse) || !horse.getTags().contains(MARK) || horse.hasCustomName()) return;
        if (event.getHand() == InteractionHand.MAIN_HAND && event.getEntity() instanceof ServerPlayer player && mayName(player, horse))
            PacketDistributor.sendToPlayer(player, new HorseNaming.Open(horse.getId()));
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
                horse.chunkPosition(),StardewTimeManager.get().getAbsoluteDay(),name,player.getGameProfile().getName()));
        data.setDirty();
    }

    @Override public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        var list = new ListTag();
        horses.forEach((id, e) -> {
            var row = new CompoundTag();
            row.putUUID("Stable", id);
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
            var dimension = ResourceLocation.tryParse(row.getString("Dimension"));
            if (row.hasUUID("Stable") && dimension != null) data.horses.put(row.getUUID("Stable"), new Entry(
                    row.hasUUID("Owner") ? row.getUUID("Owner") : null, ResourceKey.create(Registries.DIMENSION, dimension),
                    new ChunkPos(row.getLong("Chunk")), row.getInt("HomeDay"), row.getString("Name"), row.getString("OwnerName")));
        }
        return data;
    }
}
