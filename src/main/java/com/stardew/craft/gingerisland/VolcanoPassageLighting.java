package com.stardew.craft.gingerisland;

import com.google.gson.JsonParser;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.mine.MineLampBlock;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.StreamSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Sparse, reversible changes in the authored stair surrounds and high cave air. */
final class VolcanoPassageLighting {
    private record Cell(BlockPos offset, BlockState before, BlockState after) {}
    private static final Map<String,List<Cell>> PLANS = load();

    private static Map<String,List<Cell>> load() {
        var plans = new HashMap<String,List<Cell>>();
        try (var stream = VolcanoPassageLighting.class.getResourceAsStream(
                "/data/stardewcraft/ginger_island/volcano_passage_lights.json");
             var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            var rock = GingerIslandBlocks.get("ginger_volcano_wall").defaultBlockState();
            JsonParser.parseReader(reader).getAsJsonObject().entrySet().forEach(entry -> {
                var cells = StreamSupport.stream(entry.getValue().getAsJsonArray().spliterator(),false).map(raw -> {
                    var v = raw.getAsJsonArray();
                    var pos = new BlockPos(v.get(0).getAsInt(),v.get(1).getAsInt(),v.get(2).getAsInt());
                    var before = v.get(3).getAsInt() != 0 ? rock : Blocks.AIR.defaultBlockState();
                    var key = v.get(4).getAsString();
                    var after = switch (key) {
                        case "air" -> Blocks.AIR.defaultBlockState();
                        case "brick" -> GingerIslandBlocks.get("ginger_dwarf_brick").defaultBlockState();
                        case "cap" -> GingerIslandBlocks.get("ginger_dwarf_capstone").defaultBlockState();
                        case "gold" -> GingerIslandBlocks.get("ginger_north_cliff_block").defaultBlockState();
                        case "lamp_s","lamp_n" -> ModBlocks.MINE_LAMP.get().defaultBlockState()
                                .setValue(MineLampBlock.FACING,key.equals("lamp_s") ? Direction.SOUTH : Direction.NORTH)
                                .setValue(MineLampBlock.THEME,MineLampBlock.Theme.LAVA);
                        case "ambient" -> Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL,12);
                        default -> throw new IllegalArgumentException(key);
                    };
                    return new Cell(pos,before,after);
                }).toList();
                plans.put(entry.getKey(),cells);
            });
            return Map.copyOf(plans);
        } catch (Exception e) { throw new IllegalStateException("Reading volcano passage lighting",e); }
    }

    static boolean apply(ServerLevel level, BlockPos origin, String plan) {
        var cells = PLANS.get(VolcanoDailyPieces.baseName(plan));
        var chunks = new HashSet<Long>();
        for (var cell : cells) {
            var p = origin.offset(VolcanoDailyPieces.orient(cell.offset,VolcanoDailyPieces.mirrored(plan)));
            if (chunks.add(net.minecraft.world.level.ChunkPos.asLong(p)) && !VolcanoEntranceInstallation.requestChunk(level,p)) return false;
        }
        for (var cell : cells) {
            var p = origin.offset(VolcanoDailyPieces.orient(cell.offset,VolcanoDailyPieces.mirrored(plan)));
            if (level.getBlockState(p) != cell.before || level.getBlockEntity(p) != null) continue;
            level.setBlock(p,cell.after,net.minecraft.world.level.block.Block.UPDATE_CLIENTS
                    | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
        }
        return true;
    }

    static Map<BlockPos,BlockState> replacements(String plan) {
        var states = new HashMap<BlockPos,BlockState>();
        for (var cell : PLANS.get(VolcanoDailyPieces.baseName(plan))) states.put(VolcanoDailyPieces.orient(cell.offset,VolcanoDailyPieces.mirrored(plan)),cell.after);
        return states;
    }
}
