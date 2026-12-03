package com.stardew.craft.festival;

import com.stardew.craft.festival.nightmarket.SubmarineVoyage;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Two real rock shelves enter the bow and pilot windows at different times in Submarine.cs. */
public final class SubmarineReef {
    public record Cell(BlockPos pos, BlockState state, boolean pilot) {}
    public static final List<Cell> CELLS = read();
    private static final Map<ServerLevel,Integer> STAGES = new WeakHashMap<>();
    private static List<Cell> read() {
        var source = SubmarineReef.class.getResourceAsStream("/data/stardewcraft/structures/festivals/submarine_reef.json");
        try (var reader = new InputStreamReader(java.util.Objects.requireNonNull(source), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonArray().asList().stream().map(v -> {
                var a = v.getAsJsonArray();
                return new Cell(new BlockPos(a.get(0).getAsInt(),a.get(1).getAsInt(),a.get(2).getAsInt()),
                        SchematicSnapshot.parseBlockState(a.get(3).getAsString()),a.get(4).getAsBoolean());
            }).toList();
        } catch (java.io.IOException ex) { throw new IllegalStateException("Cannot read submarine reef", ex); }
    }

    public static double height(SubmarineVoyage voyage, double tick, boolean pilot) {
        if (voyage.docked()) return 0;
        double age = tick - voyage.startedAt();
        // In the source one pixel of motion per frame covers 104 or 136 pixels at 60 Hz.
        double rise = pilot ? 136 : 104;
        return com.stardew.craft.port.PortJava.clamp(voyage.returning() ? 1-age*6/rise : (age-SubmarineVoyage.TRAVEL_TICKS)*3/rise,0,1);
    }

    public static void sync(ServerLevel level, SubmarineVoyage voyage) {
        int next = (height(voyage, level.getGameTime(),false)>=1 ? 1 : 0) |
                (height(voyage, level.getGameTime(),true)>=1 ? 2 : 0);
        if (STAGES.getOrDefault(level,-1)!=next) set(level,next);
    }

    public static void restore(ServerLevel level) {
        set(level,3);
        STAGES.remove(level);
    }

    private static void set(ServerLevel level, int stage) {
        for (var cell : CELLS) {
            var current = level.getBlockState(cell.pos());
            var target = (stage & (cell.pilot() ? 2 : 1))!=0 ? cell.state() : Blocks.WATER.defaultBlockState();
            if (current!=target && (current.is(Blocks.WATER) || current.is(cell.state().getBlock()))) {
                level.setBlock(cell.pos(),target,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        STAGES.put(level,stage);
    }
    private SubmarineReef() {}
}
