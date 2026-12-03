package com.stardew.craft.gingerisland;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.core.ModDimensions;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.PistonEvent;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class FieldSurveySites {
    static final int FLOWERS = 22;
    static final int STARFISH = 18;
    private static final Map<ChunkPos, List<Site>> CHUNKS = load();

    private record Site(BlockPos local, boolean flower, ResourceLocation support) {
        BlockState state() {
            if (flower) return GingerIslandBlocks.get("ginger_island_counting_purple_flowers").defaultBlockState();
            return GingerIslandBlocks.get("ginger_island_starfish_gold").defaultBlockState()
                    .setValue(GingerIslandStateDecorBlock.VARIANT, 1);
        }
    }

    private static Map<ChunkPos, List<Site>> load() {
        var chunks = new HashMap<ChunkPos, List<Site>>();
        var positions = new HashSet<BlockPos>();
        var sourceTiles = new HashSet<String>();
        int flowers = 0;
        String path = "/data/stardewcraft/island_sites/field_survey.csv";
        try (var reader = new BufferedReader(new InputStreamReader(
                Objects.requireNonNull(FieldSurveySites.class.getResourceAsStream(path)), StandardCharsets.UTF_8))) {
            reader.readLine();
            for (String row; (row = reader.readLine()) != null;) {
                var cell = row.split(",");
                var pos = new BlockPos(Integer.parseInt(cell[4]), Integer.parseInt(cell[5]), Integer.parseInt(cell[6]));
                if (!positions.add(pos) || !sourceTiles.add(String.join("/",cell[0],cell[1],cell[2],cell[3])))
                    throw new IllegalStateException("Duplicate survey landmark: " + row);
                boolean flower = switch (cell[1]) {
                    case "flower" -> true;
                    case "starfish" -> false;
                    default -> throw new IllegalStateException("Unknown survey landmark: " + row);
                };
                if (flower) flowers++;
                chunks.computeIfAbsent(new ChunkPos(pos), ignored -> new ArrayList<>())
                        .add(new Site(pos, flower, new ResourceLocation(cell[7])));
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Reading island survey positions", ex);
        }
        if (flowers != FLOWERS || positions.size() - flowers != STARFISH)
            throw new IllegalStateException("Island survey landmarks disagree with the board");
        return chunks;
    }

    private static boolean island(ServerLevel level) {
        return level.dimension() == ModDimensions.STARDEW_VALLEY || level.dimension() == IslandInstanceSlots.DIMENSION;
    }

    @SubscribeEvent
    public static void chunkLoaded(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !island(level)
                || !(event.getChunk() instanceof LevelChunk chunk)) return;
        var cp = chunk.getPos();
        var origin = cp.getWorldPosition();
        var offset = IslandInstanceSlots.translation(level, origin);
        var sites = CHUNKS.get(new ChunkPos(origin.subtract(offset)));
        if (sites == null) return;
        // Loading runs before the chunk is available to neighbour updates. Publish on the server thread afterwards.
        level.getServer().tell(new TickTask(level.getServer().getTickCount(), () -> {
            if (level.getChunkSource().getChunkNow(cp.x, cp.z) != chunk) return;
            for (var site : sites) {
                var pos = site.local.offset(offset);
                if (chunk.getBlockState(pos).isAir()
                        && BuiltInRegistries.BLOCK.getKey(chunk.getBlockState(pos.below()).getBlock()).equals(site.support))
                    level.setBlock(pos, site.state(), Block.UPDATE_CLIENTS);
            }
        }));
    }

    private static boolean landmark(ServerLevel level, BlockPos pos) {
        var delta = IslandInstanceSlots.translation(level, pos);
        var local = pos.subtract(delta);
        var sites = CHUNKS.get(new ChunkPos(local));
        if (sites == null) return false;
        for (var site : sites)
            if ((site.local.equals(local) || site.local.equals(local.above()))
                    && level.getBlockState(site.local.offset(delta)) == site.state())
                return true;
        return false;
    }

    @SubscribeEvent
    public static void breaking(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level && island(level) && landmark(level, event.getPos()))
            event.setCanceled(true);
    }

    @SubscribeEvent
    public static void explosion(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level && island(level))
            event.getAffectedBlocks().removeIf(pos -> landmark(level, pos));
    }

    @SubscribeEvent
    public static void piston(PistonEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !island(level)) return;
        if (!IslandClimate.contains(level.dimension(), event.getPos())) return;
        var movement = event.getStructureHelper();
        if (movement == null || !movement.resolve()) return;
        if (movement.getToPush().stream().anyMatch(pos -> landmark(level, pos))
                || movement.getToDestroy().stream().anyMatch(pos -> landmark(level, pos)))
            event.setCanceled(true);
    }

    private FieldSurveySites() {}
}
