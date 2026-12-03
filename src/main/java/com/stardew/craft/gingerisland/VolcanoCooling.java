package com.stardew.craft.gingerisland;

import net.minecraft.core.BlockPos;
import com.stardew.craft.sound.ModSounds;
import com.stardew.craft.weather.ModParticles;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/** VolcanoDungeon.performToolAction/CoolLava: watering makes shared, walkable surface stones.
 * Ordinary-world lava and the fifth floor's water refill pool are unaffected.
 */
public final class VolcanoCooling {
    private static final TagKey<Biome> BIOMES = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath("stardewcraft", "volcano_cooling"));
    private record FireballSound(BlockPos pos, long due) {}
    private static final java.util.Map<ServerLevel,java.util.ArrayDeque<FireballSound>> fireballSounds = new java.util.WeakHashMap<>();
    private static final Map<ServerLevel, SteamBatch> batches = new WeakHashMap<>();
    private static final class SteamBatch {
        long tick = Long.MIN_VALUE;
        final Map<Integer, Integer> counts = new HashMap<>();
    }
    private VolcanoCooling() {}

    private static void coolingSound(ServerLevel level, BlockPos surface, CooledLavaBlock stones) {
        var batch = batches.computeIfAbsent(level, unused -> new SteamBatch());
        long now = level.getGameTime();
        if (batch.tick != now) {
            batch.tick = now;
            batch.counts.clear();
        }
        int floor = VolcanoPassages.floorAt(level, surface);
        int slot = batch.counts.getOrDefault(floor, 0);
        if (slot >= 3) return;
        batch.counts.put(floor, slot + 1);
        if (slot == 0) playSteam(level, surface);
        else level.scheduleTick(surface, stones, slot * 6);
    }

    static void playSteam(ServerLevel level, BlockPos surface) {
        level.playSound(null, surface, ModSounds.STEAM.get(), SoundSource.BLOCKS, .8F, 1);
    }

    public static boolean canCool(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(Blocks.LAVA) && level.getFluidState(pos).isSource()
                && level.isEmptyBlock(pos.above()) && isCoolingFloor(level, pos);
    }

    public static boolean isSummitLavaSurface(Level level, BlockPos pos) {
        return VolcanoPassages.calderaAt(level, pos) && VolcanoSummit.contains(level, pos)
                && level.getBlockState(pos).is(Blocks.LAVA) && level.isEmptyBlock(pos.above());
    }
    public static boolean acceptsWater(Level level, BlockPos pos) {
        return canCool(level,pos) || isSummitLavaSurface(level,pos);
    }
    public static boolean water(Level level,BlockPos pos) {
        if (!isSummitLavaSurface(level,pos)) return cool(level,pos);
        if (level instanceof ServerLevel server) {
            double surface = pos.getY() + server.getFluidState(pos).getHeight(server, pos);
            server.sendParticles(com.stardew.craft.weather.ModParticles.CALDERA_SPLASH.get(),
                    pos.getX() + .5, surface, pos.getZ() + .5, 0, 0, 0, 0, 0);
            fireballSounds.computeIfAbsent(server, key -> new java.util.ArrayDeque<>())
                    .addLast(new FireballSound(pos.immutable(), server.getGameTime() + 4));
            server.playSound(null,pos,com.stardew.craft.sound.ModSounds.STEAM.get(),SoundSource.BLOCKS,.8F,1);
        }
        return true;
    }
    static void tickSteam(ServerLevel level) {
        var sounds = fireballSounds.get(level);
        if (sounds == null) return;
        while (!sounds.isEmpty() && sounds.peekFirst().due() <= level.getGameTime()) {
            var pos = sounds.removeFirst().pos();
            if (level.hasChunkAt(pos)) level.playSound(null, pos, com.stardew.craft.sound.ModSounds.FIREBALL.get(), SoundSource.BLOCKS, .7F, 1);
        }
        if (sounds.isEmpty()) fireballSounds.remove(level);
    }

    private static boolean isCoolingFloor(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server) {
            int floor = VolcanoPassages.floorAt(server, pos);
            if (floor >= 0) return floor <= 9 && floor != 5;
        }
        if (level.isClientSide && VolcanoPassages.portalWorld(level)) {
            var local = pos.subtract(IslandInstanceSlots.translation(level,pos));
            if (VolcanoPassages.inside(local, VolcanoPassages.ZERO)) return true;
            var room = VolcanoFloorRooms.at(local);
            if (room != null) return room != VolcanoFloorRooms.SUPPLY;
        }
        var locations = com.stardew.craft.api.v1.world.StardewLocations.hierarchy(level.dimension().location(), pos);
        if (locations.isEmpty()) return level.getBiome(pos).is(BIOMES);
        // Caldera only produces steam; the fifth floor is the watering-can refill room.
        var dungeon = locations.stream().filter(com.stardew.craft.mining.IslandStoneRewards::isVolcano).findFirst();
        if (dungeon.isEmpty()) return false;
        var floor = dungeon.get().property(IslandContext.VOLCANO_FLOOR);
        if (floor.isEmpty()) return true;
        try {
            int index = Integer.parseInt(floor.get());
            return index >= 0 && index <= 9 && index != 5;
        } catch (NumberFormatException invalid) { return false; }
    }

    public static boolean cool(Level level, BlockPos pos) {
        if (!canCool(level, pos)) return false;
        if (level instanceof ServerLevel server) {
            var stones = (CooledLavaBlock) GingerIslandBlocks.get("ginger_volcano_cooled_lava");
            // Flag 3 sends the authoritative state to visitors and updates all four edge masks.
            if (!server.setBlock(pos.above(), stones.connected(server, pos.above(), true), 3)) return false;
            var surface = pos.above();
            VolcanoPassages.recordCooledTile(server, surface);
            server.sendParticles(ModParticles.VOLCANO_COOLING_STEAM.get(), pos.getX() + .5, surface.getY() + .0625,
                    pos.getZ() + .5, 0, 0, 0, 0, 0);
            coolingSound(server, surface, stones);
        }
        return true;
    }
}
