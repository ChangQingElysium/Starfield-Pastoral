package com.stardew.craft.festival;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import static com.stardew.craft.festival.FestivalNpcActorRuntime.*;

final class IceFestivalForest {
    private static final IceFestivalForest ODD = new IceFestivalForest("odd");
    private static final IceFestivalForest EVEN = new IceFestivalForest("even");

    record MapTree(String species, BlockPos root, List<BlockPos> members) {}
    final List<MapTree> trees = new ArrayList<>();
    final BlockPos merchant;
    final List<BlockPos> clearance = new ArrayList<>();
    private final List<Vec3> farmers = new ArrayList<>();
    private final Set<BlockPos> holes = new HashSet<>();
    final Map<String, ActorDefinition> gathering;
    final Map<String, ActorDefinition> audience;
    final Map<String, ActorDefinition> competition;

    static IceFestivalForest current() {
        return forYear(StardewTimeManager.get().getCurrentYear());
    }

    static IceFestivalForest forYear(int year) {
        return year % 2 == 0 ? EVEN : ODD;
    }

    private IceFestivalForest(String year) {
        String path = "/data/stardewcraft/ice_festival/forest_" + year + ".json";
        try (var stream = IceFestivalForest.class.getResourceAsStream(path);
             var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            var d = JsonParser.parseReader(reader).getAsJsonObject();
            var m = d.getAsJsonArray("merchant");
            merchant = new BlockPos(m.get(0).getAsInt(),m.get(1).getAsInt(),m.get(2).getAsInt());
            for (var e : d.getAsJsonArray("clearance")) {
                var p = e.getAsJsonArray();
                clearance.add(new BlockPos(p.get(0).getAsInt(), p.get(1).getAsInt(), p.get(2).getAsInt()));
            }
            for (var e : d.getAsJsonArray("holes")) {
                var p = e.getAsJsonArray();
                holes.add(new BlockPos(p.get(0).getAsInt(),63,p.get(1).getAsInt()));
            }
            for (var e : d.getAsJsonArray("farmers")) {
                var p = e.getAsJsonArray();
                farmers.add(new Vec3(p.get(0).getAsDouble()+.5,p.get(1).getAsDouble(),p.get(2).getAsDouble()+.5));
            }
            for (var item : d.getAsJsonArray("trees")) {
                var tree = item.getAsJsonObject();
                var root = tree.getAsJsonArray("root");
                var cells = new ArrayList<BlockPos>();
                for (var row : tree.getAsJsonArray("rows")) {
                    var span = row.getAsJsonArray();
                    for (int x = span.get(2).getAsInt(); x <= span.get(3).getAsInt(); x++)
                        cells.add(new BlockPos(x, span.get(0).getAsInt(), span.get(1).getAsInt()));
                }
                trees.add(new MapTree(tree.get("species").getAsString(),
                        new BlockPos(root.get(0).getAsInt(),root.get(1).getAsInt(),root.get(2).getAsInt()),cells));
            }
            gathering = roster(d.getAsJsonObject("gathering"),true);
            audience = roster(d.getAsJsonObject("contest"),false);
            competition = roster(d.getAsJsonObject("contest"),true);
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot load Festival of Ice forest " + path, ex);
        }
    }

    Vec3 farmer(int slot) {
        if (slot < farmers.size()) return farmers.get(Math.max(0,slot));
        // Vanilla warpFarmers uses 'left 73 37' for the extra row.
        return new Vec3(-107.5 - (slot - farmers.size()) % 5,64,59.5 - (slot - farmers.size()) / 5);
    }

    boolean isHole(BlockPos water) {
        return water != null && holes.contains(new BlockPos(water.getX(),63,water.getZ()))
                && Math.abs(water.getY()-63)<=1;
    }

    private static Map<String,ActorDefinition> roster(JsonObject records, boolean followRoutes) {
        var actors = new ArrayList<ActorDefinition>();
        for (var entry : records.entrySet()) {
            var r = entry.getValue().getAsJsonObject();
            var points = new ArrayList<Waypoint>();
            for (var element : r.getAsJsonArray("points")) {
                var p = element.getAsJsonArray();
                points.add(point(p.get(0).getAsDouble(),p.get(1).getAsDouble(),p.get(2).getAsDouble(),
                        p.get(3).getAsString().charAt(0)).pauseFor(p.get(4).getAsInt()));
                if (!followRoutes) break;
            }
            actors.add(route(entry.getKey(),r.get("loop").getAsBoolean(),0,points.toArray(Waypoint[]::new)));
        }
        return actorMap(actors);
    }
}
