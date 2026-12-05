package com.stardew.craft.farm;

import com.stardew.craft.animal.runtime.LivestockHomes;
import com.stardew.craft.blockentity.WickedStatueBlockEntity;
import com.stardew.craft.building.runtime.BuildingRecord;
import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.building.runtime.PrefabDefinitions;
import com.stardew.craft.player.PlayerDataManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.phys.Vec3;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** One authoritative roll per farm. Viewers can replay the film without repeating its effect. */
public final class WitchNight extends SavedData {
    public static final String EVENT = "witch_night";
    public static final String GOLD = "golden_witch_night";

    public static boolean isScene(String id) {
        return EVENT.equals(id) || GOLD.equals(id);
    }

    /** Prefer a front three-quarter view. Raise or turn the camera around obstructions
     * without changing trees, neighboring buildings or the real roof. */
    public static BlockPos camera(ServerLevel level, BlockPos roof, Direction front) {
        BlockPos best = roof.relative(front, 17).above(12);
        int bestScore = -1;
        for (var side : new Direction[]{front, front.getClockWise(), front.getCounterClockWise(), front.getOpposite()}) {
            for (int height : new int[]{10, 15, 20}) {
                for (int offset : new int[]{5, -5, 0}) {
                    var lens = roof.relative(side, 17).relative(side.getClockWise(), offset).above(height);
                    int score = side == front ? 2 : 0;
                    for (int x : new int[]{-5, 0, 5}) {
                        for (int y : new int[]{-5, 0, 3}) {
                            var target = roof.relative(side, 6).relative(side.getClockWise(), x).above(y);
                            var start = Vec3.atBottomCenterOf(lens);
                            var end = Vec3.atCenterOf(target);
                            boolean clear = true;
                            for (int step = 0; step < 30; step++) {
                                var pos = BlockPos.containing(start.lerp(end, step / 32.0));
                                if (!level.getBlockState(pos).isAir()) {
                                    clear = false;
                                    break;
                                }
                            }
                            if (clear) score++;
                        }
                    }
                    if (score > bestScore) {
                        bestScore = score;
                        best = lens;
                    }
                    if (score == 11) return best;
                }
            }
        }
        return best;
    }

    public record Visit(int day, boolean pending, UUID building, boolean golden) {}
    private final Map<UUID, Visit> visits = new HashMap<>();

    public static WitchNight get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(WitchNight::new, WitchNight::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(WitchNight::new, WitchNight::load)),
                "stardew_witch_night");
    }

    public Visit visit(UUID farm, int day) {
        var visit = visits.get(farm);
        return visit != null && visit.day() == day ? visit : null;
    }

    public enum Night { FREE, RESERVED, WITCH }

    /** Utility.pickFarmEvent, after weddings and world repairs. Keep the pantry draw
     * even after the tree has fallen, or all subsequent rolls shift by one. */
    public Night schedule(ServerLevel level, FarmInstance farm, int day, java.util.List<UUID> online) {
        if (day == 31 || com.stardew.craft.forest.RaccoonStump.settleNight(level, farm, day))
            return Night.RESERVED;
        var owner = PlayerDataManager.getPlayerData(farm.getOwnerUUID());
        if (qiPlane(level, farm, day, online)) return Night.RESERVED;
        var random = StardewDeterministicRandom.create(day, level.getServer().overworld().getSeed() / 2, 0);
        for (int i = 0; i < 10; i++) random.nextDouble();
        if (owner.hasMailFlag("ccPantry")) random.nextDouble();
        double fairy = random.nextDouble();
        if ((day - 1) % 112 < 84 && (day - 1) % 28 != 0
                && (fairy < .01 || fairy < .017 && hasFairyRose(level, farm))) return Night.RESERVED;
        if (day <= 20 || random.nextDouble() >= .01) return Night.FREE;
        var buildings = BuildingWorldData.get(level.getServer());
        if (buildings.all().stream().noneMatch(home -> home.farmId().equals(farm.getInstanceId())
                && (coop(home) || buildings.hutch(home.id()) != null))) return Night.FREE;
        queue(farm.getInstanceId(), day);
        return Night.WITCH;
    }

    private static boolean qiPlane(ServerLevel level, FarmInstance farm, int day, java.util.List<UUID> online) {
        if (online.isEmpty()) return farm.qiPlaneDay() == day;
        var owner = PlayerDataManager.getPlayerData(farm.getOwnerUUID());
        boolean first = farm.qiPlaneDay() == 0 && !owner.hasMailFlag("sawQiPlane");
        if (first && day <= 50 && online.stream().noneMatch(id ->
                PlayerDataManager.getPlayerData(id).hasMailFlag("gotFirstBillboardPrizeTicket"))) return false;
        // Existing mystery-box consumers read individual flags. Catch up returning
        // farmhands without taking another night from the farm.
        for (var id : online) {
            var data = PlayerDataManager.getPlayerData(id);
            if (data.hasMailFlag("sawQiPlane")) continue;
            data.addMailFlag("sawQiPlane");
            var player = level.getServer().getPlayerList().getPlayer(id);
            if (player != null) player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                    "stardewcraft.night.mystery_boxes"));
        }
        owner.addMailFlag("sawQiPlane");
        if (first) {
            farm.recordQiPlane(day);
            FarmInstanceRegistry.get(level.getServer()).setDirty();
        }
        return farm.qiPlaneDay() == day;
    }

    private static boolean hasFairyRose(ServerLevel level, FarmInstance farm) {
        for (var crop : com.stardew.craft.manager.CropGrowthManager.get(level).getAllCropPositions()) {
            if (!crop.dimension().equals(level.dimension()) || !farm.contains(crop.pos())) continue;
            var state = level.getBlockState(crop.pos());
            if (state.getBlock() instanceof com.stardew.craft.block.crop.FairyRoseCropBlock rose
                    && rose.isReadyForFarmComputer(level, crop.pos(), state)) return true;
        }
        return false;
    }

    void queue(UUID farm, int day) {
        if (visit(farm, day) != null) return;
        visits.put(farm, new Visit(day, true, null, false));
        setDirty();
    }

    private static boolean coop(BuildingRecord home) {
        return home.family().equals(PrefabDefinitions.COOP) && home.tier() >= 2 && LivestockHomes.accepts(home);
    }

    private static boolean warded(ServerLevel level, SlimeHutchRoom room) {
        var bounds = room.bounds();
        for (var pos : BlockPos.betweenClosed(bounds.min(), bounds.maxInclusive()))
            if (level.getBlockEntity(pos) instanceof WickedStatueBlockEntity) return true;
        return false;
    }

    void settle(ServerLevel level) {
        for (var row : visits.entrySet()) {
            if (!row.getValue().pending()) continue;
            var farm = FarmInstanceRegistry.get(level.getServer()).getFarmByInstanceId(row.getKey());
            int day = row.getValue().day();
            var result = farm == null ? new Visit(day, false, null, false) : select(level, farm, day);
            if (result == null) continue;
            row.setValue(result);
            setDirty();
        }
    }

    // A null result means entity loading is still in progress. Restart the deterministic
    // stream on retry so chunk order cannot change the winning building.
    private Visit select(ServerLevel level, FarmInstance farm, int day) {
        var buildings = BuildingWorldData.get(level.getServer());
        var homes = buildings.all().stream().filter(b -> b.farmId().equals(farm.getInstanceId())
                && b.dimension().equals(level.dimension().location())).toList();
        var random = StardewDeterministicRandom.create(level.getServer().overworld().getSeed(), day, 0);
        boolean eternal = PlayerDataManager.getPlayerData(farm.getOwnerUUID()).hasMailFlag("Farm_Eternal");
        boolean golden = false;
        // Request the whole candidate set together. Serial loading can let early
        // tickets expire before the final building becomes available.
        boolean ready = true;
        for (var home : homes) {
            var room = buildings.hutch(home.id());
            if (room != null && room.ready() && home.phase() == BuildingRecord.Phase.READY) {
                ready &= room.lastDay() >= day;
                ready &= SlimeIncubation.loaded(level, room.bounds().min(), room.bounds().maxInclusive());
            } else if (coop(home)) {
                var bounds = LivestockHomes.bounds(home);
                ready &= SlimeIncubation.loaded(level, bounds.min(), bounds.maxInclusive());
            }
        }
        if (!ready) return null;
        BuildingRecord target = null;
        for (var home : homes) {
            if (!coop(home) || LivestockHomes.suspended(buildings, home)) continue;
            if (!LivestockHomes.hasWitchSpace(level, home) || random.nextDouble() >= .8) continue;
            target = home;
            if (eternal && random.nextDouble() < .6) golden = true;
        }
        if (target == null) {
            for (var home : homes) {
                var room = buildings.hutch(home.id());
                if (room == null || !room.ready() || home.phase() != BuildingRecord.Phase.READY) continue;
                if (!room.residents(level).isEmpty() && random.nextDouble() < .5 && !warded(level, room))
                    target = home;
            }
        }
        if (target == null) return new Visit(day, false, null, false);

        // WitchEvent.tickUpdate consumes two draws per spark before makeChangesToLocation.
        for (int i = 0; i < 75; i++) {
            random.nextDouble();
            random.nextInt(200);
        }
        var room = buildings.hutch(target.id());
        if (room != null) {
            var slimes = room.residents(level).stream().sorted(Comparator.comparing(s -> s.getUUID())).toList();
            for (var slime : slimes) {
                int red = 40 + random.nextInt(10);
                int green = 40 + random.nextInt(10);
                int blue = 40 + random.nextInt(10);
                slime.applyWitchColor(red << 16 | green << 8 | blue);
            }
        } else {
            var id = UUID.nameUUIDFromBytes(("witch/" + target.id() + "/" + day).getBytes(StandardCharsets.UTF_8));
            LivestockHomes.placeWitchEgg(level, target, id, golden, random);
        }
        return new Visit(day, false, target.id(), golden);
    }

    @Override public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
        visits.forEach((farm, visit) -> {
            var row = new CompoundTag();
            row.putInt("Day", visit.day());
            row.putBoolean("Pending", visit.pending());
            row.putBoolean("Golden", visit.golden());
            if (visit.building() != null) row.putUUID("Building", visit.building());
            tag.put(farm.toString(), row);
        });
        return tag;
    }

    private static WitchNight load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new WitchNight();
        for (String key : tag.getAllKeys()) {
            var row = tag.getCompound(key);
            data.visits.put(UUID.fromString(key), new Visit(row.getInt("Day"), row.getBoolean("Pending"),
                    row.hasUUID("Building") ? row.getUUID("Building") : null, row.getBoolean("Golden")));
        }
        return data;
    }
}
