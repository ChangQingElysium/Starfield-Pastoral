package com.stardew.craft.npc.runtime;

import com.stardew.craft.core.FarmAreaResolver;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.core.ModMiningDimensions;
import com.stardew.craft.farm.FarmInstance;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.SpouseResidence;
import com.stardew.craft.interior.InteriorRegionRegistry;
import com.stardew.craft.interior.PamHouse;
import com.stardew.craft.interior.PlayerInteriorAllocator;
import com.stardew.craft.npc.data.NpcDataRegistry;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.sewer.KrobusUnsealEffectService;
import com.stardew.craft.sewer.SewerAccessManager;
import com.stardew.craft.sewer.SewerService;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Read-only view of the resident simulation for map clients. Runs on the server thread. */
public final class ResidentMapService {
    public static final int UPDATE_TICKS = 20;
    public static final int MAX_PINS = 128;
    private static final Map<MinecraftServer, Snapshot> SNAPSHOTS = new WeakHashMap<>();
    private static final String SEWER = "sewer";

    private ResidentMapService() {}

    public record Pin(String npcId, ResourceLocation dimension, Vec3 position, boolean atEntrance) {}

    public static List<Pin> pinsFor(ServerPlayer viewer) {
        var dimension = viewer.level().dimension();
        if (!dimension.equals(ModDimensions.STARDEW_VALLEY) && !dimension.equals(ModMiningDimensions.STARDEW_MINING)) {
            return List.of();
        }
        MinecraftServer server = viewer.server;
        var current = SNAPSHOTS.get(server);
        int tick = server.getTickCount();
        if (current == null || tick - current.tick() >= UPDATE_TICKS) {
            current = new Snapshot(tick, readResidents(server));
            SNAPSHOTS.put(server, current);
        }
        var valley = server.getLevel(ModDimensions.STARDEW_VALLEY);
        BlockPos viewerPos = viewer.blockPosition();
        String viewerRoom = dimension.equals(ModDimensions.STARDEW_VALLEY)
                ? publicRoomAt(viewerPos) : "";
        UUID playerId = viewer.getUUID();
        var farms = FarmInstanceRegistry.get(server);
        var pins = new ArrayList<Pin>();
        for (Resident resident : current.residents()) {
            if (!maySee(resident.farmOwner(), playerId, farms)) continue;
            if (SEWER.equals(resident.room()) && !SEWER.equals(viewerRoom)
                    && !SewerService.hasRustyKey(PlayerDataManager.getPlayerData(viewer))) continue;
            boolean sameRoom = false;
            if (dimension.location().equals(resident.dimension())) {
                if (resident.home() != null) {
                    sameRoom = resident.home().contains(viewerPos);
                } else if (resident.room().equals("community_center") && resident.farmOwner() != null) {
                    sameRoom = valley != null && resident.farmOwner().equals(
                            PlayerInteriorAllocator.get(valley).findCCOwner(viewerPos));
                } else {
                    sameRoom = resident.room().equals(viewerRoom);
                }
            }
            Pin pin = project(resident.id(), resident.dimension(), resident.position(), resident.entrance(), sameRoom);
            if (pin != null) pins.add(pin);
            if (pins.size() == MAX_PINS) break;
        }
        return List.copyOf(pins);
    }

    private static boolean maySee(@Nullable UUID owner, UUID viewer, FarmInstanceRegistry farms) {
        if (owner == null || owner.equals(viewer)) return true;
        FarmInstance farm = farms.getFarm(owner);
        return farm != null && farm.isFarmer(viewer);
    }

    private static List<Resident> readResidents(MinecraftServer server) {
        var valley = server.getLevel(ModDimensions.STARDEW_VALLEY);
        var mine = server.getLevel(ModMiningDimensions.STARDEW_MINING);
        if (valley == null) return List.of();
        var residents = new ArrayList<Resident>();
        for (String id : NpcDataRegistry.capabilities().keySet().stream().sorted().toList()) {
            if (!NpcSpawnManager.isVisibleInWorld(valley, id)) continue;
            ServerLevel level = NpcSpawnManager.isMiningDimensionNpc(id) ? mine : valley;
            if (level == null) continue;
            Vec3 position = NpcSpawnManager.mapPosition(level, id);
            if (position == null) continue;
            residents.add(level == valley ? inValley(valley, id, position)
                    : new Resident(id, level.dimension().location(), position, null, "", null, null));
        }
        return List.copyOf(residents);
    }

    private static Resident inValley(ServerLevel level, String id, Vec3 position) {
        var dimension = level.dimension().location();
        var pos = BlockPos.containing(position);
        var residence = SpouseResidence.of(level, id);
        if (residence != null && residence.contains(pos)) {
            return new Resident(id, dimension, position, Vec3.atBottomCenterOf(residence.porch()), "",
                    residence.farm().getOwnerUUID(), residence);
        }
        var interiors = PlayerInteriorAllocator.get(level);
        UUID centerOwner = interiors.findCCOwner(pos);
        if (centerOwner != null) {
            Vec3 entrance = NpcRoutePlanner.pointFromConfig(level, "communitycenter_outer", null);
            return new Resident(id, dimension, position, entrance, "community_center", centerOwner, null);
        }
        var farm = FarmAreaResolver.getFarmAt(pos);
        UUID farmOwner = farm == null ? interiors.findGreenhouseOwner(pos) : farm.getOwnerUUID();
        String room = publicRoomAt(pos);
        Vec3 entrance = switch (room) {
            case "" -> null;
            case SEWER -> new Vec3(SewerAccessManager.EXIT_DEST_X,
                    SewerAccessManager.EXIT_DEST_Y, SewerAccessManager.EXIT_DEST_Z);
            case "pam_house" -> Vec3.atBottomCenterOf(PamHouse.STREET_EXIT);
            case "wizard_tower_basement" -> entranceFor(level, "wizard_tower");
            case "casino" -> entranceFor(level, "oasis");
            default -> entranceFor(level, NpcRoutePlanner.fixedInteriorLocationAt(pos));
        };
        return new Resident(id, dimension, position, entrance, room, farmOwner, null);
    }

    private static String publicRoomAt(BlockPos position) {
        if (KrobusUnsealEffectService.isInSewer(position)) return SEWER;
        return InteriorRegionRegistry.fixedInteriorIdAt(position);
    }

    private static @Nullable Vec3 entranceFor(ServerLevel level, String location) {
        Vec3 door = NpcRoutePlanner.outdoorDoorForLocation(level, location);
        return door != null ? door : NpcRoutePlanner.outdoorExitForLocation(level, location);
    }

    static @Nullable Pin project(String id, ResourceLocation dimension, Vec3 actual,
                                 @Nullable Vec3 entrance, boolean sameRoom) {
        boolean atEntrance = entrance != null && !sameRoom;
        Vec3 point = atEntrance ? entrance : actual;
        if (!(Math.abs(point.x) <= 30_000_000 && Math.abs(point.z) <= 30_000_000
                && Math.abs(point.y) <= 20_000_000)) return null;
        return new Pin(id, dimension, point, atEntrance);
    }

    private record Snapshot(int tick, List<Resident> residents) {}

    private record Resident(String id, ResourceLocation dimension, Vec3 position, @Nullable Vec3 entrance,
                            String room, @Nullable UUID farmOwner, @Nullable SpouseResidence home) {}
}
