package com.stardew.craft.festival.desert;

import com.google.gson.Gson;
import com.stardew.craft.festival.FestivalService;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Source action tiles identify stations. Their world positions share the schematic's placement data. */
public final class DesertFestivalMap {
    private record Layout(int[][] stations, int[][] raceX, int[][] raceZ, int[][] globeLamps) {}
    private static final Layout LAYOUT;
    private static final Map<Long, BlockPos> STATIONS = new HashMap<>();

    static {
        try (var stream = DesertFestivalMap.class.getResourceAsStream("/data/stardewcraft/desert_festival/layout.json");
             var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            LAYOUT = new Gson().fromJson(reader, Layout.class);
            for (int[] row : LAYOUT.stations()) {
                STATIONS.put(BlockPos.asLong(row[0], 0, row[1]), new BlockPos(row[2], row[3], row[4]));
            }
        } catch (Exception e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    static final java.util.List<String> RACERS = java.util.List.of("desert_festival_speed_rooster",
            "desert_festival_king_sting", "desert_festival_shoebiscuit", "desert_festival_escar_go", "desert_festival_cactus_crawler");

    public static boolean isRacerModel(String npcId) { return RACERS.contains(npcId); }

    private DesertFestivalMap() {}

    public static boolean isPresent(ServerLevel level) {
        return FestivalService.isPassiveVenuePresent(level, DesertFestivalService.FESTIVAL_ID);
    }

    public static BlockPos tile(int x, int z) {
        return Objects.requireNonNull(STATIONS.get(BlockPos.asLong(x, 0, z)), () -> "Missing Desert Festival tile " + x + "," + z);
    }

    static boolean atCounter(BlockPos hit, int x, int z, int left, int right) {
        BlockPos counter = tile(x, z);
        int dx = hit.getX() - counter.getX();
        int dy = hit.getY() - counter.getY();
        return dx >= -left && dx <= right && hit.getZ() == counter.getZ() && dy >= -1 && dy <= 2;
    }

    static void updateGlobeLamps(ServerLevel level) {
        // Spring NightTiles are applied one hour before full dark (19:00).
        boolean night = com.stardew.craft.time.StardewTimeManager.get().getCurrentTime() >= 19 * 60;
        for (int[] lamp : LAYOUT.globeLamps()) {
            BlockPos pos = new BlockPos(lamp[0], lamp[1], lamp[2]);
            if (!level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof DesertFestivalSceneryBlock)) continue;
            int part = state.getValue(DesertFestivalSceneryBlock.PART);
            int desired = lamp[night ? 4 : 3];
            if (part != desired && (part == lamp[3] || part == lamp[4])) {
                level.setBlockAndUpdate(pos, state.setValue(DesertFestivalSceneryBlock.PART, desired));
            }
        }
    }

    static Vec3 racerPosition(float x, float z, float jump) {
        double wx = interpolate(x / 64.0 - .5, LAYOUT.raceX());
        double wz = interpolate(z / 64.0 - .5, LAYOUT.raceZ());
        return new Vec3(wx + .5, 64 + Math.abs(jump) / 64.0, wz + .5);
    }

    private static double interpolate(double tile, int[][] knots) {
        if (tile <= knots[0][0]) return knots[0][1];
        if (tile >= knots[knots.length - 1][0]) return knots[knots.length - 1][1];
        int i = 1;
        while (i < knots.length - 1 && tile > knots[i][0]) i++;
        int[] a = knots[i - 1], b = knots[i];
        double fraction = (tile - a[0]) / (b[0] - a[0]);
        return a[1] + fraction * (b[1] - a[1]);
    }
}
