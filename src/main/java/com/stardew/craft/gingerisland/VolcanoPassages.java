package com.stardew.craft.gingerisland;

import com.stardew.craft.network.payload.HudHintPayload;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.warp.ModTeleport;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import com.stardew.craft.interior.door.DoorConnection;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Walk-through warps for the builder-authored island, in its own source dimension. */
@EventBusSubscriber(modid = "stardewcraft")
public final class VolcanoPassages extends SavedData {
    public static final BlockPos ZERO = new BlockPos(144,-48,1744);
    static final BlockPos WEST = new BlockPos(138,62,1803);
    public static final BlockPos WORKSHOP_OFFSET = ZERO.offset(0,-156,0);
    private static final Map<ServerPlayer,Long> retry = new WeakHashMap<>();
    private static final java.util.Set<ServerPlayer> checkLandingOnJoin = java.util.Collections.newSetFromMap(new WeakHashMap<>());
    private boolean zero, west, bank, summit;
    private static final Map<ServerLevel, java.util.Set<BlockPos>> previousSites = new WeakHashMap<>();
    private boolean summitOccupied, legacySummit;
    private boolean northRockSpurs, southeastShore, northBank, stairMouths;
    private final VolcanoSpout spout = new VolcanoSpout();
    private int highLandmarkVersion;
    private boolean passageLit;
    private boolean oldHeadworksPending;
    private boolean raisedLanding, ridgeLanding;
    private int forgeTerraceVersion;
    private int rimVersion;
    public static final int SOUTH_PORTAL_ID = 100;
    private static final boolean LEGACY_SOUTH = Boolean.getBoolean("stardewcraft.legacyVolcanoEntrance");
    private static final BlockPos SOUTH_FACE = new BlockPos(174, 63, 1797);
    private int southFaceZ;
    private long retryMouthAt;
    private VolcanoEntranceInstallation installation;
    private long lastInstallTick = Long.MIN_VALUE;

    private final VolcanoEncounters entranceEncounters = new VolcanoEncounters();
    private final BlockPos offset;
    private final BlockPos zeroOrigin;
    private final VolcanoEntranceFord ford;
    final VolcanoFloorRooms floors;
    private long gateStart = -1, ninthGateStart = -1;

    public VolcanoPassages() { this(BlockPos.ZERO); }

    private VolcanoPassages(BlockPos offset) {
        this.offset = offset;
        zeroOrigin = ZERO.offset(offset);
        ford = new VolcanoEntranceFord(zeroOrigin);
        floors = new VolcanoFloorRooms(offset);
    }
    private VolcanoPassages(CompoundTag tag, HolderLookup.Provider lookup) {
        this(BlockPos.ZERO, tag, lookup);
    }

    private VolcanoPassages(BlockPos offset, CompoundTag tag, HolderLookup.Provider lookup) {
        this(offset);
        highLandmarkVersion = tag.contains("HighLandmarkVersion") ? tag.getInt("HighLandmarkVersion")
                : tag.getBoolean("HighLandmarks") ? 1 : 0;
        oldHeadworksPending = tag.getBoolean("OldHeadworksPending");
        raisedLanding = tag.getBoolean("RaisedLanding");
        ridgeLanding = tag.getBoolean("RidgeLanding");
        southFaceZ = tag.getInt("SouthFaceZ");
        floors.load(tag);
        ford.load(tag);
        entranceEncounters.load(tag.getCompound("EntranceEncounters"));
        southeastShore = tag.getBoolean("SoutheastShore");
        northBank = tag.getBoolean("NorthBank");
        stairMouths = tag.getBoolean("RecessedStairMouths");
        forgeTerraceVersion = tag.getInt("ForgeTerrace");
        rimVersion = tag.contains("RimVersion") ? tag.getInt("RimVersion") : tag.getBoolean("RimCrests") ? 1 : 0;
        northRockSpurs = tag.getBoolean("NorthRockSpurs");
        summit = tag.getBoolean("Summit");
        legacySummit = tag.contains("LegacySummit") ? tag.getBoolean("LegacySummit") : summit;
        bank = tag.getBoolean("Bank");
        gateStart = tag.contains("GateStart") ? tag.getLong("GateStart") : -1;
        ninthGateStart = tag.contains("NinthGateStart") ? tag.getLong("NinthGateStart") : -1;
        passageLit = tag.getBoolean("PassageLitZero");
        zero = tag.getBoolean("Zero"); west = tag.getBoolean("West");
    }
    @Override public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider lookup = com.stardew.craft.port.PortRegistries.lookup();
        tag.putInt("HighLandmarkVersion", highLandmarkVersion);
        tag.putBoolean("OldHeadworksPending", oldHeadworksPending);
        tag.putBoolean("RaisedLanding", raisedLanding);
        tag.putBoolean("RidgeLanding", ridgeLanding);
        tag.putInt("SouthFaceZ", southFaceZ);
        floors.save(tag);
        ford.save(tag);
        var actors = new CompoundTag();
        entranceEncounters.save(actors);
        tag.put("EntranceEncounters",actors);
        tag.putBoolean("Bank",bank);
        tag.putBoolean("Summit",summit);
        tag.putBoolean("SoutheastShore", southeastShore);
        tag.putBoolean("NorthBank", northBank);
        tag.putBoolean("RecessedStairMouths", stairMouths);
        tag.putInt("ForgeTerrace", forgeTerraceVersion);
        tag.putInt("RimVersion", rimVersion);
        tag.putBoolean("NorthRockSpurs",northRockSpurs);
        tag.putBoolean("LegacySummit",legacySummit);
        tag.putLong("GateStart",gateStart);
        tag.putLong("NinthGateStart",ninthGateStart);
        tag.putBoolean("PassageLitZero", passageLit);
        tag.putBoolean("Zero",zero); tag.putBoolean("West",west);
        return tag;
    }
    private static VolcanoPassages data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(VolcanoPassages::new,VolcanoPassages::new)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(VolcanoPassages::new,VolcanoPassages::new)),"ginger_volcano_rooms");
    }
    static VolcanoPassages dataAt(ServerLevel level, BlockPos at) {
        if (level.dimension() != IslandInstanceSlots.DIMENSION) return data(level);
        var sites = IslandInstanceSlots.get(level.getServer());
        var farm = sites.owner(at).orElseThrow();
        var offset = sites.origin(farm).orElseThrow();
        return level.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(() -> new VolcanoPassages(offset),
                (tag, lookup) -> new VolcanoPassages(offset, tag, lookup))), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(() -> new VolcanoPassages(offset),
                (tag, lookup) -> new VolcanoPassages(offset, tag, lookup))), "ginger_volcano_rooms_" + farm);
    }

    private static boolean hasSite(ServerLevel level, BlockPos at) {
        return level.dimension() != IslandInstanceSlots.DIMENSION || IslandInstanceSlots.get(level.getServer()).owner(at).isPresent();
    }

    public static boolean portalWorld(Level level) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY || level.dimension() == IslandInstanceSlots.DIMENSION;
    }

    private static boolean northOpen(ServerLevel level, BlockPos at) {
        if (level.dimension() != IslandInstanceSlots.DIMENSION) return NorthTurtlePassage.unlocked(level);
        return owner(level, at).map(id -> NorthTurtlePassage.open(
                com.stardew.craft.mining.GoldenWalnutData.get(level.getServer(), id), level.getGameTime())).orElse(false);
    }

    static void recordCooledTile(ServerLevel level, BlockPos surface) {
        if ((!island(level) && !portalWorld(level)) || !inside(surface, ZERO.offset(IslandInstanceSlots.translation(level, surface))) || !hasSite(level,surface)) return;
        var rooms = dataAt(level, surface);
        if (!rooms.zero) return;
        rooms.ford.record(surface);
        rooms.setDirty();
    }

    static void prepareSummitShore(ServerLevel summit) {
        var progress = data(summit);
        if (!progress.northRockSpurs) {
            CalderaTerrain.placeNorthSpurs(summit);
            progress.northRockSpurs = true;
            progress.setDirty();
        }
        if (!progress.southeastShore) {
            CalderaTerrain.restoreSoutheastShore(summit);
            progress.southeastShore = true;
            progress.setDirty();
        }
        if (!progress.northBank) {
            CalderaTerrain.finishNorthBank(summit);
            progress.northBank = true;
            progress.setDirty();
        }
        if (!progress.stairMouths) {
            CalderaTerrain.recessStairMouth(summit, VolcanoSummit.NINTH_EXIT);
            CalderaTerrain.recessStairMouth(summit, VolcanoSummit.SHORTCUT_EXIT);
            progress.stairMouths = true;
            progress.setDirty();
        }
        if (progress.forgeTerraceVersion < 2) {
            if (progress.forgeTerraceVersion == 0) CalderaTerrain.placeForgeTerrace(summit);
            else CalderaTerrain.restoreForgeFooting(summit);
            progress.forgeTerraceVersion = 2;
            progress.setDirty();
        }
        if (progress.rimVersion < 2) {
            CalderaTerrain.shapeLakeRim(summit, progress.rimVersion == 1);
            progress.rimVersion = 2;
            progress.setDirty();
        }
        if (progress.rimVersion < 3) {
            CalderaTerrain.bedNorthCarving(summit);
            progress.rimVersion = 3;
            progress.setDirty();
        }
    }

    static boolean island(Level level) {
        return level.dimension().equals(ModDimensions.STARDEW_VALLEY) || level.dimension().equals(Level.OVERWORLD);
    }
    public static boolean inside(BlockPos p, BlockPos origin) {
        return p.getX() >= origin.getX() && p.getX() < origin.getX()+64
                && p.getY() >= origin.getY() && p.getY() < origin.getY()+16
                && p.getZ() >= origin.getZ() && p.getZ() < origin.getZ()+64;
    }
    public static boolean room(ServerLevel level, BlockPos p) {
        return floorAt(level, p) >= 0;
    }

    public static boolean blocksWaterPlacement(Level level, BlockPos pos) {
        if (calderaAt(level, pos)) return true;
        if (!island(level) && !portalWorld(level)) return false;
        var local = pos.subtract(IslandInstanceSlots.translation(level, pos));
        return inside(local, ZERO) || VolcanoFloorRooms.at(local) != null;
    }
    public static boolean calderaAt(Level level, BlockPos pos) {
        return ModDimensions.isCaldera(level.dimension()) || pos != null
                && level.dimension() == IslandInstanceSlots.DIMENSION && VolcanoSummit.contains(level, pos);
    }

    public static int floorAt(ServerLevel level, BlockPos p) {
        if (ModDimensions.isCaldera(level.dimension())) return VolcanoSummit.contains(level,p) ? 10 : -1;
        if (level.dimension() == IslandInstanceSlots.DIMENSION && VolcanoSummit.contains(level,p))
            return hasSite(level,p) && dataAt(level,p).summit ? 10 : -1;
        if (!island(level) && !portalWorld(level)) return -1;
        var local = p.subtract(IslandInstanceSlots.translation(level, p));
        if ((!inside(local, ZERO) && VolcanoFloorRooms.at(local) == null) || !hasSite(level, p)) return -1;
        var progress = dataAt(level, p);
        if (inside(local, ZERO)) return progress.zero ? 0 : -1;
        var room = VolcanoFloorRooms.at(local);
        return progress.floors.ready(room) ? room.number() : -1;
    }
    static boolean canOccupyFloor(ServerLevel level, BlockPos at, VolcanoFloorRooms.Room authored) {
        var progress = dataAt(level, at);
        if (authored == null) return progress.zero;
        var room = progress.floors.room(authored.number());
        return progress.floors.ready(room) && progress.floors.previousExitUnlocked(level,room);
    }

    /** Occupied rooms retain their installed generation until the last visitor leaves. */
    public static int encounterDay(ServerLevel level, BlockPos pos, int floor) {
        int today = com.stardew.craft.time.StardewTimeManager.get().getAbsoluteDay();
        return floor > 0 && (island(level) || portalWorld(level)) && hasSite(level,pos) ? dataAt(level,pos).floors.encounterDay(floor, today) : today;
    }

    private static final Map<Level, Integer> clientFloor = new WeakHashMap<>();

    static void syncClientFloor(Level level, int floor) {
        if (floor < 0) clientFloor.remove(level);
        else clientFloor.put(level, floor);
    }

    /** Only numbered dungeon rooms have the red floor scroll. Verify the
     * current position too, so the previous room's number cannot flash on a warp. */
    public static int visibleDungeonFloor(Level level, BlockPos listener) {
        int synced = clientFloor.getOrDefault(level, -1);
        if (synced < 1 || synced > 9) return 0;
        var room = VolcanoFloorRooms.at(listener.subtract(IslandInstanceSlots.translation(level, listener)));
        return room != null && room.number() == synced ? synced : 0;
    }

    /** Fixed positional brook in the fifth-floor Volcano_Well overlay. */
    public static BlockPos supplyBrook(Level level, BlockPos listener) {
        var room = VolcanoFloorRooms.SUPPLY;
        var origin = room.origin().offset(IslandInstanceSlots.translation(level, listener));
        return clientFloor.getOrDefault(level, -1) == room.number() && inside(listener, origin)
                ? origin.offset(29, 4, 31) : null;
    }

    /** VolcanoDungeon.CanRefillWateringCanOnTile, mapped to the two authored basins. */
    public static boolean allowsWaterRefill(Level level, BlockPos pos) {
        if (ModDimensions.isCaldera(level.dimension())) return false;
        if (!island(level) && !portalWorld(level)) return true;
        int floor = level instanceof ServerLevel server ? floorAt(server, pos) : clientFloor.getOrDefault(level, -1);
        if (floor < 0) return true;
        pos = pos.subtract(IslandInstanceSlots.translation(level,pos));
        if (floor == 0) return !inside(pos, ZERO) || inRefillBasin(pos, ZERO, 24, 43);
        var room = VolcanoFloorRooms.at(pos);
        if (room == null || room.number() != floor) return true;
        return room == VolcanoFloorRooms.SUPPLY && inRefillBasin(pos, room.origin(), 27, 29);
    }

    private static boolean inRefillBasin(BlockPos pos, BlockPos origin, int left, int north) {
        int x = pos.getX() - origin.getX() - left;
        int z = pos.getZ() - origin.getZ() - north;
        int y = pos.getY() - origin.getY();
        return x >= 0 && x < 4 && z >= 0 && z < 4 && (y == 3 || y == 4);
    }

    public static void monsterWalnut(ServerLevel level, BlockPos pos) {
        int floor = floorAt(level, pos);
        if (floor < 0 || floor > 9 || level.random.nextDouble() >= .05) return;
        var farm = owner(level, pos);
        if (farm.isPresent()) WalnutDebris.limitedReward(level, pos, farm, "VolcanoMonsterDrop", 5);
    }
    static Optional<UUID> owner(ServerLevel level) {
        if (ModDimensions.isCaldera(level.dimension())) {
            // The shared summit has no quay. Both supported surface entry points
            // must agree when both have an owner.
            var valley = Optional.ofNullable(level.getServer().getLevel(ModDimensions.STARDEW_VALLEY))
                    .flatMap(VolcanoPassages::surfaceOwner);
            var overworld = surfaceOwner(level.getServer().overworld());
            if (valley.isPresent() && overworld.isPresent() && !valley.equals(overworld)) return Optional.empty();
            return valley.or(() -> overworld);
        }
        return surfaceOwner(level);
    }

    static Optional<UUID> owner(ServerLevel level, BlockPos at) {
        return level.dimension() == IslandInstanceSlots.DIMENSION
                ? IslandInstanceSlots.get(level.getServer()).owner(at) : owner(level);
    }

    public static java.util.List<ServerPlayer> onlineFarmers(ServerLevel level, BlockPos at) {
        return IslandContext.onlineFarmers(level.getServer(), owner(level, at));
    }

    private static Optional<UUID> surfaceOwner(ServerLevel level) {
        return IslandContext.isBound(level, NorthTurtlePassage.FEET)
                ? IslandContext.farmInstance(level, NorthTurtlePassage.FEET) : WillyDockLanding.recordedOwner(level);
    }

    static Map<BlockPos,BlockState> cells(ServerLevel level, CompoundTag structure) {
        var palette = structure.getList("palette",Tag.TAG_COMPOUND);
        var states = new BlockState[palette.size()];
        for (int i=0;i<states.length;i++)
            states[i] = NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),palette.getCompound(i));
        var result = new HashMap<BlockPos,BlockState>();
        for (var raw : structure.getList("blocks",Tag.TAG_COMPOUND)) {
            var b = (CompoundTag) raw;
            var p = b.getList("pos",Tag.TAG_INT);
            result.put(new BlockPos(p.getInt(0),p.getInt(1),p.getInt(2)),states[b.getInt("state")]);
        }
        return result;
    }

    /** Only the exact buried dirt layer or the mapped old exterior placeholders may be replaced. */
    private static boolean install(ServerLevel level, BlockPos origin, String name, String before) {
        var manager = level.getStructureManager();
        var prefix = "stardewcraft:ginger_island/volcano_";
        var template = manager.get(new ResourceLocation(prefix+name)).orElse(null);
        if (template == null) return false;
        var baseline = Map.<BlockPos,BlockState>of();
        if (before != null) {
            var old = manager.get(new ResourceLocation(prefix+before)).orElse(null);
            if (old == null) return false;
            baseline = cells(level,old.save(new CompoundTag()));
        }
        // The exterior patch has no block entities. Apply only the authored
        // differences so a transplanted or previously harvested bush stays spent.
        var changed = new HashMap<BlockPos, BlockState>();
        boolean needsPlacement = false;
        for (var cell : cells(level,template.save(new CompoundTag())).entrySet()) {
            var pos = origin.offset(cell.getKey());
            if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)) return false;
            var current = level.getBlockState(pos);
            if (current == cell.getValue()) continue;
            if (before != null && current.is(cell.getValue().getBlock())
                    && current.is(GingerIslandBlocks.get("ginger_golden_walnut_bush_rework"))) continue;
            var expected = before == null ? ModBlocks.DIRT.get().defaultBlockState() : baseline.get(cell.getKey());
            boolean originalDirt = expected != null && expected.is(ModBlocks.DIRT.get()) && current.is(ModBlocks.DIRT.get());
            if ((!originalDirt && current != expected) || level.getBlockEntity(pos) != null) {
                com.stardew.craft.StardewCraft.LOGGER.warn("Volcano room {} retained conflicting block {} at {}",name,current,pos);
                return false;
            }
            if (before != null) changed.put(pos,cell.getValue());
            needsPlacement = true;
        }
        if (before != null) {
            for (var cell : changed.entrySet())
                level.setBlock(cell.getKey(),cell.getValue(),Block.UPDATE_CLIENTS);
            return true;
        }
        return !needsPlacement || template.placeInWorld(level,origin,origin,
                new StructurePlaceSettings().setKnownShape(true).setIgnoreEntities(true),level.random,Block.UPDATE_CLIENTS);
    }

    private boolean prepareExterior(ServerLevel level) {
        if (!west) {
            if (!install(level,WEST.offset(offset),"west_after","west_before")) return false;
            west = true; setDirty();
        }
        if (!bank) {
            if (!install(level,offset.offset(137,62,1807),"bank_after","bank_before")) return false;
            bank = true; setDirty();
        }
        return true;
    }

    private boolean prepare(ServerLevel level) {
        if (!prepareExterior(level) || installation != null) return false;
        if (!zero) {
            if (!install(level,zeroOrigin,"zero",null)) return false;
            zero = true; setDirty();
        }
        return true;
    }
    /** Both ends share an already tracked chunk column. No viewer holds a chunk ticket. */
    public static DoorConnection southPortal(ServerPlayer player, boolean prepareNearby) {
        var level = player.serverLevel();
        if (LEGACY_SOUTH || !portalWorld(level)) return null;
        var at = player.blockPosition();
        var offset = IslandInstanceSlots.translation(level, at);
        var face = SOUTH_FACE.offset(offset);
        var origin = ZERO.offset(offset);
        if (!face.closerThan(at, 32) && !origin.offset(31, 5, 54).closerThan(at, 32)) return null;
        if (!level.hasChunkAt(face) || !northOpen(level, at)) return null;
        var progress = dataAt(level, at);
        if (progress.southFaceZ == 0) {
            if (!prepareNearby || level.getGameTime() < progress.retryMouthAt) return null;

            var backing = level.getBlockState(face).is(Blocks.BLACK_CONCRETE) ? face : face.south();
            if (!level.getBlockState(backing).is(Blocks.BLACK_CONCRETE)) return null;
            if (!progress.prepareExterior(level)) {
                progress.retryMouthAt = level.getGameTime() + 100;
                return null;
            }
            if (!progress.zero) {
                if (progress.installation == null) {
                    progress.installation = new VolcanoEntranceInstallation(level, origin, "zero", null, null, null, null, null);
                    progress.lastInstallTick = level.getGameTime();
                }
                return null;
            }
            if (!widenSouthThreshold(level, origin)) {
                progress.retryMouthAt = level.getGameTime() + 100;
                return null;
            }
            progress.southFaceZ = backing.getZ() - offset.getZ();
            progress.setDirty();
        }
        var backing = offset.offset(174, 63, progress.southFaceZ);
        if (!level.getBlockState(backing).is(Blocks.BLACK_CONCRETE)) return null;
        return new DoorConnection(new Vec3(174 + offset.getX(), 64, backing.getZ() + 1.42),
                new Vec3(175 + offset.getX(), -42, 1798.56 + offset.getZ()), 4, -1, 1, 4);
    }

    public static final int HIDDEN_PORTAL_ID=101;
    public static final int LAST_STAIR_PORTAL_ID=110;

    public static final int STAIR_VIEW_RANGE = 40;

    public static boolean onLowerStairSide(Level level, BlockPos camera, DoorConnection link) {
        var offset = IslandInstanceSlots.translation(level, camera);
        camera = camera.subtract(offset);
        var lower = VolcanoFloorRooms.at(BlockPos.containing(link.outside()).subtract(offset));
        return inside(camera, lower == null ? ZERO : lower.origin());
    }

    static boolean trackedPassage(ServerPlayer player,BlockPos a,BlockPos b) {
        if (!a.closerThan(player.blockPosition(),20) && !b.closerThan(player.blockPosition(),20)) return false;
        return trackedEnds(player, a, b);
    }

    static boolean trackedEnds(ServerPlayer player, BlockPos a, BlockPos b) {

        return com.stardew.craft.interior.door.CabinDoorViews.contains(player, new net.minecraft.world.level.ChunkPos(a)) && com.stardew.craft.interior.door.CabinDoorViews.contains(player, new net.minecraft.world.level.ChunkPos(b))
                && player.serverLevel().hasChunkAt(a) && player.serverLevel().hasChunkAt(b);
    }

    public static DoorConnection passagePortal(ServerPlayer player,int id,boolean prepareNearby) {
        if (id==SOUTH_PORTAL_ID) return southPortal(player,prepareNearby);
        var level=player.serverLevel();
        // TownDoorRuntime routes every island-instance mouth through here.
        if (level.dimension() == IslandInstanceSlots.DIMENSION) {
            if (id == FieldOffice.PORTAL_ID) return FieldOffice.portal(player);
            if (id == ProfessorCave.PORTAL_ID) return ProfessorCave.portal(player, prepareNearby);
            if (id == SoutheastBeachPassage.COVE_PORTAL_ID) return SoutheastBeachPassage.covePortal(player);
        }
        if (!portalWorld(level) || id<HIDDEN_PORTAL_ID || id>LAST_STAIR_PORTAL_ID) return null;
        var at=player.blockPosition();
        var offset = IslandInstanceSlots.translation(level, at);
        var local = at.subtract(offset);
        if (!inside(local,ZERO) && VolcanoFloorRooms.at(local)==null && !WEST.closerThan(local,24)) return null;
        if (!northOpen(level, at)) return null;
        var progress=dataAt(level,at);
        if (!progress.zero) return null;
        if (id!=HIDDEN_PORTAL_ID) return progress.floors.stairPortal(player,id-HIDDEN_PORTAL_ID);
        var outside=offset.offset(145,62,1805);
        var inside=progress.zeroOrigin.offset(6,4,50);
        if (!trackedPassage(player,outside,inside) || !level.getBlockState(outside.north()).is(Blocks.BLACK_STAINED_GLASS)) return null;
        return new DoorConnection(Vec3.atBottomCenterOf(outside).add(0,1.5,0),
                Vec3.atBottomCenterOf(inside).add(0,1.5,0),1,-1,1,3);
    }

    private static void advanceInstallation(ServerPlayer player) {
        var level = player.serverLevel();
        var at = player.blockPosition();
        var local = at.subtract(IslandInstanceSlots.translation(level, at));
        if (!SOUTH_FACE.closerThan(local, 36)
                && !WEST.closerThan(local, 12)
                && !ZERO.offset(31, 5, 54).closerThan(local, 32)) return;
        var progress = dataAt(level, at);
        if (progress.installation == null || progress.lastInstallTick == level.getGameTime()) return;
        progress.lastInstallTick = level.getGameTime();
        var result = progress.installation.advance(level);
        if (result == VolcanoEntranceInstallation.Result.PENDING) return;
        progress.installation = null;
        if (result == VolcanoEntranceInstallation.Result.READY) {
            progress.zero = true;
            progress.setDirty();
        } else progress.retryMouthAt = level.getGameTime() + 100;
    }

    /** Widen only original rock next to the one-wide stairs. Keep the center slab and its BE. */
    private static boolean widenSouthThreshold(ServerLevel level, BlockPos origin) {
        var rock = GingerIslandBlocks.get("ginger_volcano_wall");
        var cut = new java.util.ArrayList<BlockPos>();
        for (int z = 52; z <= 54; z++) {
            int floor = z == 54 ? 4 : 5;
            for (int y = floor; y < floor + 4; y++) {
                for (int x = 29; x <= 32; x++) {
                    var pos = origin.offset(x, y, z);
                    var state = level.getBlockState(pos);
                    if (state.isAir()) continue;
                    if (!state.is(rock) || level.getBlockEntity(pos) != null) return false;
                    cut.add(pos);
                }
            }
        }
        for (var pos : cut) level.removeBlock(pos, false);
        return true;
    }

    static boolean land(ServerPlayer player, BlockPos feet, Direction facing) {
        return land(player, player.serverLevel(), feet, facing);
    }
    static boolean land(ServerPlayer player, ServerLevel level, BlockPos feet, Direction facing) {
        return land(player, level, feet, facing, 0);
    }

    static boolean land(ServerPlayer player, ServerLevel level, BlockPos feet, Direction facing, float pitch) {
        level.getChunkAt(feet);
        var landing = LeoTreehouseDoor.landing(level,feet,player);
        if (landing.isEmpty()) return false;
        var at = landing.get();
        ModTeleport.to(player,level,at.x,at.y,at.z,facing.toYRot(),pitch);
        player.fallDistance = 0;
        return true;
    }
    static void prepareHighSummit(ServerLevel level) {
        var progress = data(level);
        if (progress.highLandmarkVersion < 14 || progress.oldHeadworksPending) {
            progress.oldHeadworksPending = !CalderaTerrain.upgradeHighLandmarks(level,
                    progress.highLandmarkVersion, progress.oldHeadworksPending);
            progress.setDirty();
        }
        if (progress.highLandmarkVersion < 15) {
            progress.raisedLanding = CalderaTerrain.upgradeSouthLanding(level);
            if (progress.raisedLanding) level.players().forEach(CalderaTerrain::liftFromOldLanding);
            progress.setDirty();
        }
        if (progress.highLandmarkVersion < 16) {
            CalderaTerrain.upgradeLakePlatforms(level);
        }
        if (progress.highLandmarkVersion < 17) {
            CalderaTerrain.upgradeCarvingFoot(level);
        }
        if (progress.highLandmarkVersion < 18) {
            CalderaTerrain.upgradeNorthBays(level);
        }
        if (progress.highLandmarkVersion < 19) {
            CalderaTerrain.plantLakesidePalms(level);
        }
        if (progress.highLandmarkVersion < 20) {
            CalderaTerrain.upgradeNorthRockFace(level);
        }
        if (progress.highLandmarkVersion < 21) {
            progress.ridgeLanding = CalderaTerrain.upgradeRidge(level);
        }
        if (progress.highLandmarkVersion < 22) {
            CalderaTerrain.openUpperInlets(level);
        }
        if (progress.highLandmarkVersion < 23) {
            CalderaTerrain.upgradeNorthHeadlands(level);
            CalderaTerrain.openForgeInlets(level);
        }
        if (progress.highLandmarkVersion < 24) {
            CalderaTerrain.upgradeSouthForks(level);
        }
        if (progress.highLandmarkVersion < 25) {
            CalderaTerrain.upgradeNorthTalus(level);
        }
        if (progress.highLandmarkVersion < 26) {
            CalderaTerrain.upgradeWestCauseway(level);
        }
        if (progress.highLandmarkVersion < 27) {
            CalderaTerrain.markSummitDoors(level);
        }
        if (progress.highLandmarkVersion < 28) {
            AuthoredEastJungle.plantSummitBushes(level,BlockPos.ZERO);
            progress.highLandmarkVersion = 28;
            progress.setDirty();
        }
    }

    static boolean hasRidgeLanding(ServerLevel level) { return data(level).ridgeLanding; }

    static boolean hasRaisedLanding(ServerLevel level) { return data(level).raisedLanding; }

    @SubscribeEvent public static void reconnect(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && p.level().dimension().equals(ModDimensions.GINGER_CALDERA)) {
            checkLandingOnJoin.add(p);
            if (data(p.serverLevel()).highLandmarkVersion >= 18) CalderaTerrain.recoverFromFormerBank(p);
        }
    }

    @SubscribeEvent public static void entranceEffects(com.stardew.craft.port.net.neoforged.neoforge.event.tick.LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (ModDimensions.isCaldera(level.dimension())) {
            var progress = data(level);
            boolean occupied = level.players().stream().anyMatch(p -> VolcanoSummit.contains(level,p.blockPosition()));
            if (occupied != progress.summitOccupied) {
                progress.summitOccupied = occupied;
                if (occupied) {
                    // Also upgrade an older save whose player logged out at the summit.
                    if (level.dimension().equals(ModDimensions.LEGACY_CALDERA)) prepareSummitShore(level);
                    else prepareHighSummit(level);
                    CalderaMonkeyEntity.populate(level,BlockPos.ZERO);
                } else level.getEntitiesOfClass(CalderaMonkeyEntity.class,
                        VolcanoSummit.bounds(level)).forEach(CalderaMonkeyEntity::discard);
            }
            VolcanoCooling.tickSteam(level);
            return;
        }
        if (level.dimension() == IslandInstanceSlots.DIMENSION) {
            VolcanoCooling.tickSteam(level);
            var visited = new java.util.HashSet<BlockPos>();
            for (var player : level.players()) {
                var at = player.blockPosition();
                if (hasSite(level, at) && visited.add(IslandInstanceSlots.translation(level, at)))
                    tickDungeon(level, dataAt(level, at));
            }
            var prior = visited.isEmpty() ? previousSites.remove(level) : previousSites.put(level, visited);
            if (prior != null) for (var previous : prior) {
                if (visited.contains(previous)) continue;
                var progress = dataAt(level, ZERO.offset(previous));
                if (progress.summitOccupied) {
                    progress.summitOccupied = false;
                    var bounds = VolcanoSummit.bounds(level).move(IslandInstanceSlots.summitOffset(progress.zeroOrigin));
                    level.getEntitiesOfClass(CalderaMonkeyEntity.class,bounds).forEach(CalderaMonkeyEntity::discard);
                }
                progress.spout.leave();
            }
        } else if (island(level)) tickDungeon(level, data(level));
    }

    private static void tickDungeon(ServerLevel level, VolcanoPassages progress) {
        if (level.dimension() == IslandInstanceSlots.DIMENSION) {
            var summitOffset = IslandInstanceSlots.summitOffset(progress.zeroOrigin);
            var bounds = VolcanoSummit.bounds(level).move(summitOffset);
            boolean occupied = level.players().stream().anyMatch(p -> bounds.contains(p.position()));
            if (occupied != progress.summitOccupied) {
                progress.summitOccupied = occupied;
                if (occupied) CalderaMonkeyEntity.populate(level,summitOffset);
                else level.getEntitiesOfClass(CalderaMonkeyEntity.class,bounds).forEach(CalderaMonkeyEntity::discard);
            }
        }
        if (progress.legacySummit && VolcanoSummit.retireExteriorFixtures(level)) {
            progress.legacySummit=false;
            progress.setDirty();
        }
        if (progress.zero && level.getGameTime() % 10 == 0 && progress.ford.refresh(level)) progress.setDirty();
        progress.floors.expire(level.getGameTime());
        if (progress.installation != null && level.getGameTime() - progress.lastInstallTick > 100
                && progress.lastInstallTick != Long.MIN_VALUE) progress.installation = null;
        var supply = progress.floors.room(5);
        if (progress.floors.ready(supply)
                && level.players().stream().anyMatch(p->inside(p.blockPosition(),supply.origin()))) {
            IslandParrotWorks.EXIT.visit(level, progress.offset);
            if (level.getGameTime() % 10 == 0) VolcanoMerchantEntity.visit(level, progress.offset);
        }
        var ninth = progress.floors.room(9);
        if (progress.floors.ready(ninth) && level.players().stream().anyMatch(player -> inside(player.blockPosition(), ninth.origin())))
            progress.tickNinthGate(level);
        if (level.players().stream().noneMatch(player -> inside(player.blockPosition(), progress.zeroOrigin))) {
            progress.spout.leave();
            return;
        }
        if (!progress.zero) return;
        IslandParrotWorks.BRIDGE.visit(level, progress.offset);
        if (progress.entranceEncounters.update(level,progress.zeroOrigin,0,BlockPos.ZERO,BlockPos.ZERO,"zero",encounterDay(level,progress.zeroOrigin,0),false)) progress.setDirty();
        progress.spout.tick(level, progress.zeroOrigin);
        long time = level.getGameTime();
        if (progress.summit && time % 20 == 0) {
            var plate = progress.zeroOrigin.offset(40,5,51);
            var state = level.getBlockState(plate);
            if (state.getBlock() instanceof VolcanoFloorSwitchBlock && !state.getValue(VolcanoFloorSwitchBlock.PRESSED)
                    && VolcanoSummit.shortcutDue(level,progress.zeroOrigin))
                level.setBlock(plate,state.setValue(VolcanoFloorSwitchBlock.PRESSED,true),Block.UPDATE_ALL);
        }
        progress.gateStart = progress.advanceGate(level,progress.zeroOrigin.offset(40,5,48),progress.gateStart);
    }

    void tickNinthGate(ServerLevel level) {
        var room = floors.current(floors.room(9));
        ninthGateStart = advanceGate(level,room.origin().offset(room.end()).above(5),ninthGateStart);
    }

    static void resetNinthGate(ServerLevel level, VolcanoFloorRooms.Room ninth) {
        var base=ninth.origin().offset(ninth.end()).above(5);
        var block=ModBlocks.VOLCANO_RETURN_GATE.get();
        var lower=level.getBlockState(base);
        var upper=level.getBlockState(base.above());
        var panel=level.getBlockState(base.west().above());
        var plate=level.getBlockState(base.south(3));
        if (!lower.is(block) || !upper.isAir() && !upper.is(block) || !panel.is(block)
                || !(plate.getBlock() instanceof VolcanoFloorSwitchBlock)) return;
        var gate=block.defaultBlockState();
        level.setBlock(base,gate.setValue(VolcanoGatePartBlock.PART,0),Block.UPDATE_CLIENTS);
        level.setBlock(base.above(),gate.setValue(VolcanoGatePartBlock.PART,1),Block.UPDATE_CLIENTS);
        level.setBlock(base.west().above(),gate.setValue(VolcanoGatePartBlock.PART,3),Block.UPDATE_CLIENTS);
        level.setBlock(base.south(3),plate.setValue(VolcanoFloorSwitchBlock.PRESSED,false),Block.UPDATE_CLIENTS);
        dataAt(level, ninth.origin()).ninthGateStart=-1;
    }

    private long advanceGate(ServerLevel level, BlockPos gate, long start) {
        var lower = level.getBlockState(gate);
        if (!(lower.getBlock() instanceof VolcanoGatePartBlock) || lower.getValue(VolcanoGatePartBlock.PART)!=0) return start;
        var button = level.getBlockState(gate.south(3));
        if (!(button.getBlock() instanceof VolcanoFloorSwitchBlock) || !button.getValue(VolcanoFloorSwitchBlock.PRESSED)) return start;
        VolcanoGatePartBlock.updatePanel(level, gate, 1, 1);
        return openGrille(level,gate,start);
    }

    static void playSwitchSound(ServerLevel level, BlockPos pos) {
        if ((island(level) || portalWorld(level)) && hasSite(level, pos)) {
            var local = pos.subtract(IslandInstanceSlots.translation(level, pos));
            var room = VolcanoFloorRooms.at(local);
            var progress = dataAt(level, pos);
            if ((room != null && progress.floors.isGateSwitch(progress.floors.room(room.number()), pos))
                    || (local.equals(ZERO.offset(40, 5, 51)) && progress.zero)) {
                playGateSound(level, pos, ModSounds.OPENBOX.get());
                return;
            }
        }
        level.playSound(null, pos, ModSounds.OPENBOX.get(), SoundSource.BLOCKS, 1F, 1F);
    }

    private static void playGateSound(ServerLevel level, BlockPos pos, SoundEvent sound) {
        var offset = IslandInstanceSlots.translation(level, pos);
        var room = VolcanoFloorRooms.at(pos.subtract(offset));
        var origin = (room == null ? ZERO : room.origin()).offset(offset);
        for (var listener : level.players()) {
            if (inside(listener.blockPosition(), origin)) listener.playNotifySound(sound, SoundSource.BLOCKS, 1F, 1F);
        }
    }

    static long openGrille(ServerLevel level,BlockPos gate,long start) {
        long time=level.getGameTime();
        var lower=level.getBlockState(gate);
        if (!(lower.getBlock() instanceof VolcanoGatePartBlock) || lower.getValue(VolcanoGatePartBlock.PART)!=0) return start;
        if (start < 0) {
            start = time;
            dirty(level,gate);
        }
        if (time-start >= 10) {
            var upper = level.getBlockState(gate.above());
            if (upper.is(lower.getBlock()) && upper.getValue(VolcanoGatePartBlock.PART) == 1) {
                level.removeBlock(gate.above(),false);
            }
            level.setBlock(gate,lower.setValue(VolcanoGatePartBlock.PART,2),Block.UPDATE_ALL);
            playGateSound(level, gate, ModSounds.COWBOY_GUNLOAD.get());
        }
        return start;
    }


    /** Use destination occupancy so flying, a pearl, a command and a reconnect obey the same gate. */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void guardDestination(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive()) return;
        var level = player.serverLevel();
        var at = player.blockPosition();
        if (level.dimension() == IslandInstanceSlots.DIMENSION) {
            IslandInstanceSlots.guardVisitor(player);
            return;
        }
        if (ModDimensions.isCaldera(level.dimension())) {
            var host = VolcanoSummit.returnLevel(player);
            if (host != null && ((host.dimension() == ModDimensions.STARDEW_VALLEY && !NorthTurtlePassage.unlocked(host))
                    || !data(host).summit && !VolcanoSummit.shortcutDue(host,ZERO))) {
                player.stopRiding();
                player.stopFallFlying();
                com.stardew.craft.warp.ModTeleport.to(player,host,NorthTurtlePassage.SOUTH_EXIT,180,0);
            }
            return;
        }
        if (level.dimension() != ModDimensions.STARDEW_VALLEY || !IslandClimate.contains(level.dimension(), at)) return;
        if (WillyDockLanding.recordedOwner(level).isEmpty() && IslandContext.farmInstance(level, at).isEmpty()
                && !WillyDockService.fixed(player)) {
            player.stopRiding();
            player.stopFallFlying();
            com.stardew.craft.warp.ModTeleport.to(player,level,WillyDockRooms.OUTSIDE,0,0);
            return;
        }
        boolean northOpen = NorthTurtlePassage.unlocked(level);
        if (!northOpen && NorthTurtlePassage.enforceSurface(player)) return;
        var destination = NorthTurtlePassage.SOUTH_EXIT;
        boolean locked;
        var floor = VolcanoFloorRooms.at(at);
        if (floor != null || inside(at, ZERO)) {
            locked = !northOpen || floorAt(level, at) < 0
                    || floor != null && !data(level).floors.previousExitUnlocked(level, floor);
        } else if (FieldOffice.indoors(at)) {
            locked = !northOpen || FieldOffice.host(level).isEmpty();
        } else if (ProfessorCave.indoors(at)) {
            var work = IslandParrotWorks.DIG_SITE;
            var farm = work.farm(level).filter(work::completed);
            locked = !northOpen || farm.filter(ProfessorCave::open).isEmpty();
            if (northOpen && farm.isPresent()) destination = ProfessorCave.ROCK.south(3);
        } else if (IslandFarmhouse.indoors(at) || GourmandIslandRoom.indoors(at)) {
            locked = !IslandParrotWorks.HOUSE.completed(level);
            if (IslandParrotWorks.WEST.completed(level)) destination = IslandParrotWorks.HOUSE.perch.south(2);
        } else {
            var location = com.stardew.craft.api.v1.world.StardewLocations.find(level,at);
            if (location.isEmpty()) return;
            String name = location.get().ledgerId();
            if (!name.equals("QiNutRoom") && !name.equals("IslandNorthCave1")) return;
            if (name.equals("QiNutRoom")) {
                locked = QiWalnutRoom.closedReason(level, at) != null;
                destination = IslandParrotWorks.WEST.completed(level) ? QiWalnutRoom.OUTSIDE_SAFE : destination;
            } else {
                var farm = IslandContext.farm(level,at).or(() -> IslandParrotWorks.WEST.farm(level)).orElse(null);
                if (farm == null) locked = true;
                else {
                    var owner = com.stardew.craft.player.PlayerDataManager.getPlayerData(farm.getOwnerUUID());
                    locked = !northOpen || !owner.hasMailFlag("islandNorthCaveOpened") && !owner.hasMailFlagForTomorrow("islandNorthCaveOpened");
                }
            }
        }
        if (locked) {
            player.stopRiding();
            player.stopFallFlying();
            com.stardew.craft.warp.ModTeleport.to(player,level,destination,180,0);
        }
    }

    @SubscribeEvent public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator() || p.isPassenger()) return;
        var level = p.serverLevel();
        boolean legacySummit = level.dimension().equals(ModDimensions.LEGACY_CALDERA);
        if (ModDimensions.isCaldera(level.dimension())) {
            if (checkLandingOnJoin.remove(p)) {
                // Install the current stair before an old logout position can trigger its return warp.
                if (!legacySummit) prepareHighSummit(level);
                if (hasRaisedLanding(level)) CalderaTerrain.liftFromOldLanding(p);
                if (!legacySummit) {
                    CalderaTerrain.recoverFromFormerBank(p);
                    CalderaTerrain.liftFromNorthFace(p);
                    CalderaTerrain.liftFromHeadland(p);
                    CalderaTerrain.liftFromSouthFork(p);
                    CalderaTerrain.liftFromNorthTalus(p);
                    CalderaTerrain.liftFromWestCauseway(p);
                    if (hasRidgeLanding(level)) CalderaTerrain.liftFromRidge(p);
                }
            }
            if (retry.getOrDefault(p,0L) > level.getGameTime()) return;
            var host = VolcanoSummit.returnLevel(p);
            if (host == null) return;
            if (p.tickCount % 20 == 0) CalderaMaskEntity.showFor(p,host);
            var feet = p.blockPosition();
            var south = legacySummit ? VolcanoSummit.NINTH_EXIT : VolcanoSummit.mainStair(level);
            if (VolcanoSummit.atExit(feet,south) && data(host).floors.prepare(p,host,VolcanoFloorRooms.NINTH))
                land(p,host,data(host).floors.current(VolcanoFloorRooms.NINTH).northWarp().south(4).below(),Direction.SOUTH);
            else if (VolcanoSummit.atExit(feet,legacySummit ? VolcanoSummit.SHORTCUT_EXIT : VolcanoSummit.WEST_STAIR))
                returnToUpperStep(p,host,ZERO.offset(44,5,50));
            return;
        }
        if (level.dimension() == IslandInstanceSlots.DIMENSION && VolcanoSummit.contains(level,p.blockPosition())) {
            var at = p.blockPosition();
            if (!hasSite(level, at)) return;
            var progress = dataAt(level,at);
            if (!progress.summit || !northOpen(level,at)) {
                land(p, NorthTurtlePassage.SOUTH_EXIT.offset(progress.offset), Direction.SOUTH);
                return;
            }
            var summitOffset = IslandInstanceSlots.summitOffset(at);
            if (progress.highLandmarkVersion < 28) {
                AuthoredEastJungle.plantSummitBushes(level, summitOffset);
                progress.highLandmarkVersion = 28;
                progress.setDirty();
            }
            if (p.tickCount % 20 == 0) CalderaMaskEntity.showFor(p, level);
            var feet = at.subtract(summitOffset);
            var ninth = progress.floors.room(9);
            if (VolcanoSummit.atExit(feet, VolcanoSummit.RIDGE_STAIR) && progress.floors.prepare(p,level,ninth))
                land(p, progress.floors.current(ninth).northWarp().south(4).below(),Direction.SOUTH);
            else if (VolcanoSummit.atExit(feet,VolcanoSummit.WEST_STAIR))
                returnToUpperStep(p,level,progress.zeroOrigin.offset(44,5,50));
            return;
        }
        if ((!island(level) && !portalWorld(level)) || portalWorld(level) && !northOpen(level, p.blockPosition())) return;
        advanceInstallation(p);
        var at = p.blockPosition();
        var offset = IslandInstanceSlots.translation(level, at);
        var localFeet = at.subtract(offset);
        boolean front = localFeet.getX() >= 172 && localFeet.getX() <= 175 && (localFeet.getZ()==1798 || localFeet.getZ()==1799)
                && at.getY()==62 && level.getBlockState(at.north()).is(Blocks.BLACK_CONCRETE);
        boolean hidden = localFeet.getX() >= 144 && localFeet.getX() <= 146 && localFeet.getZ()==1805 && at.getY()==62;
        var room = VolcanoFloorRooms.at(localFeet);
        if (!front && !hidden && !inside(localFeet,ZERO) && room == null) return;
        if (retry.getOrDefault(p,0L)>level.getGameTime() || owner(level,at).isEmpty()) return;
        var progress = dataAt(level,at);
        var origin = progress.zeroOrigin;
        if (room != null) room = progress.floors.room(room.number());
        if (front && southPortal(p, true) != null || hidden && passagePortal(p,HIDDEN_PORTAL_ID,false)!=null) return;
        if ((front || hidden) && progress.installation != null) return;
        if (front || hidden) {
            if (hidden && !level.getBlockState(offset.offset(174,63,1797)).is(Blocks.BLACK_CONCRETE)
                    && !level.getBlockState(offset.offset(174,63,1798)).is(Blocks.BLACK_CONCRETE)) return;
            retry.put(p,level.getGameTime()+20);
            if (!progress.prepare(level)) {
                retry.put(p,level.getGameTime()+100);
                HudHintPayload.send(p, "stardewcraft.mini_obelisk.needs_space");
                return;
            }
            if (hidden && !level.getBlockState(at.north()).is(Blocks.BLACK_STAINED_GLASS)) return;
            land(p,hidden ? origin.offset(6,5,48) : origin.offset(31,5,52),Direction.NORTH);
        } else if (inside(at,origin) && progress.zero) {
            progress.floors.prepareNeighbors(p, 0);
            if (!progress.passageLit && VolcanoPassageLighting.apply(level, origin, "zero")) {
                progress.passageLit = true;
                progress.setDirty();
            }
            var local = at.subtract(origin);
            if (local.equals(new BlockPos(31,4,54)) && southPortal(p, false) == null) land(p,offset.offset(174,62,1801),Direction.SOUTH);
            else if (local.equals(new BlockPos(6,4,50)) && passagePortal(p,HIDDEN_PORTAL_ID,false)==null) land(p,offset.offset(145,62,1807),Direction.SOUTH);
            else if (local.equals(new BlockPos(44,6,48)) && progress.summit
                    && level.getBlockState(origin.offset(40,5,48)).getBlock() instanceof VolcanoGatePartBlock
                    && level.getBlockState(origin.offset(40,5,48)).getValue(VolcanoGatePartBlock.PART) == 2)
                VolcanoSummit.enter(p,VolcanoSummit.WEST_STAIR);
            else progress.floors.approach(p, progress.floors.room(1), origin.offset(37, 6, 3));
        } else if (room != null) {
            if (progress.floors.retreatIfRebuilding(p, room) || !progress.floors.ready(room)) return;
            if (progress.floors.previousExitUnlocked(level, room)) progress.floors.prepareNeighbors(p, room.number());
            if (room.number() == 9 && at.equals(progress.floors.current(room).northWarp())) {
                var gate = level.getBlockState(room.origin().offset(progress.floors.current(room).end()).above(5));
                if (!(gate.getBlock() instanceof VolcanoGatePartBlock) || gate.getValue(VolcanoGatePartBlock.PART) != 2) return;
                if (VolcanoSummit.enter(p,VolcanoSummit.MAIN_STAIR)) {
                    progress.summit = true;
                    progress.setDirty();
                    VolcanoSummit.visit(level,at);
                }
            } else progress.floors.visit(p, room);

        }
    }

    static void dirty(ServerLevel level, BlockPos at) { dataAt(level, at).setDirty(); }

    static boolean returnToUpperStep(ServerPlayer p, BlockPos step) {
        return returnToUpperStep(p,p.serverLevel(),step);
    }
    static boolean returnToUpperStep(ServerPlayer p, ServerLevel level, BlockPos step) {
        level.getChunkAt(step);
        var state = level.getBlockState(step);
        var feet = Vec3.atBottomCenterOf(step).add(0,.5,0);
        var bounds = p.getBoundingBox().move(feet.subtract(p.position()));
        if (state.getBlock() instanceof com.stardew.craft.templates.MaterialTemplateBlock
                && state.getCollisionShape(level,step).max(Direction.Axis.Y)==.5
                && level.getWorldBorder().isWithinBounds(step) && level.noCollision(p,bounds)) {
            ModTeleport.to(p,level,feet.x,feet.y,feet.z,0,0);
            p.fallDistance = 0;
            return true;
        }
        return land(p,level,step.south(),Direction.SOUTH);
    }
}
