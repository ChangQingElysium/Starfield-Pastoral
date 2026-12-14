package com.stardew.craft.gingerisland;

import com.stardew.craft.entity.festival.MoonlightJellyEntity;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import com.stardew.craft.weather.WeatherManager;
import java.util.ArrayList;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** The cavern and the sea above it use separate water surfaces and winter calendars. */
final class CoveMoonlightJellies {
    private static final AABB ROOM = new AABB(233, 46, 1885, 273, 57, 1926);

    private static final AABB SHORE = new AABB(207, 57, 1880, 270, 79, 1930);

    private CoveMoonlightJellies() {}

    static void update(ServerLevel level) {
        var clock = StardewTimeManager.get();
        boolean visible = clock.getCurrentSeason() == 3 && level.players().stream().anyMatch(p -> SoutheastBeachPassage.insideCove(p.blockPosition()))
                && IslandParrotWorks.RESORT.completed(level);
        reconcile(level, BlockPos.ZERO, true, 49, 40, visible);
    }

    /** Instance copy at {@code offset}; the caller resolves the copy's resort state. */
    static void update(ServerLevel level, BlockPos offset, boolean resortCompleted) {
        var clock = StardewTimeManager.get();
        boolean visible = clock.getCurrentSeason() == 3 && resortCompleted && level.players().stream()
                .anyMatch(p -> SoutheastBeachPassage.insideCove(p.blockPosition().subtract(offset)));
        reconcile(level, offset, true, 49, 40, visible);
    }

    static void updateShore(ServerLevel level, BlockPos offset, boolean resortCompleted) {
        var clock = StardewTimeManager.get();
        boolean visible = clock.getCurrentSeason() == 3 && clock.getCurrentTime() >= 20 * 60 && resortCompleted
                && level.players().stream().anyMatch(p -> SoutheastBeachPassage.onSoutheastShore(p.blockPosition().subtract(offset)))
                && !WeatherManager.isRaining(level, MermaidPuzzle.REEF.offset(offset));
        reconcile(level, offset, false, 59, 50, visible);
    }

    static void updateShore(ServerLevel level) {
        var clock = StardewTimeManager.get();
        boolean visible = clock.getCurrentSeason() == 3 && clock.getCurrentTime() >= 20 * 60
                && level.players().stream().anyMatch(p -> SoutheastBeachPassage.onSoutheastShore(p.blockPosition()))
                && IslandParrotWorks.RESORT.completed(level) && !WeatherManager.isRaining(level, MermaidPuzzle.REEF);
        reconcile(level, BlockPos.ZERO, false, 59, 50, visible);
    }

    private static void reconcile(ServerLevel level, BlockPos offset, boolean room, int surfaceY, int attempts, boolean visible) {
        var area = (room ? ROOM : SHORE).move(net.minecraft.world.phys.Vec3.atLowerCornerOf(offset));
        var stale = new ArrayList<>(level.getEntitiesOfClass(MoonlightJellyEntity.class, area,
                jelly -> jelly.coveAnchor() != null && jelly.coveAnchor().getY() == surfaceY + offset.getY()));
        if (visible) {
            int day = StardewTimeManager.get().getAbsoluteDay();
            var random = StardewDeterministicRandom.createFromDoubles(day, level.getSeed(), -24917, 0, 0);
            var occupied = new ArrayList<BlockPos>();
            for (int attempt = 0; attempt < attempts; attempt++) {
                int x = random.nextInt((int) area.getXsize());
                int z = random.nextInt((int) area.getZsize());
                if (room && x < 30 && z < 15) continue;
                var pos = new BlockPos((int) area.minX + x, surfaceY + offset.getY(), (int) area.minZ + z);
                if (!openWater(level, pos) || occupied.stream().anyMatch(other -> other.distSqr(pos) <= 4)) continue;
                occupied.add(pos);
                // A late-loading shore chunk must not shift the rest of the day's candidate cells.
                var forms = room ? random : StardewDeterministicRandom.createFromDoubles(
                        day, level.getSeed(), -24917, pos.getX(), pos.getZ());
                boolean small = forms.nextDouble() < .2;
                boolean green = forms.nextDouble() < .01;
                if (small && green) continue; // This combination selects empty frames on Maps/Festivals.
                if (stale.removeIf(j -> pos.equals(j.coveAnchor()) && j.coveDay() == day && j.small() == small && j.green() == green)) continue;
                var jelly = new MoonlightJellyEntity(level, pos.getX() + .5, pos.getY(), pos.getZ() + .5);
                jelly.setCoveDrift(pos, day, small, green, new Random(level.getSeed() ^ pos.asLong() ^ ((long) day << 32)));
                level.addFreshEntity(jelly);
            }
        }
        stale.forEach(MoonlightJellyEntity::discard);
    }

    private static boolean openWater(ServerLevel level, BlockPos surface) {
        // FishingRod.distanceToLand returns the radius of the first land ring minus one.
        if (!level.hasChunksAt(surface.offset(-2, -1, -2), surface.offset(2, 1, 2))
                || !level.getBlockState(surface.below()).is(Blocks.WATER)) return false;
        for (var p : BlockPos.betweenClosed(surface.offset(-2, 0, -2), surface.offset(2, 0, 2))) {
            if (!level.getBlockState(p).is(Blocks.WATER)) return false;
        }
        return level.isEmptyBlock(surface.above());
    }
}
