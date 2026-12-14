package com.stardew.craft.review;

import com.google.gson.Gson;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.data.event.GatherDataEvent;

/** Run in a development data-generator snapshot to refresh the panel's north-facing placement layouts. */
@EventBusSubscriber(modid="stardewcraft", bus=EventBusSubscriber.Bus.MOD)
public final class ExportCells {
    record Cell(int x, int y, int z, Map<String,String> state) {}
    static <T extends Comparable<T>> String value(BlockState s, Property<T> prop) {
        return prop.getName(s.getValue(prop));
    }
    @SubscribeEvent
    public static void export(GatherDataEvent event) throws IOException {
        var target = System.getProperty("review.cells");
        if (target == null) return;
        var layouts = new TreeMap<String,List<?>>();
        for (var id : BuiltInRegistries.BLOCK.keySet()) {
            if (!id.getNamespace().equals("stardewcraft")) continue;
            if (!(BuiltInRegistries.BLOCK.get(id) instanceof MapDecorStaticBlock block)) continue;
            var root = block.defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.NORTH);
            if (root.getProperties().stream().noneMatch(p -> p.getName().equals("cell"))) continue;
            var list = new ArrayList<Cell>();
            for (var offset : block.placementPositions(BlockPos.ZERO,Direction.NORTH)) {
                var state = block.displayStateAt(root,offset);
                var values = new TreeMap<String,String>();
                for (var prop : state.getProperties()) values.put(prop.getName(),value(state,prop));
                list.add(new Cell(offset.getX(),offset.getY(),offset.getZ(),values));
            }
            if (list.size() < 2) continue;
            var base = list.stream().filter(c -> c.x()==0 && c.y()==0 && c.z()==0).findFirst().orElseThrow().state();
            var cells = new ArrayList<List<?>>();
            for (var cell : list) {
                var changes = new TreeMap<>(cell.state());
                changes.entrySet().removeIf(e -> e.getValue().equals(base.get(e.getKey())));
                cells.add(List.of(cell.x(),cell.y(),cell.z(),changes));
            }
            layouts.put(id.getPath(),List.of(base,cells));
        }
        Files.writeString(Path.of(target), new Gson().toJson(layouts));
    }
}
