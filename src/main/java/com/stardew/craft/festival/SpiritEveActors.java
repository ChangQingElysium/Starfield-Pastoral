package com.stardew.craft.festival;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.stardew.craft.entity.ModEntities;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

import static com.stardew.craft.festival.FestivalNpcActorRuntime.*;

/** Authored stations and advancedMove loops from the two fall27 temporary town maps. */
final class SpiritEveActors {
    record Exhibit(Supplier<? extends EntityType<? extends Mob>> type, List<Waypoint> path) {}

    private static final Map<String, ActorDefinition> ODD = residents("odd");
    private static final Map<String, ActorDefinition> EVEN = residents("even");
    private static final List<Exhibit> FIRST = exhibits("odd");
    private static final List<Exhibit> SECOND = exhibits("even");

    private SpiritEveActors() {}

    static Map<String, ActorDefinition> residents(boolean even, boolean leoMoved) {
        var residents = new java.util.LinkedHashMap<>(even ? EVEN : ODD);
        if (!leoMoved) residents.remove("leo");
        return residents;
    }

    static List<Exhibit> exhibits(boolean even) {
        return even ? SECOND : FIRST;
    }

    private static com.google.gson.JsonElement load(String name) {
        var stream = SpiritEveActors.class.getResourceAsStream("/data/stardewcraft/spirit_eve/" + name + ".json");
        try (var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader);
        } catch (Exception ex) {
            throw new IllegalStateException("Invalid Spirit's Eve actor file " + name, ex);
        }
    }

    private static Map<String, ActorDefinition> residents(String year) {
        List<ActorDefinition> definitions = new ArrayList<>();
        for (var actor : load("actors_" + year).getAsJsonObject().entrySet()) {
            var path = points(actor.getValue().getAsJsonArray());
            definitions.add(path.size() == 1 ? actor(actor.getKey(), com.stardew.craft.port.PortJava.getFirst(path))
                    : route(actor.getKey(), path.toArray(Waypoint[]::new)));
        }
        return actorMap(definitions);
    }

    private static List<Exhibit> exhibits(String year) {
        List<Exhibit> exhibits = new ArrayList<>();
        for (var entry : load("exhibits_" + year).getAsJsonArray()) {
            JsonObject object = entry.getAsJsonObject();
            Supplier<? extends EntityType<? extends Mob>> type = switch (object.get("type").getAsString()) {
                case "skeleton" -> ModEntities.SKELETON::get;
                case "mummy" -> ModEntities.MUMMY::get;
                case "stone_golem" -> ModEntities.ROCK_GOLEM::get;
                case "wilderness_golem" -> ModEntities.WILDERNESS_GOLEM::get;
                default -> throw new IllegalArgumentException("Unknown festival monster " + object);
            };
            exhibits.add(new Exhibit(type, points(object.getAsJsonArray("points"))));
        }
        return List.copyOf(exhibits);
    }

    private static List<Waypoint> points(JsonArray coordinates) {
        List<Waypoint> result = new ArrayList<>();
        for (var entry : coordinates) {
            var p = entry.getAsJsonArray();
            result.add(point(p.get(0).getAsDouble(), p.get(1).getAsDouble(), p.get(2).getAsDouble(),
                    p.get(3).getAsString().charAt(0)).pauseFor(p.get(4).getAsInt()));
        }
        return List.copyOf(result);
    }
}
