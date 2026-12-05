package com.stardew.craft.animal.runtime;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.agriculture.StardewAnimalFacilities;
import net.minecraft.nbt.CompoundTag;
import com.stardew.craft.building.runtime.*;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.player.*;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import com.stardew.craft.blockentity.IncubatorBlockEntity;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;
import java.util.*;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class LivestockService {
    private LivestockService() {}
    private static final Map<ServerPlayer, UUID> visiting = new WeakHashMap<>();

    @SubscribeEvent
    public static void onEnterResidence(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount < 40 || player.tickCount % 10 != 0) return;
        var level = player.serverLevel();
        var home = FarmFeed.home(level, player.blockPosition());
        if (player.isSpectator() || !LivestockHomes.accepts(home)
                || !LivestockHomes.bounds(home).contains(player.blockPosition())) {
            visiting.remove(player);
            return;
        }
        if (home.id().equals(visiting.put(player, home.id()))
                || player.containerMenu != player.inventoryMenu || !BuildingService.canManage(player, home)
                || LivestockHomes.suspended(BuildingWorldData.get(level.getServer()), home)) return;
        var machines = new ArrayList<IncubatorBlockEntity>();
        var bounds = LivestockHomes.bounds(home);
        for (int x = bounds.min().getX() >> 4; x <= bounds.maxInclusive().getX() >> 4; x++) {
            for (int z = bounds.min().getZ() >> 4; z <= bounds.maxInclusive().getZ() >> 4; z++) {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (var machine : chunk.getBlockEntities().values()) {
                    if (machine instanceof IncubatorBlockEntity incubator
                            && bounds.contains(machine.getBlockPos())) machines.add(incubator);
                }
            }
        }
        machines.sort(Comparator.comparingDouble((IncubatorBlockEntity machine) ->
                player.distanceToSqr(machine.getBlockPos().getCenter())).thenComparing(IncubatorBlockEntity::getBlockPos));
        for (var machine : machines) if (machine.offerHatch(player, home.id())) return;
    }

    public static ServerLevel level(MinecraftServer server, BuildingRecord home) {
        return server.getLevel(ResourceKey.create(Registries.DIMENSION, home.dimension()));
    }
    public static boolean hasHay(ServerLevel level, BlockPos pos, boolean consume) {
        var facility=com.stardew.craft.api.v1.agriculture.StardewAnimalFacilities.resolve(level,pos);int hay=facility.access().hay();
        if(hay<=0)return false;
        if(consume)facility.access().apply(facility.access().withHay(facility.access().snapshot(),hay-1));return true;
    }
    public static void recover(MinecraftServer server) {
        var data = LivestockWorldData.get(server);
        data.recoverPurchase(server);
        LivestockSales.recover(server, data);
        LivestockSettlement.recover(server, data, false);
        LegacyLivestockMigration.ensure(server);
    }
    public static void onNewDay(ServerLevel clockLevel) {
        LivestockMorning.run(clockLevel.getServer());
    }

    public static void onNewDay(ServerLevel clockLevel, int sleptAtMinutes) {
        var server = clockLevel.getServer();
        LivestockWorldData.get(server).recordBedtime(StardewTimeManager.get().getAbsoluteDay(), sleptAtMinutes);
        LivestockMorning.run(server);
    }

    /** NPC.marriageDuties visits every completed animal house, including empty houses and upgrades. */
    public static boolean feedForSpouse(MinecraftServer server, UUID farm, int day) {
        recover(server);
        var data = LivestockWorldData.get(server);
        var buildings = BuildingWorldData.get(server);
        var settlement = new LivestockSettlement(server, data);
        boolean visited = false;
        for (var home : buildings.all()) {
            if (data.pendingFarm(farm)) break;
            if (!home.farmId().equals(farm) || !LivestockHomes.accepts(home) || LivestockHomes.rules(home) == null
                    || LivestockHomes.suspended(buildings, home)) continue;
            var level = level(server, home);
            if (level == null) continue;
            visited = true;
            int stored = data.hay(farm);
            if (stored == 0 || data.spouseFedHome(home.id(), day)) continue;

            var bounds = LivestockHomes.bounds(home);
            LivestockHomes.load(level, bounds);
            int limit = Math.min(stored, LivestockHomes.capacity(level, home));
            var filled = new ArrayList<BlockPos>();
            var targets = new LinkedHashMap<BlockPos, CompoundTag>();
            var pos = new BlockPos.MutableBlockPos();
            // The source walks map columns first and counts only newly placed servings.
            for (int x = bounds.min().getX(); x <= bounds.maxInclusive().getX() && filled.size() < limit; x++) {
                for (int z = bounds.min().getZ(); z <= bounds.maxInclusive().getZ() && filled.size() < limit; z++) {
                    for (int y = bounds.min().getY(); y <= bounds.maxInclusive().getY() && filled.size() < limit; y++) {
                        pos.set(x, y, z);
                        var facility = StardewAnimalFacilities.resolve(level, pos);
                        var access = facility.access();
                        int units = access.units(StardewAnimalFacilities.Role.TROUGH) + access.units(StardewAnimalFacilities.Role.AUTOMATIC_TROUGH);
                        int hay = access.hay();
                        int amount = Math.min(units - hay, limit - filled.size());
                        if (amount <= 0) continue;
                        var spot = pos.immutable();
                        targets.put(spot, facility.plan(access.withHay(access.snapshot(), hay + amount)));
                        for (int serving = 0; serving < amount; serving++) filled.add(spot);
                    }
                }
            }
            if (filled.isEmpty()) continue;
            settlement.submit(new LivestockWorldData.Batch(home.id(), List.of(), List.of(),
                    List.of(), filled, farm, stored - filled.size(), day, targets), true);
        }
        return visited;
    }

    public static void pet(ServerPlayer player, net.minecraft.world.entity.PathfinderMob entity) {
        var server = player.serverLevel().getServer(); recover(server);
        var data = LivestockWorldData.get(server); var animal = data.find(entity.getUUID());
        var home = animal == null ? null : BuildingWorldData.get(server).find(animal.home());
        if (animal == null || !animal.livesIn(home) || LivestockHomes.suspended(BuildingWorldData.get(server), home) || !BuildingService.canManage(player, home)) { message(player, "permission"); return; }
        int time = StardewTimeManager.get().getCurrentTime();
        boolean moving = !com.stardew.craft.animal.rule.AnimalParityRules.shouldSleep(time) && entity.getDeltaMovement().horizontalDistanceSqr() > 1.0E-6;
        if (com.stardew.craft.animal.rule.AnimalParityRules.isTryingToSleep(time, moving)) { message(player, "sleeping"); return; }
        entity.getNavigation().stop(); entity.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        if (animal.care().petted()) {
            // FarmAnimal.pet leaves the player free to distribute hay without opening a menu.
            if (!player.getMainHandItem().is(com.stardew.craft.item.ModItems.HAY.get()))
                LivestockManagement.open(player, animal.id().toString());
            return;
        }
        if (animal.species().hasDefaultBehavior()) {
            data.put(animal.withCare(animal.settledDay(), animal.care().pet(animal.species(), animal.species().profession()!=null && PlayerStardewDataAPI.hasProfession(player, animal.species().profession()), false)));
            if (entity instanceof LivestockEntity livestock) livestock.reactToPet();
            var definition=animal.species().definition();
            if(definition!=null&&definition.soundEventId()!=null)net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.getOptional(definition.soundEventId()).ifPresent(sound->entity.playSound(sound,1,1));
            PlayerStardewDataAPI.addExperience(player, SkillType.FARMING, 5);
            player.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.HEART, entity.getX(), entity.getY() + .8, entity.getZ(), 3, .15, .1, .15, 0);
        }
        var care = data.find(animal.id()).care();
        com.stardew.craft.network.GlobalHudMessagePayload.sendTo(player, Component.translatable("livestock.stardewcraft.care", animal.name(), care.age(), care.friendship(), care.happiness()));
    }
    public static void message(ServerPlayer player, String key) { com.stardew.craft.network.GlobalHudMessagePayload.sendTo(player, Component.translatable("livestock.stardewcraft." + key)); }
    public static void retrySettlements(MinecraftServer server) {
        LivestockSettlement.recover(server, LivestockWorldData.get(server), true);
    }

    private record RepairNotice(UUID farm, Component message) {}
    private static final Map<ServerPlayer, RepairNotice> notices = new WeakHashMap<>();

    private static void notifyRepairs(MinecraftServer server) {
        var data = LivestockWorldData.get(server);
        if (data.pending() == null && notices.isEmpty()) return;
        var farms = FarmInstanceRegistry.get(server);
        var messages = new HashMap<UUID, Component>();
        for (var batch : data.batches()) {
            var hint = data.repairHint(batch.home());
            if (hint == null || batch.farm() == null) continue;
            var home = BuildingWorldData.get(server).find(batch.home());
            var name = home == null || !batch.farm().equals(home.farmId())
                    ? Component.literal(batch.home().toString()) : home.title();
            var message = Component.translatable("livestock.stardewcraft.settlement.wait", name);
            if (!hint.equals(Component.empty())) message.append(" ").append(hint);
            messages.put(batch.farm(), message);
        }
        for (var player : server.getPlayerList().getPlayers()) {
            var farm = farms.getFarmForPlayer(player.getUUID());
            var previous = notices.get(player);
            UUID id = farm == null ? null : farm.getInstanceId();
            var message = messages.get(id);
            if (message == null) {
                notices.remove(player);
                if (previous != null && previous.farm().equals(id))
                    player.sendSystemMessage(Component.translatable("livestock.stardewcraft.settlement.resumed"));
            } else {
                var notice = new RepairNotice(id, message);
                if (!notice.equals(previous)) player.sendSystemMessage(message);
                notices.put(player, notice);
            }
        }
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void restorePickups(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var data = LivestockWorldData.get(player.server);
        if (!data.pickups.recover(player, data, true)) message(player, "inventory_full");
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 100 != 0) return;
        var data = LivestockWorldData.get(event.getServer());
        data.pickups.tick(event.getServer(), data);
        retrySettlements(event.getServer());
        var clock = event.getServer().getLevel(ModDimensions.STARDEW_VALLEY);
        if (clock != null) onNewDay(clock);
        notifyRepairs(event.getServer());
        LivestockBirths.promptOnline(event.getServer());
        LivestockOutdoors.simulateUnloaded(event.getServer());
        project(event.getServer());
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { visiting.clear(); notices.clear(); LivestockShop.clear(); LivestockManagement.clear(); LivestockBirths.clear(); }
    /** Only a successful manager placement knows both footprints. Products belong to the
     * building where they were left, even after their producer moves or is sold. */
    public static void managerRestored(ServerLevel level, BuildingRecord before, BuildingRecord after) {
        if (before.anchor().equals(after.anchor()) && before.claim().equals(after.claim())) return;
        var data = LivestockWorldData.get(level.getServer());
        for (var animal : data.all()) {
            if (!animal.livesIn(before)) continue;
            var entity = level.getEntity(animal.id());
            if (entity != null) entity.discard();
            data.put(animal.rehome(after.id()));
        }
        for (var product : data.eggs()) {
            if (!product.home().equals(before.id()) || product.truffle()) continue;
            // A null position uses the home's landing spot, including for older saves.
            if (product.position() != null && !before.claim().contains(product.position())) continue;
            var entity = level.getEntity(product.id());
            if (entity != null) entity.discard();
            if (product.position() != null) data.product(product.at(null));
        }
    }

    public static void project(MinecraftServer server) {
        recover(server);
        var data = LivestockWorldData.get(server);
        var buildings = BuildingWorldData.get(server);
        for (var animal : data.all()) {
            if (data.newborn(animal.id()) || !animal.species().known()) continue;
            var home = buildings.find(animal.home());
            if (!animal.livesIn(home) || LivestockHomes.suspended(buildings, home)) continue;
            if (OstrichHousing.oldCoop(home, animal.species())) {
                var world = level(server, home);
                var projection = world == null ? null : world.getEntity(animal.id());
                if (projection != null) projection.discard();
                continue;
            }
            var level = level(server, home); var bounds = LivestockHomes.bounds(home);
            if (level == null || !level.hasChunksAt(bounds.min(), bounds.maxInclusive())) continue;
            if (animal.location() != null && !animal.location().homeAnchor().equals(home.anchor())) {
                // Older saves can still contain a stale anchor. Never advance care or infer
                // the old building footprint from the animal's current position.
                var oldProjection = level.getEntity(animal.id()); if (oldProjection != null) oldProjection.discard();
                animal = animal.rehome(home.id());
                data.put(animal);
            }
            var existing = level.getEntity(animal.id());
            if (existing instanceof net.minecraft.world.entity.PathfinderMob chicken) {
                if(LivestockProjection.matches(chicken,animal)){LivestockProjection.refresh(chicken,animal);continue;}
                chicken.discard();existing=null;
            }
            if (existing != null || LivestockProjection.alreadyPresent(level, animal.id())) continue;
            if (animal.location() != null && !level.hasChunkAt(animal.location().position())) continue;
            var spawn = animal.location() != null ? animal.location().position() : LivestockHomes.spawn(level, home, animal.species(), animal.baby());
            if (spawn != null && bounds.contains(spawn)
                    && (LivestockHomes.aboveFloor(home, bounds, spawn) || LivestockHomes.onEquipment(level, spawn)
                    || LivestockHomes.occupied(level, spawn, animal.species().dimensions(animal.baby())))) {
                spawn = LivestockHomes.spawn(level, home, animal.species(), animal.baby());
            }
            if (spawn == null) continue;
            if (animal.location() == null || !spawn.equals(animal.location().position())) {
                animal = animal.at(animal.location() != null ? animal.location().onFloor(spawn)
                        : new LivestockLocation(spawn, home.anchor(), false,
                        StardewTimeManager.get().getAbsoluteDay() * 144 + StardewTimeManager.get().getCurrentTime() / 10, false));
                data.put(animal);
            }
            var chicken = LivestockProjection.create(level,animal); if (chicken == null) continue;
            chicken.setUUID(animal.id()); chicken.moveTo(spawn.getX() + .5, spawn.getY(), spawn.getZ() + .5, 0, 0);
            LivestockProjection.refresh(chicken,animal); level.addFreshEntity(chicken);
        }
        LivestockFloor.project(server, buildings, data);
    }
    /** The new shell can cover a product even when its original cell was valid. */
    public static void refreshTransferredProducts(ServerLevel level, BuildingRecord home) {
        var data = LivestockWorldData.get(level.getServer());
        if (LivestockHomes.suspended(BuildingWorldData.get(level.getServer()), home)) return;
        var products = data.eggs().stream().filter(p -> p.home().equals(home.id())).toList();
        if (!products.isEmpty())
            LivestockFloor.projectHome(level, data, home, data.all().stream().filter(a -> a.livesIn(home)).toList(), products);
    }

    public static void hideHome(MinecraftServer server, BuildingRecord home) {
        var data = LivestockWorldData.get(server);
        for (var level : server.getAllLevels()) {
            for (var animal : data.all()) if (animal.livesIn(home)) { var entity = level.getEntity(animal.id()); if (entity != null) entity.discard(); }
            for (var egg : data.eggs()) if (egg.home().equals(home.id())) { var entity = level.getEntity(egg.id()); if (entity != null) entity.discard(); }
        }
    }
}
