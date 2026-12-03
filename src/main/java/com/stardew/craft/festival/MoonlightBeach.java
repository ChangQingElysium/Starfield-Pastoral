package com.stardew.craft.festival;

import static com.stardew.craft.festival.FestivalNpcActorRuntime.point;
import com.stardew.craft.festival.FestivalNpcActorRuntime.Waypoint;
import java.util.List;

/** Beach-Jellies and Beach-Jellies2 actor layers, projected onto the existing three piers. */
final class MoonlightBeach {
    record Resident(String id, Waypoint oddSetup, Waypoint oddShow, Waypoint evenSetup, Waypoint evenShow) {
        Waypoint setup(boolean even) { return even ? evenSetup : oddSetup; }
        Waypoint show(boolean even) { return even ? evenShow : oddShow; }
    }

    static final List<Resident> RESIDENTS = List.of(
        new Resident("abigail", point(35, 60, 159, 'S'), point(35, 60, 159, 'S'), point(34, 60, 126, 'W'), point(34, 60, 126, 'W')),
        new Resident("alex", point(50, 60, 131, 'S'), point(77, 60, 144, 'N'), point(107, 60, 130, 'S'), point(107, 60, 130, 'S')),
        new Resident("caroline", point(27, 60, 98, 'S'), point(36, 60, 142, 'E'), point(54, 60, 98, 'S'), point(74, 60, 154, 'S')),
        new Resident("clint", point(83, 60, 156, 'S'), point(82, 60, 156, 'S'), point(116, 60, 130, 'S'), point(116, 60, 130, 'S')),
        new Resident("demetrius", point(114, 60, 131, 'S'), point(114, 60, 131, 'S'), point(70, 60, 156, 'S'), point(67, 60, 156, 'S')),
        new Resident("elliott", point(85, 60, 154, 'E'), point(85, 60, 154, 'E'), point(86, 60, 130, 'S'), point(86, 60, 131, 'S')),
        new Resident("emily", point(77, 60, 156, 'S'), point(77, 60, 156, 'S'), point(54, 60, 144, 'W'), point(54, 60, 138, 'W')),
        new Resident("evelyn", point(86, 60, 128, 'S'), point(78, 60, 144, 'E'), point(103, 60, 130, 'S'), point(103, 60, 130, 'S')),
        new Resident("george", point(88, 60, 128, 'S'), point(78, 60, 145, 'E'), point(104, 60, 129, 'S'), point(104, 60, 129, 'S')),
        new Resident("gus", point(30, 60, 110, 'W'), point(34, 60, 130, 'W'), point(114, 60, 129, 'S'), point(114, 60, 129, 'S')),
        new Resident("haley", point(47, 60, 131, 'S'), point(72, 60, 155, 'S'), point(54, 60, 154, 'W'), point(54, 60, 145, 'W')),
        new Resident("harvey", point(102, 60, 132, 'S'), point(57, 60, 133, 'E'), point(82, 60, 154, 'S'), point(82, 60, 156, 'S')),
        new Resident("jas", point(54, 60, 145, 'W'), point(54, 60, 145, 'W'), point(47, 60, 131, 'S'), point(42, 60, 131, 'S')),
        new Resident("jodi", point(67, 60, 156, 'S'), point(67, 60, 156, 'S'), point(35, 60, 159, 'S'), point(37, 60, 158, 'E')),
        new Resident("kent", point(65, 60, 156, 'S'), point(65, 60, 156, 'S'), point(37, 60, 158, 'E'), point(35, 60, 159, 'S')),
        new Resident("leah", point(122, 60, 160, 'S'), point(40, 60, 131, 'S'), point(86, 60, 131, 'S'), point(86, 60, 130, 'S')),
        new Resident("leo", point(86, 60, 102, 'E'), point(86, 60, 130, 'S'), point(125, 60, 160, 'S'), point(125, 60, 160, 'S')),
        new Resident("lewis", point(56, 60, 153, 'S'), point(56, 60, 153, 'S'), point(56, 60, 153, 'S'), point(56, 60, 153, 'S')),
        new Resident("linus", point(89, 60, 101, 'S'), point(83, 60, 130, 'S'), point(123, 60, 160, 'S'), point(123, 60, 160, 'S')),
        new Resident("marlon", null, null, point(107, 60, 96, 'S'), point(107, 60, 96, 'S')),
        new Resident("marnie", point(54, 60, 126, 'W'), point(54, 60, 135, 'W'), point(59, 60, 126, 'S'), point(50, 60, 131, 'S')),
        new Resident("maru", point(110, 60, 132, 'S'), point(110, 60, 132, 'S'), point(84, 60, 156, 'S'), point(77, 60, 156, 'S')),
        new Resident("pam", point(27, 60, 106, 'W'), point(83, 60, 153, 'S'), point(62, 60, 156, 'S'), point(85, 60, 154, 'E')),
        new Resident("penny", point(34, 60, 124, 'W'), point(34, 60, 149, 'W'), point(61, 60, 156, 'S'), point(84, 60, 156, 'S')),
        new Resident("pierre", point(30, 60, 96, 'S'), point(30, 60, 96, 'S'), point(46, 60, 96, 'S'), point(75, 60, 154, 'S')),
        new Resident("robin", point(113, 60, 132, 'S'), point(113, 60, 132, 'S'), point(72, 60, 155, 'S'), point(65, 60, 156, 'S')),
        new Resident("sam", point(37, 60, 157, 'E'), point(37, 60, 157, 'E'), point(34, 60, 153, 'W'), point(34, 60, 153, 'W')),
        new Resident("sebastian", point(33, 60, 157, 'W'), point(33, 60, 157, 'W'), point(36, 60, 140, 'E'), point(36, 60, 140, 'E')),
        new Resident("shane", point(54, 60, 142, 'W'), point(54, 60, 142, 'W'), point(50, 60, 131, 'S'), point(40, 60, 131, 'S')),
        new Resident("vincent", point(34, 60, 130, 'W'), point(37, 60, 158, 'E'), point(33, 60, 157, 'W'), point(33, 60, 157, 'W')),
        new Resident("willy", point(59, 60, 153, 'S'), point(59, 60, 153, 'S'), point(64, 60, 153, 'S'), point(72, 60, 155, 'S')),
        new Resident("wizard", point(124, 60, 96, 'S'), point(124, 60, 96, 'S'), point(124, 60, 96, 'S'), point(124, 60, 96, 'S'))
    );

    static final List<Waypoint> ODD_VIEWERS = List.of(
        point(61, 60, 156, 'S'),
        point(62, 60, 154, 'S'),
        point(70, 60, 156, 'S'),
        point(75, 60, 154, 'S'),
        point(55, 60, 156, 'S'),
        point(33, 60, 159, 'S'),
        point(64, 60, 154, 'S'),
        point(69, 60, 154, 'S'),
        point(74, 60, 154, 'S')
    );

    static final List<Waypoint> EVEN_VIEWERS = List.of(
        point(61, 60, 156, 'S'),
        point(56, 60, 156, 'S'),
        point(69, 60, 154, 'S'),
        point(80, 60, 154, 'S'),
        point(59, 60, 154, 'S'),
        point(64, 60, 154, 'S'),
        point(75, 60, 153, 'S'),
        point(78, 60, 153, 'S'),
        point(83, 60, 154, 'S')
    );

    static FestivalNpcActorRuntime.ActorDefinition setupActor(String id, Waypoint start, boolean even) {
        if (even) {
            return switch (id) {
                case "haley" -> FestivalNpcActorRuntime.route(id, true, 135, start, point(54, 60, 151, 'W'));
                case "vincent" -> FestivalNpcActorRuntime.route(id, true, 80, start, point(37, 60, 157, 'E'),
                        point(37, 60, 150, 'E'), point(37, 60, 157, 'W'));
                case "abigail" -> FestivalNpcActorRuntime.route(id, true, 85, start, point(34, 60, 136, 'W'));
                case "caroline" -> oneWay(id, start, 250, point(51, 60, 99, 'W').pauseFor(0),
                        point(34, 60, 99, 'W').pauseFor(0), point(34, 60, 109, 'W'));
                case "alex" -> FestivalNpcActorRuntime.route(id, true, 145, start, point(111, 60, 130, 'S'));
                default -> FestivalNpcActorRuntime.actor(id, start);
            };
        }
        return switch (id) {
            case "vincent" -> FestivalNpcActorRuntime.route(id, true, 60, start, point(34, 60, 156, 'W'),
                    point(37, 60, 156, 'E'), point(37, 60, 130, 'W'));
            case "jas" -> FestivalNpcActorRuntime.route(id, true, 100, start, point(54, 60, 149, 'W'));
            case "clint" -> oneWay(id, start, 1000, point(80, 60, 156, 'W').pauseFor(50),
                    point(81, 60, 156, 'S'));
            case "harvey" -> FestivalNpcActorRuntime.route(id, true, 0, start.pauseFor(500),
                    point(104, 60, 105, 'N'), point(99, 60, 110, 'W'), point(99, 60, 118, 'S').pauseFor(500),
                    point(99, 60, 110, 'N'), point(104, 60, 105, 'E'));
            default -> FestivalNpcActorRuntime.actor(id, start);
        };
    }

    private static FestivalNpcActorRuntime.ActorDefinition oneWay(String id, Waypoint start, int initialWait, Waypoint... stops) {
        var route = List.of(stops);
        return new FestivalNpcActorRuntime.ActorDefinition(id, List.of(start), route,
                route.stream().map(Waypoint::position).toList(), false, initialWait, new char[0]);
    }

    private MoonlightBeach() {}
}
