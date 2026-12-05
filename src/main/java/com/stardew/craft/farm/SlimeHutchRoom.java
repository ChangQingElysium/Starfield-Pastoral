package com.stardew.craft.farm;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.building.HutchBasinBlock;
import com.stardew.craft.block.utility.SprinklerBlock;
import com.stardew.craft.block.utility.SlimeIncubatorBlock;
import com.stardew.craft.building.runtime.BuildingBounds;
import com.stardew.craft.building.runtime.BuildingProtection;
import com.stardew.craft.building.runtime.BuildingRecord;
import com.stardew.craft.building.runtime.BuildingRemovalChecks;
import com.stardew.craft.floor.SurfaceFloorData;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.building.runtime.PrefabDefinitions;
import com.stardew.craft.interior.door.TownDoorDefinitions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** The building owns a permanent room address. Only the outside threshold follows a move. */
public record SlimeHutchRoom(UUID id, int slot, BlockPos origin, int version, int lastDay, int matings) {
    public static final int CURRENT_VERSION = 3;
    // Paths layer lights in room coordinates, projected onto the ceiling to keep every floor tile usable.
    private static final List<BlockPos> LIGHTS = List.of(new BlockPos(5,6,2), new BlockPos(12,6,2),
            new BlockPos(16,6,3), new BlockPos(16,6,6), new BlockPos(8,6,5), new BlockPos(8,6,9));

    public boolean ready() { return version >= 2; }

    private static final ResourceLocation TEMPLATE = ResourceLocation.parse("stardewcraft:slime_hutch/interior");
    private static final BlockPos OUTSIDE = new BlockPos(8, 1, 9);

    public static BlockPos outside(BuildingRecord building) {
        return PrefabDefinitions.world(OUTSIDE, BlockPos.ZERO, building.anchor(), PrefabDefinitions.rotation(building.facing()));
    }

    private static BlockPos doorBacking(BuildingRecord building) {
        return outside(building).relative(building.facing().getOpposite());
    }

    public static boolean missingDoorBacking(ServerLevel level, BuildingRecord building) {
        var base = doorBacking(building);
        return level.isEmptyBlock(base) || level.isEmptyBlock(base.above());
    }

    /** Older shells left the two return cells empty. Preserve any player installation there. */
    public static boolean legacyDoorObstruction(ServerLevel level, BuildingRecord building, BlockPos pos) {
        if (!com.stardew.craft.building.runtime.UtilityBuildings.SLIME_HUTCH.equals(building.family())) return false;
        var base = doorBacking(building);
        if (!pos.equals(base) && !pos.equals(base.above())) return false;
        var state = level.getBlockState(pos);
        return !state.isAir() && !state.is(pos.equals(base) ? ModBlocks.VIOLET_COURSE.get() : ModBlocks.VIOLET_ASHLAR.get());
    }

    public List<com.stardew.craft.entity.monster.GreenSlimeEntity> residents(ServerLevel level) {
        var area = bounds();
        return level.getEntitiesOfClass(com.stardew.craft.entity.monster.GreenSlimeEntity.class,
                AABB.encapsulatingFullBlocks(area.min(), area.maxInclusive()), Entity::isAlive);
    }

    public static SlimeHutchRoom at(ServerLevel level, BlockPos pos) {
        return level.dimension() == com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                ? BuildingWorldData.get(level.getServer()).hutchAt(pos) : null;
    }

    /** GameLocation.onMonsterKilled checks the place of death, regardless of origin or generation. */
    public static boolean isHutchSlime(Entity target) {
        return target instanceof com.stardew.craft.entity.monster.GreenSlimeEntity
                && target.level() instanceof ServerLevel level && at(level, target.blockPosition()) != null;
    }

    public void produce(ServerLevel level) {
        int population = residents(level).size();
        int start = level.random.nextInt(4);
        int used = 0;
        for (int i = 0; i < 4 && used * 5 < population; i++) {
            var pos = origin.offset(16, 1, 3 + (start + i) % 4);
            var state = level.getBlockState(pos);
            if (state.is(ModBlocks.HUTCH_BASIN.get()) && state.getValue(HutchBasinBlock.FILLED)) {
                level.setBlock(pos, state.setValue(HutchBasinBlock.FILLED, false), Block.UPDATE_CLIENTS);
                used++;
            }
        }
        // The largest nozzle reaches three cells. Sprinklers return soil coordinates one below the basin.
        for (var pos : BlockPos.betweenClosed(origin.offset(13,1,1), origin.offset(16,1,8))) {
            var state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof SprinklerBlock sprinkler)) continue;
            for (var soil : SprinklerBlock.getWateredPositions(pos, sprinkler.getTier(), state.getValue(SprinklerBlock.PRESSURE_NOZZLE))) {
                var target = soil.above();
                var basin = level.getBlockState(target);
                if (bounds().contains(target) && basin.is(ModBlocks.HUTCH_BASIN.get()))
                    level.setBlock(target, basin.setValue(HutchBasinBlock.FILLED, true), Block.UPDATE_CLIENTS);
            }
        }
        var floors = SurfaceFloorData.get(level);
        for (int ball = 0; ball < Math.min(population / 5, used); ball++) {
            // DayUpdate draws a replacement after the final failed attempt, but cannot use it.
            for (int remaining = 50; remaining >= 0; remaining--) {
                var pos = origin.offset(level.random.nextInt(18), 1, level.random.nextInt(14) - 3);
                if (remaining == 0) break;
                if (fixed(pos) || !level.isEmptyBlock(pos) || floors.at(pos) != null || floors.at(pos.below()) != null) continue;
                // Loose debris is absent from GameLocation.IsTileOccupiedBy. Lift drops onto the new ball.
                if (!level.getEntities((Entity) null, new AABB(pos),
                        e -> e.isAlive() && !(e instanceof net.minecraft.world.entity.item.ItemEntity)).isEmpty()) continue;
                var previous = level.getBlockState(pos);
                var state = ModBlocks.HUTCH_SLIME_BALL.get().defaultBlockState();
                if (level.setBlockAndUpdate(pos, state)) {
                    Block.pushEntitiesUp(previous, state, level, pos);
                    break;
                }
            }
        }
    }

    public BlockPos door() { return origin.offset(8, 1, 10); }

    private static BuildingBounds bounds(BlockPos start) {
        return new BuildingBounds(start, start.offset(18, 7, 12));
    }

    public BuildingBounds bounds() { return bounds(origin); }

    // Reserve the passage, including the air at the portal. The main hall is freely furnishable.
    public boolean fixed(BlockPos pos) {
        var local = pos.subtract(origin);
        int x = local.getX(), y = local.getY(), z = local.getZ();
        if (x < 1 || x > 16 || z < 1 || z > 8 || y < 1 || y > 5) return true;
        return x == 16 && y == 1 && (z == 1 || z == 8 || z >= 3 && z <= 6);
    }

    public static final int CAPACITY = 20;
    public record Overview(int population, int watered, int balls, boolean clearForRemoval) {}

    // The room lives away from the exterior. Wait for entity loading before reporting zero.
    public Overview overview(ServerLevel level) {
        if (!ready() || !occupantsLoaded(level)) return null;
        int watered = 0;
        for (int i = 0; i < 4; i++) {
            var state = level.getBlockState(origin.offset(16, 1, 3 + i));
            if (state.is(ModBlocks.HUTCH_BASIN.get()) && state.getValue(HutchBasinBlock.FILLED)) watered++;
        }
        int balls = 0;
        var area = bounds();
        for (var pos : BlockPos.betweenClosed(area.min(), area.maxInclusive())) {
            if (level.getBlockState(pos).is(ModBlocks.HUTCH_SLIME_BALL.get())) balls++;
        }
        int population = residents(level).size();
        return new Overview(population, watered, balls, population == 0 && balls == 0 && demolitionCells(level) != null);
    }

    public boolean occupantsLoaded(ServerLevel level) {
        return SlimeIncubation.loaded(level, bounds().min(), bounds().maxInclusive());
    }

    private static final String LOGOUT_ROOM = "StardewCraftHutchLogout";

    // PlayerList fires logout immediately before saving the player. Coordinates alone
    // cannot distinguish the old room from another building allocated in its place.
    public static void rememberLogout(ServerPlayer player) {
        var persistent = player.getPersistentData();
        persistent.remove(LOGOUT_ROOM);
        var room = at(player.serverLevel(), player.blockPosition());
        if (room == null) return;
        var building = BuildingWorldData.get(player.server).find(room.id());
        if (building == null) return;
        var saved = new net.minecraft.nbt.CompoundTag();
        saved.putUUID("Building", room.id());
        saved.putUUID("Farm", building.farmId());
        saved.putLong("Origin", room.origin().asLong());
        persistent.put(LOGOUT_ROOM, saved);
    }

    public static void recoverRemovedRoom(ServerPlayer player) {
        var persistent = player.getPersistentData();
        if (!persistent.contains(LOGOUT_ROOM)) return;
        var saved = persistent.getCompound(LOGOUT_ROOM);
        persistent.remove(LOGOUT_ROOM);
        if (player.level().dimension() != com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                || !saved.hasUUID("Building") || !saved.hasUUID("Farm")
                || !bounds(BlockPos.of(saved.getLong("Origin"))).contains(player.blockPosition())) return;
        var farms = FarmInstanceRegistry.get(player.server);
        var host = farms.getFarmByInstanceId(saved.getUUID("Farm"));
        var room = at(player.serverLevel(), player.blockPosition());
        boolean welcome = host != null && FarmPermissionManager.get().canVisit(host.getOwnerUUID(), player.getUUID());
        if (welcome && room != null && room.id().equals(saved.getUUID("Building"))) return;
        var farm = farms.getFarmForPlayer(player.getUUID());
        if (farm == null && welcome) farm = host;
        var safe = farm == null ? player.serverLevel().getSharedSpawnPos() : farm.getSpawnPoint();
        com.stardew.craft.warp.ModTeleport.to(player, player.serverLevel(), safe);
    }

    /** Include the protected shell in the existing removal journal only after the hall is empty. */
    public List<BlockPos> demolitionCells(ServerLevel level) {
        if (!ready()) return null;
        var area = bounds();
        var floors = SurfaceFloorData.get(level);
        var cells = new ArrayList<BlockPos>();
        for (var pos : BlockPos.betweenClosed(area.min(), area.maxInclusive())) {
            if (floors.at(pos) != null) return null;
            if (level.isEmptyBlock(pos)) continue;
            if (!fixed(pos)) return null;
            var entity = level.getBlockEntity(pos);
            if (entity != null && BuildingRemovalChecks.containsItems(entity.saveWithoutMetadata(level.registryAccess())))
                return null;
            cells.add(pos.immutable());
        }
        var box = AABB.encapsulatingFullBlocks(area.min(), area.maxInclusive());
        if (!level.getEntities((Entity) null, box, Entity::isAlive).isEmpty()) return null;
        return cells;
    }

    public int refinish(ServerPlayer player, BlockPos target, String style) {
        var level = player.serverLevel();
        var farm = FarmhouseInterior.farmAt(level, target);
        if (!ready() || farm == null || !farm.isFarmer(player.getUUID()) || target.getY() != origin.getY()
                || !level.getBlockState(target).is(ModBlocks.FLOORING_BLOCK.get())) return 0;
        int changed = 0;
        for (var pos : BlockPos.betweenClosed(origin, origin.offset(17, 0, 9))) {
            if (!level.getBlockState(pos).is(ModBlocks.FLOORING_BLOCK.get())) continue;
            // The template stores the map-relative quadrant in each block entity.
            if (level.getBlockEntity(pos) instanceof com.stardew.craft.blockentity.DecorBlockEntity decor
                    && !style.equals(decor.getStyleId())) {
                decor.setStyleId(style);
                changed++;
            }
        }
        return changed;
    }

    public static void onConstructionFinished(ServerLevel level, BuildingRecord building) {
        recordCompletion(level, building);
        var farm = FarmInstanceRegistry.get(level.getServer()).getFarmByInstanceId(building.farmId());
        if (farm != null) announceCompletion(level, farm);
    }

    static void announceCompletion(ServerLevel level, FarmInstance farm) {
        var topics = com.stardew.craft.npc.runtime.NpcDialogueEventData.get(level.getServer());
        String topic = "structureBuilt_Slime Hutch";
        topics.activate(farm.getOwnerUUID(), topic);
        for (var member : farm.getMembers()) topics.activate(member, topic);
    }

    public static void recordCompletion(ServerLevel level, BuildingRecord building) {
        var registry = FarmInstanceRegistry.get(level.getServer());
        var farm = registry.getFarmByInstanceId(building.farmId());
        if (farm == null) return;
        if (!farm.slimeHutchBuilt()) {
            farm.markSlimeHutchBuilt();
            registry.setDirty();
        }
        com.stardew.craft.player.PlayerDataManager.getPlayerData(farm.getOwnerUUID()).addMailFlag("slimeHutchBuilt");
    }

    public static boolean prepare(ServerLevel level, BuildingWorldData data, BuildingRecord building) {
        var room = data.hutch(building.id());
        if (room != null && room.version() >= CURRENT_VERSION) return true;
        if (room == null) {
            var farm = FarmInstanceRegistry.get(level.getServer()).getFarmByInstanceId(building.farmId());
            if (farm == null) return false;
            var origin = allocate(level, data, building, farm.getSlotIndex());
            if (origin == null) return false;
            room = data.reserveHutch(building.id(), origin);
            level.getServer().overworld().getDataStorage().save();
        }
        var reserved = room;
        if (!reserved.ready()) BuildingProtection.transfer(() -> reserved.install(level));
        if (!reserved.placeStarter(level)) return false;
        // Never publish a room until the chunks (including the floor's block entities) are durable.
        level.getChunkSource().save(true);
        data.finishHutch(building.id());
        level.getServer().overworld().getDataStorage().save();
        return true;
    }

    private static BlockPos allocate(ServerLevel level, BuildingWorldData data, BuildingRecord building, int farmSlot) {
        var base = outside(building).offset(-8, 0, -10);
        for (int radius = 0; radius <= FarmInstanceAllocator.FARM_SLOT_SIZE / 16; radius++) {
            for (int x = -radius; x <= radius; x++) for (int z = -radius; z <= radius; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
                for (int floor : new int[]{-24, -48}) {
                    var start = base.offset(16*x, 0, 16*z).atY(floor);
                    var area = bounds(start);
                    var buffer = new BuildingBounds(area.min().offset(-2,-1,-2), area.maxExclusive().offset(2,1,2));
                    if (FarmInstanceAllocator.getSlotIndexAt(buffer.min()) == farmSlot
                            && FarmInstanceAllocator.getSlotIndexAt(buffer.maxInclusive()) == farmSlot
                            && data.conflicting(building.dimension(), buffer) == null && CabinRoom.empty(level, buffer))
                        return start;
                }
            }
        }
        return null;
    }

    private boolean placeStarter(ServerLevel level) {
        // Older rooms may already be furnished. Prefer the original northwest tile, then a free pair.
        var state = ModBlocks.SLIME_INCUBATOR.get().defaultBlockState();
        for (var pos : BlockPos.betweenClosed(origin.offset(1,1,1), origin.offset(16,1,8))) {
            if (fixed(pos)) continue;
            var lower = level.getBlockState(pos);
            if (!lower.isAir() && !(lower.is(state.getBlock()) && lower.getValue(SlimeIncubatorBlock.PART) == SlimeIncubatorBlock.Part.MAIN)) continue;
            var upper = level.getBlockState(pos.above());
            if (!upper.isAir() && !upper.is(state.getBlock())) continue;
            if (lower.isAir()) level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            var base = level.getBlockState(pos);
            if (!base.is(state.getBlock())) return false;
            if (upper.isAir()) level.setBlock(pos.above(), base.setValue(SlimeIncubatorBlock.PART, SlimeIncubatorBlock.Part.EXTENSION), Block.UPDATE_ALL);
            return level.getBlockState(pos.above()).is(state.getBlock());
        }
        return false;
    }

    private void install(ServerLevel level) {
        if (version == 0) installShell(level);
        for (var local : LIGHTS) {
            var pos = origin.offset(local);
            var state = level.getBlockState(pos);
            if (state.is(ModBlocks.VIOLET_COURSE.get()))
                level.setBlock(pos, state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, true), Block.UPDATE_CLIENTS);
        }
    }

    private void installShell(ServerLevel level) {
        var template = level.getStructureManager().get(TEMPLATE).orElseThrow();
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        var settings = new StructurePlaceSettings().setKnownShape(true).setIgnoreEntities(true);
        if (!template.placeInWorld(level, origin, origin, settings, level.random, flags))
            throw new IllegalStateException("Could not place hutch interior " + id);
        var leaf = ModBlocks.HUTCH_DOOR_LARGE.get().defaultBlockState().setValue(DoorBlock.FACING, Direction.NORTH);
        level.setBlock(door(), leaf, flags);
        level.setBlock(door().above(), leaf.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), flags);
        // A solid return behind the crossing plane keeps jumping players inside the four-high arch.
        for (int height = 0; height <= 4; height++)
            level.setBlock(door().south().above(height), ModBlocks.VIOLET_ASHLAR.get().defaultBlockState(), flags);
    }

    public static List<TownDoorDefinitions.Definition> nearby(ServerPlayer player) {
        var farm = FarmhouseInterior.farmAt(player.serverLevel(), player.blockPosition());
        if (farm == null) return List.of();
        var data = BuildingWorldData.get(player.server);
        var doors = new ArrayList<TownDoorDefinitions.Definition>();
        for (var room : data.hutches(farm.getInstanceId())) {
            var building = data.find(room.id());
            if (!room.ready() || !CabinRoom.doorAvailable(data, building)) continue;
            var outer = outside(building);
            if (outer.closerToCenterThan(player.position(), 32) || room.door().closerToCenterThan(player.position(), 32))
                doors.add(TownDoorDefinitions.hutch(room.slot(), outer, room.door(), building.facing()));
        }
        return doors;
    }

    public static boolean canEnter(ServerPlayer player, BlockPos outside) {
        var farm = FarmhouseInterior.farmAt(player.serverLevel(), outside);
        if (farm == null || !(farm.isFarmer(player.getUUID())
                || FarmPermissionManager.get().canVisit(farm.getOwnerUUID(), player.getUUID()))) return false;
        var data = BuildingWorldData.get(player.server);
        for (var room : data.hutches(farm.getInstanceId())) {
            var building = data.find(room.id());
            if (room.ready() && CabinRoom.doorAvailable(data, building) && outside(building).equals(outside)) return true;
        }
        return false;
    }
}
