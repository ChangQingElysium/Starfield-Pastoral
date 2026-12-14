package com.stardew.craft.gingerisland;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/** Permanent spatial reservations. Deleting or transferring a farm never gives a new owner its blocks. */
public final class IslandInstanceSlots extends SavedData {
    public static final ResourceKey<Level> DIMENSION=ResourceKey.create(Registries.DIMENSION,
            new ResourceLocation("stardewcraft","ginger_island"));
    static final int SPACING=4096, COLUMNS=1024;
    private static final int MAX_ROWS=7000;
    private final Map<Integer,UUID> sites=new HashMap<>();
    private int next;
    private final Map<UUID,Integer> indices=new HashMap<>();

    public static IslandInstanceSlots get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(IslandInstanceSlots::new,IslandInstanceSlots::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(IslandInstanceSlots::new,IslandInstanceSlots::load)),"stardewcraft_island_sites");
    }
    static BlockPos offset(int slot) { return new BlockPos(slot%COLUMNS*SPACING,0,slot/COLUMNS*SPACING); }
    static int index(BlockPos at) {
        int x=Math.floorDiv(at.getX()+SPACING/2,SPACING);
        int z=Math.floorDiv(at.getZ()-1792+SPACING/2,SPACING);
        return x>=0 && x<COLUMNS && z>=0 && z<MAX_ROWS ? z*COLUMNS+x : -1;
    }
    /** Offset from the authored island coordinate system to this location in the visited dimension. */
    public static BlockPos translation(Level level, BlockPos at) {
        if (level.dimension() != DIMENSION) return BlockPos.ZERO;
        int site = index(at);
        return site < 0 ? BlockPos.ZERO : offset(site);
    }

    /** Stardew's unique game ID belongs to the farm whose dungeon is being generated. */
    static long generationSeed(net.minecraft.server.level.ServerLevel level, BlockPos at) {
        if (level.dimension() != DIMENSION) return level.getSeed();
        var id = get(level.getServer()).owner(at).orElse(null);
        if (id == null) return level.getSeed();
        return level.getSeed() ^ id.getMostSignificantBits() ^ Long.rotateLeft(id.getLeastSignificantBits(), 17);
    }

    // An entire expanded caldera fits in the eastern ocean of each reserved site, beyond the surface view range.
    private static final BlockPos SUMMIT_OFFSET = new BlockPos(1024, 0, 1792);

    public static BlockPos summitOffset(BlockPos at) {
        return SUMMIT_OFFSET.offset(at.subtract(local(at)));
    }

    public static boolean summitTerrain(BlockPos at) {
        var p = at.subtract(summitOffset(at));
        return p.getX() >= -192 && p.getX() < 240 && p.getZ() >= -144 && p.getZ() < 288;
    }

    public static BlockPos local(BlockPos at) {
        int site=index(at);
        return site<0 ? at : at.subtract(offset(site));
    }
    public static boolean deniesModification(net.minecraft.server.level.ServerPlayer player, BlockPos at) {
        return player.level().dimension() == DIMENSION
                && get(player.server).owner(at).filter(id -> IslandContext.canModify(player, id)).isEmpty();
    }

    static void guardVisitor(net.minecraft.server.level.ServerPlayer player) {
        var level = player.serverLevel();
        var at = player.blockPosition();
        var registry = com.stardew.craft.farm.FarmInstanceRegistry.get(player.server);
        var sites = get(player.server);
        var host = sites.owner(at).map(registry::getFarmByInstanceId).orElse(null);
        var key = host == null ? null : registry.getRegistryKey(host);
        if (key == null || !com.stardew.craft.farm.FarmPermissionManager.get().canVisit(key, player.getUUID())) {
            var mainland = player.server.getLevel(com.stardew.craft.core.ModDimensions.STARDEW_VALLEY);
            if (mainland != null) {
                player.stopRiding();
                player.stopFallFlying();
                com.stardew.craft.warp.ModTeleport.to(player, mainland, WillyDockRooms.OUTSIDE, 0, 0);
            }
            return;
        }
        var local = local(at);
        var delta = at.subtract(local);
        var feet = player.position().subtract(net.minecraft.world.phys.Vec3.atLowerCornerOf(delta));
        var walnuts = com.stardew.craft.mining.GoldenWalnutData.get(player.server, host.getInstanceId());
        boolean north = NorthTurtlePassage.open(walnuts, level.getGameTime());
        boolean west = IslandParrotWorks.WEST.completed(host);
        if (level.getGameTime() % 20 == 0 && local.closerThan(new BlockPos(145,60,1874), 40))
            GourmandIslandRoom.updateMouth(level, delta, IslandParrotWorks.HOUSE.completed(host));
        BlockPos exit = null;
        var room = VolcanoFloorRooms.at(local);
        if (room != null || VolcanoPassages.inside(local, VolcanoPassages.ZERO)) {
            if (!north || !VolcanoPassages.canOccupyFloor(level, at, room)) exit = NorthTurtlePassage.SOUTH_EXIT;
        } else if (FieldOffice.indoors(local)) {
            // Same gates as the valley guard in VolcanoPassages.guardDestination.
            if (!north) exit = NorthTurtlePassage.SOUTH_EXIT;
        } else if (ProfessorCave.indoors(local)) {
            boolean dug = IslandParrotWorks.DIG_SITE.completed(host);
            if (!north || !dug || !ProfessorCave.open(host)) exit = north && dug ? ProfessorCave.ROCK.south(3) : NorthTurtlePassage.SOUTH_EXIT;
        } else if (!north && NorthTurtlePassage.obstructed(feet)) exit = NorthTurtlePassage.SOUTH_EXIT;
        else if (!west && WestTurtlePassage.lockedFootprint(feet)) exit = WestTurtlePassage.FEET.east(4);
        // A closed Qi walnut room copy, like the valley guard (the distance test keeps the region lookup local).
        else if (local.closerThan(QiWalnutRoom.INSIDE_DOOR, 48) && QiWalnutRoom.inRoom(level, at)
                && QiWalnutRoom.closedReason(level, at) != null)
            exit = west ? QiWalnutRoom.OUTSIDE_SAFE : NorthTurtlePassage.SOUTH_EXIT;
        else if (!IslandParrotWorks.RESORT.completed(host) && SoutheastBeachPassage.lockedFootprint(feet))
            exit = WillyDockLanding.FEET;
        else if (!IslandParrotWorks.DIG_SITE.completed(host) && NorthDigSiteBridge.locked(feet))
            exit = NorthDigSiteBridge.PERCH.south(2);
        else if (!IslandParrotWorks.HOUSE.completed(host) && (IslandFarmhouse.indoors(local) || GourmandIslandRoom.indoors(local)))
            exit = west ? IslandParrotWorks.HOUSE.perch.south(2) : WestTurtlePassage.FEET.east(4);
        if (exit != null) {
            player.stopRiding();
            player.stopFallFlying();
        }
        com.stardew.craft.world.PlayerAreaEvictionService.enforce(player, "ginger_site_" + host.getInstanceId(), exit != null,
                net.minecraft.world.phys.Vec3.atBottomCenterOf(delta.offset(exit == null ? WillyDockLanding.FEET : exit)), null);
    }

    public Optional<UUID> owner(BlockPos at) {
        int site=index(at);
        return Optional.ofNullable(sites.get(site));
    }
    Optional<BlockPos> origin(UUID farm) { return Optional.ofNullable(indices.get(farm)).map(IslandInstanceSlots::offset); }
    Optional<BlockPos> proposedOrigin(UUID farm) {
        var current = origin(farm);
        if (current.isPresent()) return current;
        return next < COLUMNS * MAX_ROWS ? Optional.of(offset(next)) : Optional.empty();
    }

    boolean claim(UUID farm,BlockPos at) {
        int slot=index(at);
        if (slot<0) return false;
        var existing=indices.get(farm);
        if (existing!=null) return existing==slot;
        if (sites.containsKey(slot)) return false;
        assign(farm,slot);
        return true;
    }
    private void assign(UUID farm,int slot) {
        sites.put(slot,farm);
        indices.put(farm,slot);
        while (sites.containsKey(next)) next++;
        setDirty();
    }
    BlockPos reserve(UUID farm) {
        var existing=indices.get(farm);
        if (existing!=null) return offset(existing);
        if (next>=COLUMNS*MAX_ROWS) throw new IllegalStateException("Island dimension is full");
        int slot=next;
        assign(farm,slot);
        return offset(slot);
    }
    @Override public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider lookup = com.stardew.craft.port.PortRegistries.lookup();
        var list=new ListTag();
        sites.forEach((slot,id) -> {
            var entry=new CompoundTag();
            entry.putInt("Slot",slot);
            entry.putUUID("Farm",id);
            list.add(entry);
        });
        tag.put("Sites",list);
        return tag;
    }
    static IslandInstanceSlots load(CompoundTag tag, HolderLookup.Provider lookup) {
        var record=new IslandInstanceSlots();
        for (var raw:tag.getList("Sites",Tag.TAG_COMPOUND)) {
            var entry=(CompoundTag)raw;
            int slot=entry.getInt("Slot");
            var farm=entry.getUUID("Farm");
            if (slot<0 || slot>=COLUMNS*MAX_ROWS || record.sites.containsKey(slot) || record.indices.containsKey(farm))
                throw new IllegalStateException("Invalid island reservation");
            record.assign(farm,slot);
        }
        record.setDirty(false);
        return record;
    }
}
