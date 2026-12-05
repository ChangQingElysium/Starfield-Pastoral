package com.stardew.craft.festival;

import java.util.List;
import java.util.Map;
import static com.stardew.craft.festival.FestivalNpcActorRuntime.point;

/** Town-EggFestival Paths layers and spring13 warpFarmers/advancedMove, fitted to the plaza floor. */
public final class EggFestivalLayout {
    private EggFestivalLayout() {}
    static final Map<String, FestivalNpcActorRuntime.Waypoint> ODD_SETUP = Map.ofEntries(
        Map.entry("pierre", point(-4, 64, -10, 'S')),
        Map.entry("shane", point(-3, 64, -8, 'N')),
        Map.entry("linus", point(4, 64, -7, 'S')),
        Map.entry("marlon", point(16, 64, -5, 'S')),
        Map.entry("clint", point(3, 64, -4, 'E')),
        Map.entry("kent", point(17, 64, -4, 'W')),
        Map.entry("pam", point(6, 64, -3, 'W')),
        Map.entry("demetrius", point(10, 64, -3, 'S')),
        Map.entry("robin", point(11, 64, -3, 'E')),
        Map.entry("caroline", point(12, 64, -3, 'W')),
        Map.entry("gus", point(3, 64, -2, 'W')),
        Map.entry("penny", point(-5, 64, -1, 'S')),
        Map.entry("maru", point(-4, 64, 1, 'S')),
        Map.entry("harvey", point(10, 64, 1, 'S')),
        Map.entry("jas", point(-7, 64, 2, 'E')),
        Map.entry("emily", point(2, 64, 3, 'E')),
        Map.entry("jodi", point(3, 64, 3, 'W')),
        Map.entry("leo", point(-7, 64, 4, 'N')),
        Map.entry("vincent", point(-5, 64, 4, 'W')),
        Map.entry("lewis", point(6, 64, 4, 'S')),
        Map.entry("leah", point(0, 64, 5, 'S')),
        Map.entry("marnie", point(5, 64, 5, 'E')),
        Map.entry("elliott", point(-1, 64, 6, 'E')),
        Map.entry("george", point(9, 64, 8, 'W')),
        Map.entry("evelyn", point(10, 64, 8, 'W')),
        Map.entry("willy", point(16, 64, 10, 'S')),
        Map.entry("abigail", point(-1, 64, 14, 'S')),
        Map.entry("haley", point(10, 64, 14, 'E')),
        Map.entry("alex", point(11, 64, 14, 'W')),
        Map.entry("sam", point(-2, 64, 15, 'E')),
        Map.entry("sebastian", point(0, 64, 15, 'W'))
    );
    static final Map<String, List<FestivalNpcActorRuntime.Waypoint>> ODD_SETUP_ROUTES = Map.ofEntries(
        Map.entry("shane", List.of(
            point(-3, 64, -8, 'N').pauseFor(800), point(-1, 64, -8, 'E').pauseFor(0), point(-1, 64, -6, 'S').pauseFor(0),
            point(-1, 64, -6, 'E').pauseFor(700), point(-1, 64, -8, 'N').pauseFor(0), point(-3, 64, -8, 'W').pauseFor(0))),
        Map.entry("clint", List.of(
            point(3, 64, -4, 'E').pauseFor(140), point(3, 64, -3, 'S').pauseFor(0), point(3, 64, -3, 'W').pauseFor(140),
            point(3, 64, -4, 'N').pauseFor(0))),
        Map.entry("pam", List.of(
            point(6, 64, -4, 'N').pauseFor(0), point(6, 64, -4, 'W').pauseFor(100), point(6, 64, -2, 'S').pauseFor(0),
            point(6, 64, -2, 'W').pauseFor(100), point(6, 64, -3, 'N').pauseFor(0), point(6, 64, -3, 'W').pauseFor(80))),
        Map.entry("demetrius", List.of(
            point(10, 64, -3, 'S').pauseFor(300), point(7, 64, -3, 'W').pauseFor(0), point(7, 64, 5, 'S').pauseFor(0),
            point(7, 64, 5, 'W').pauseFor(400), point(7, 64, -3, 'N').pauseFor(0), point(10, 64, -3, 'E').pauseFor(0))),
        Map.entry("harvey", List.of(
            point(10, 64, 7, 'S').pauseFor(0), point(4, 64, 7, 'W').pauseFor(0), point(4, 64, 16, 'S').pauseFor(0),
            point(1, 64, 16, 'W').pauseFor(0), point(1, 64, 16, 'W').pauseFor(300), point(4, 64, 16, 'E').pauseFor(0),
            point(4, 64, 19, 'S').pauseFor(0), point(24, 64, 19, 'E').pauseFor(0), point(24, 64, 15, 'N').pauseFor(0),
            point(25, 64, 15, 'E').pauseFor(0), point(25, 64, 0, 'N').pauseFor(0), point(10, 64, 0, 'W').pauseFor(0),
            point(10, 64, 1, 'S').pauseFor(0), point(10, 64, 1, 'S').pauseFor(600))),
        Map.entry("jas", List.of(
            point(-5, 64, 2, 'E').pauseFor(0), point(-5, 64, 4, 'S').pauseFor(0), point(-7, 64, 4, 'W').pauseFor(0),
            point(-7, 64, 2, 'N').pauseFor(0))),
        Map.entry("leo", List.of(
            point(-7, 64, 2, 'N').pauseFor(0), point(-5, 64, 2, 'E').pauseFor(0), point(-5, 64, 4, 'S').pauseFor(0),
            point(-7, 64, 4, 'W').pauseFor(0))),
        Map.entry("vincent", List.of(
            point(-7, 64, 4, 'W').pauseFor(0), point(-7, 64, 2, 'N').pauseFor(0), point(-5, 64, 2, 'E').pauseFor(0),
            point(-5, 64, 4, 'S').pauseFor(0))),
        Map.entry("willy", List.of(
            point(16, 64, 10, 'S').pauseFor(500), point(12, 64, 10, 'W').pauseFor(0), point(12, 64, -2, 'N').pauseFor(0),
            point(16, 64, -2, 'E').pauseFor(0), point(16, 64, -3, 'N').pauseFor(0), point(16, 64, -3, 'N').pauseFor(600),
            point(16, 64, -2, 'S').pauseFor(0), point(12, 64, -2, 'W').pauseFor(0), point(12, 64, 10, 'S').pauseFor(0),
            point(16, 64, 10, 'E').pauseFor(0)))
    );
    private static final List<FestivalNpcActorRuntime.Waypoint> ODD_INTRO = List.of(
        point(2, 64, 7, 'N'), point(2, 64, 5, 'E'), point(7, 64, 5, 'W'), point(3, 64, 9, 'N'),
        point(1, 64, 9, 'N'), point(0, 64, 1, 'S'), point(7, 64, 1, 'S'), point(9, 64, 1, 'S'), point(8, 64, 9, 'N'));
    private static final List<FestivalNpcActorRuntime.Waypoint> ODD_AWARD = List.of(
        point(2, 64, 7, 'N'), point(1, 64, 5, 'E'), point(7, 64, 5, 'W'), point(3, 64, 9, 'N'),
        point(-3, 64, 3, 'E'), point(0, 64, 1, 'S'), point(7, 64, 3, 'W'), point(7, 64, 0, 'S'), point(6, 64, 9, 'N'));
    static final Map<String, FestivalNpcActorRuntime.Waypoint> ODD_MAIN = Map.ofEntries(
        Map.entry("pam", point(0, 64, -4, 'E')),
        Map.entry("gus", point(3, 64, -4, 'E')),
        Map.entry("elliott", point(1, 64, 0, 'S')),
        Map.entry("leah", point(6, 64, -3, 'W')),
        Map.entry("clint", point(3, 64, -2, 'S')),
        Map.entry("harvey", point(-3, 64, -2, 'S')),
        Map.entry("demetrius", point(-2, 64, -1, 'S')),
        Map.entry("evelyn", point(6, 64, -1, 'S')),
        Map.entry("haley", point(-5, 64, -1, 'E')),
        Map.entry("alex", point(-4, 64, 1, 'W')),
        Map.entry("emily", point(2, 64, 0, 'S')),
        Map.entry("jodi", point(4, 64, 0, 'S')),
        Map.entry("kent", point(5, 64, 0, 'S')),
        Map.entry("george", point(6, 64, 0, 'S')),
        Map.entry("marnie", point(8, 64, 0, 'S')),
        Map.entry("marlon", point(10, 64, 0, 'S')),
        Map.entry("caroline", point(-1, 64, 0, 'S')),
        Map.entry("pierre", point(-2, 64, 2, 'E')),
        Map.entry("lewis", point(3, 64, 4, 'S')),
        Map.entry("penny", point(-3, 64, 5, 'E')),
        Map.entry("sebastian", point(-4, 64, 6, 'S')),
        Map.entry("maru", point(1, 64, 6, 'E')),
        Map.entry("sam", point(6, 64, 6, 'W')),
        Map.entry("leo", point(0, 64, 7, 'E')),
        Map.entry("abigail", point(3, 64, 7, 'N')),
        Map.entry("jas", point(4, 64, 7, 'N')),
        Map.entry("vincent", point(5, 64, 7, 'N')),
        Map.entry("willy", point(13, 64, 7, 'W')),
        Map.entry("shane", point(-2, 64, 9, 'E'))
    );
    static final Map<String, List<FestivalNpcActorRuntime.Waypoint>> ODD_MAIN_ROUTES = Map.ofEntries(
        Map.entry("maru", List.of(
            point(-1, 64, 6, 'W').pauseFor(0), point(-1, 64, 12, 'S').pauseFor(0), point(-10, 64, 11, 'W').pauseFor(0),
            point(-10, 64, 10, 'N').pauseFor(0), point(-19, 64, 10, 'W').pauseFor(0), point(-19, 64, 9, 'N').pauseFor(0),
            point(-17, 64, 9, 'E').pauseFor(0), point(-17, 64, -3, 'N').pauseFor(0), point(-11, 64, -3, 'E').pauseFor(0),
            point(-11, 64, -10, 'N').pauseFor(0), point(-8, 64, -9, 'E').pauseFor(0))),
        Map.entry("abigail", List.of(
            point(3, 64, 28, 'S').pauseFor(0), point(-18, 64, 28, 'W').pauseFor(0), point(-18, 64, 31, 'S').pauseFor(0),
            point(-10, 64, 30, 'E').pauseFor(0), point(-10, 64, 16, 'N').pauseFor(0), point(-19, 64, 16, 'W').pauseFor(0),
            point(-10, 64, 16, 'E').pauseFor(0), point(-10, 64, 34, 'S').pauseFor(0))),
        Map.entry("jas", List.of(
            point(4, 64, 19, 'S').pauseFor(0), point(12, 64, 18, 'E').pauseFor(0), point(12, 64, 29, 'S').pauseFor(0),
            point(15, 64, 29, 'E').pauseFor(0), point(15, 64, 33, 'S').pauseFor(0), point(29, 64, 33, 'E').pauseFor(0),
            point(27, 64, 15, 'N').pauseFor(0), point(23, 64, 15, 'W').pauseFor(0), point(23, 64, 16, 'S').pauseFor(0))),
        Map.entry("vincent", List.of(
            point(5, 64, 10, 'S').pauseFor(0), point(33, 64, 9, 'E').pauseFor(0), point(29, 64, 32, 'S').pauseFor(0),
            point(38, 64, 30, 'E').pauseFor(0), point(38, 64, 35, 'S').pauseFor(0), point(18, 64, 35, 'W').pauseFor(0),
            point(38, 64, 35, 'E').pauseFor(0), point(18, 64, 35, 'W').pauseFor(0)))
    );
    static final Map<String, FestivalNpcActorRuntime.Waypoint> EVEN_SETUP = Map.ofEntries(
        Map.entry("pierre", point(-5, 64, -10, 'S')),
        Map.entry("shane", point(4, 64, -8, 'S')),
        Map.entry("clint", point(12, 64, -4, 'W')),
        Map.entry("alex", point(17, 64, -4, 'S')),
        Map.entry("pam", point(9, 64, -3, 'E')),
        Map.entry("sebastian", point(15.9062, 64, -2.9375, 'E')),
        Map.entry("sam", point(18.1875, 64, -3.125, 'W')),
        Map.entry("gus", point(5, 64, -2, 'E')),
        Map.entry("linus", point(26.1562, 64, -2, 'W')),
        Map.entry("harvey", point(2, 64, 0, 'S')),
        Map.entry("demetrius", point(-6, 64, 1, 'E')),
        Map.entry("elliott", point(10, 64, 1, 'S')),
        Map.entry("robin", point(-7, 64, 2, 'E')),
        Map.entry("marnie", point(4.8125, 64, 2.0625, 'S')),
        Map.entry("lewis", point(6, 64, 2, 'S')),
        Map.entry("emily", point(-2, 64, 4, 'E')),
        Map.entry("caroline", point(8, 64, 5, 'E')),
        Map.entry("george", point(10, 64, 5, 'W')),
        Map.entry("haley", point(1, 64, 6, 'N')),
        Map.entry("evelyn", point(10, 64, 6, 'W')),
        Map.entry("leah", point(3.8125, 64, 6.625, 'E')),
        Map.entry("maru", point(5.9375, 64, 6.75, 'W')),
        Map.entry("willy", point(11, 64, 9, 'W')),
        Map.entry("penny", point(-1, 64, 10, 'S')),
        Map.entry("jodi", point(7.125, 64, 10.25, 'E')),
        Map.entry("kent", point(17.1875, 64, 9.6875, 'S')),
        Map.entry("abigail", point(-18, 64, 11, 'S')),
        Map.entry("marlon", point(-8, 64, 11, 'S')),
        Map.entry("jas", point(-3, 64, 14, 'E')),
        Map.entry("leo", point(-3, 64, 16, 'N')),
        Map.entry("vincent", point(-1, 64, 16, 'W'))
    );
    static final Map<String, List<FestivalNpcActorRuntime.Waypoint>> EVEN_SETUP_ROUTES = Map.ofEntries(
        Map.entry("shane", List.of(
            point(4, 64, -8, 'S').pauseFor(165), point(4, 64, -8, 'W').pauseFor(45), point(4, 64, -8, 'S').pauseFor(100),
            point(4, 64, -8, 'W').pauseFor(60), point(4, 64, -8, 'S').pauseFor(10))),
        Map.entry("gus", List.of(
            point(5, 64, -2, 'E').pauseFor(110), point(5, 64, -4, 'N').pauseFor(0), point(5, 64, -4, 'N').pauseFor(8),
            point(5, 64, -4, 'E').pauseFor(140), point(5, 64, -4, 'S').pauseFor(8), point(5, 64, -2, 'S').pauseFor(0),
            point(5, 64, -2, 'S').pauseFor(8), point(5, 64, -2, 'E').pauseFor(20))),
        Map.entry("demetrius", List.of(
            point(-6, 64, 1, 'E').pauseFor(100), point(-6, 64, 1, 'S').pauseFor(135), point(-6, 64, 1, 'E').pauseFor(8),
            point(-3, 64, 1, 'E').pauseFor(0), point(-3, 64, 0, 'N').pauseFor(0), point(0, 64, 0, 'E').pauseFor(0),
            point(0, 64, -5, 'N').pauseFor(0), point(7, 64, -5, 'E').pauseFor(0), point(7, 64, -5, 'S').pauseFor(140),
            point(7, 64, -5, 'W').pauseFor(8), point(0, 64, -5, 'W').pauseFor(0), point(0, 64, 0, 'S').pauseFor(0),
            point(-3, 64, 0, 'W').pauseFor(0), point(-3, 64, 1, 'S').pauseFor(0), point(-6, 64, 1, 'W').pauseFor(0),
            point(-6, 64, 1, 'W').pauseFor(7), point(-6, 64, 1, 'S').pauseFor(80))),
        Map.entry("elliott", List.of(
            point(10, 64, 1, 'S').pauseFor(170), point(10, 64, 1, 'W').pauseFor(75), point(10, 64, 1, 'S').pauseFor(2))),
        Map.entry("haley", List.of(
            point(1, 64, 6, 'N').pauseFor(250), point(1, 64, 6, 'E').pauseFor(55), point(1, 64, 6, 'N').pauseFor(130),
            point(1, 64, 6, 'W').pauseFor(60), point(1, 64, 6, 'N').pauseFor(10))),
        Map.entry("penny", List.of(
            point(-1, 64, 10, 'S').pauseFor(270), point(-1, 64, 10, 'E').pauseFor(50), point(-1, 64, 10, 'S').pauseFor(10))),
        Map.entry("jodi", List.of(
            point(7, 64, 10, 'E').pauseFor(60), point(7, 64, 10, 'N').pauseFor(250))),
        Map.entry("abigail", List.of(
            point(-18, 64, 11, 'S').pauseFor(100), point(-18, 64, 11, 'W').pauseFor(8), point(-18, 64, 11, 'N').pauseFor(6),
            point(-18, 64, 7, 'N').pauseFor(0), point(-18, 64, 7, 'N').pauseFor(110), point(-18, 64, 7, 'E').pauseFor(8),
            point(-18, 64, 7, 'S').pauseFor(8), point(-18, 64, 9, 'S').pauseFor(0), point(-11, 64, 9, 'E').pauseFor(0),
            point(-11, 64, 9, 'E').pauseFor(60), point(-11, 64, 9, 'S').pauseFor(8), point(-11, 64, 9, 'W').pauseFor(7),
            point(-13, 64, 9, 'W').pauseFor(0), point(-13, 64, -2, 'N').pauseFor(0), point(-13, 64, -2, 'N').pauseFor(70),
            point(-13, 64, -2, 'E').pauseFor(8), point(-13, 64, -2, 'S').pauseFor(7), point(-13, 64, 0, 'S').pauseFor(0),
            point(-17, 64, 1, 'W').pauseFor(0), point(-17, 64, 1, 'W').pauseFor(65), point(-17, 64, 1, 'S').pauseFor(8),
            point(-17, 64, 1, 'E').pauseFor(7), point(-13, 64, 0, 'E').pauseFor(0), point(-13, 64, 9, 'S').pauseFor(0),
            point(-18, 64, 9, 'W').pauseFor(0), point(-18, 64, 11, 'S').pauseFor(0), point(-18, 64, 11, 'S').pauseFor(50))),
        Map.entry("jas", List.of(
            point(-1, 64, 14, 'E').pauseFor(0), point(-1, 64, 16, 'S').pauseFor(0), point(-3, 64, 16, 'W').pauseFor(0),
            point(-3, 64, 14, 'N').pauseFor(0))),
        Map.entry("leo", List.of(
            point(-3, 64, 14, 'N').pauseFor(0), point(-1, 64, 14, 'E').pauseFor(0), point(-1, 64, 16, 'S').pauseFor(0),
            point(-3, 64, 16, 'W').pauseFor(0))),
        Map.entry("vincent", List.of(
            point(-3, 64, 16, 'W').pauseFor(0), point(-3, 64, 14, 'N').pauseFor(0), point(-1, 64, 14, 'E').pauseFor(0),
            point(-1, 64, 16, 'S').pauseFor(0)))
    );
    private static final List<FestivalNpcActorRuntime.Waypoint> EVEN_INTRO = List.of(
        point(4, 64, 8, 'N'), point(1, 64, 6, 'E'), point(2, 64, 8, 'N'), point(8, 64, 6, 'W'),
        point(8, 64, 8, 'W'), point(5, 64, 9, 'N'), point(4, 64, 10, 'N'), point(2, 64, 10, 'N'), point(9, 64, 8, 'W'));
    private static final List<FestivalNpcActorRuntime.Waypoint> EVEN_AWARD = List.of(
        point(4, 64, 8, 'N'), point(1, 64, 6, 'E'), point(2, 64, 8, 'N'), point(8, 64, 6, 'W'),
        point(8, 64, 8, 'W'), point(5, 64, 9, 'N'), point(4, 64, 10, 'N'), point(2, 64, 10, 'N'), point(9, 64, 8, 'W'));
    static final Map<String, FestivalNpcActorRuntime.Waypoint> EVEN_MAIN = Map.ofEntries(
        Map.entry("harvey", point(3, 64, -3, 'S')),
        Map.entry("linus", point(12, 64, -3, 'W')),
        Map.entry("gus", point(5, 64, -2, 'E')),
        Map.entry("clint", point(9, 64, -2, 'S')),
        Map.entry("marlon", point(-2, 64, -1, 'S')),
        Map.entry("willy", point(5, 64, -1, 'S')),
        Map.entry("caroline", point(1, 64, 0, 'S')),
        Map.entry("pierre", point(2, 64, 0, 'S')),
        Map.entry("kent", point(7, 64, 0, 'S')),
        Map.entry("jodi", point(8.07812, 64, -0.125, 'S')),
        Map.entry("marnie", point(2.8125, 64, 2.15625, 'S')),
        Map.entry("shane", point(3.90625, 64, 1.90625, 'S')),
        Map.entry("robin", point(5, 64, 2, 'S')),
        Map.entry("demetrius", point(6.07812, 64, 1.84375, 'S')),
        Map.entry("leah", point(-1, 64, 3, 'E')),
        Map.entry("haley", point(10, 64, 3, 'W')),
        Map.entry("emily", point(11, 64, 4, 'W')),
        Map.entry("lewis", point(4, 64, 5, 'S')),
        Map.entry("pam", point(10, 64, 5, 'W')),
        Map.entry("alex", point(-1, 64, 6, 'E')),
        Map.entry("penny", point(10, 64, 6, 'W')),
        Map.entry("abigail", point(2, 64, 7, 'E')),
        Map.entry("maru", point(7, 64, 7, 'W')),
        Map.entry("evelyn", point(-2, 64, 8, 'E')),
        Map.entry("george", point(-1, 64, 8, 'E')),
        Map.entry("leo", point(1, 64, 8, 'E')),
        Map.entry("sam", point(3, 64, 8, 'N')),
        Map.entry("vincent", point(5, 64, 8, 'N')),
        Map.entry("jas", point(6, 64, 8, 'N')),
        Map.entry("sebastian", point(11, 64, 9, 'W')),
        Map.entry("elliott", point(7, 64, 10, 'N'))
    );
    static final Map<String, List<FestivalNpcActorRuntime.Waypoint>> EVEN_MAIN_ROUTES = Map.ofEntries(
        Map.entry("gus", List.of(
            point(5, 64, -2, 'E').pauseFor(110), point(5, 64, -4, 'N').pauseFor(0), point(5, 64, -4, 'N').pauseFor(8),
            point(5, 64, -4, 'E').pauseFor(140), point(5, 64, -4, 'S').pauseFor(8), point(5, 64, -2, 'S').pauseFor(0),
            point(5, 64, -2, 'S').pauseFor(8), point(5, 64, -2, 'E').pauseFor(20))),
        Map.entry("haley", List.of(
            point(10, 64, 3, 'W').pauseFor(140), point(10, 64, 3, 'S').pauseFor(100))),
        Map.entry("abigail", List.of(
            point(0, 64, 7, 'W').pauseFor(0), point(0, 64, 4, 'N').pauseFor(0), point(-7, 64, 4, 'W').pauseFor(0),
            point(-7, 64, 2, 'N').pauseFor(0), point(-9, 64, 2, 'W').pauseFor(0), point(-9, 64, -3, 'N').pauseFor(0),
            point(-8, 64, -3, 'E').pauseFor(0), point(-8, 64, -7, 'N').pauseFor(0), point(-11, 64, -7, 'W').pauseFor(0),
            point(-11, 64, -3, 'S').pauseFor(0), point(-13, 64, -2, 'W').pauseFor(0), point(-13, 64, 11, 'S').pauseFor(0),
            point(41, 64, 12, 'E').pauseFor(0))),
        Map.entry("maru", List.of(
            point(7, 64, 3, 'N').pauseFor(0), point(9, 64, 3, 'E').pauseFor(0), point(9, 64, 0, 'N').pauseFor(0),
            point(12, 64, 0, 'E').pauseFor(0), point(12, 64, -2, 'N').pauseFor(0), point(24, 64, -2, 'E').pauseFor(0),
            point(24, 64, -6, 'N').pauseFor(0), point(40, 64, -6, 'E').pauseFor(0), point(41, 64, 1, 'S').pauseFor(0),
            point(37, 64, 3, 'W').pauseFor(0), point(37, 64, 14, 'S').pauseFor(0), point(24, 64, 14, 'W').pauseFor(0),
            point(12, 64, 11, 'W').pauseFor(0), point(12, 64, 1, 'N').pauseFor(0))),
        Map.entry("vincent", List.of(
            point(5, 64, 8, 'N').pauseFor(6), point(5, 64, 8, 'E').pauseFor(8), point(6, 64, 8, 'E').pauseFor(0),
            point(6, 64, 9, 'S').pauseFor(0), point(9, 64, 9, 'E').pauseFor(0), point(9, 64, 10, 'S').pauseFor(0),
            point(24, 64, 15, 'E').pauseFor(0), point(24, 64, 2, 'N').pauseFor(0), point(31, 64, 2, 'E').pauseFor(0),
            point(33, 64, 9, 'S').pauseFor(0), point(24, 64, 15, 'W').pauseFor(0), point(24, 64, 18, 'S').pauseFor(0),
            point(4, 64, 18, 'W').pauseFor(0), point(4, 64, 28, 'S').pauseFor(0), point(-16, 64, 28, 'W').pauseFor(0))),
        Map.entry("jas", List.of(
            point(6, 64, 9, 'S').pauseFor(0), point(9, 64, 9, 'E').pauseFor(0), point(9, 64, 10, 'S').pauseFor(0),
            point(24, 64, 15, 'E').pauseFor(0), point(24, 64, 2, 'N').pauseFor(0), point(31, 64, 2, 'E').pauseFor(0),
            point(33, 64, 9, 'S').pauseFor(0), point(24, 64, 15, 'W').pauseFor(0), point(24, 64, 18, 'S').pauseFor(0),
            point(4, 64, 18, 'W').pauseFor(0), point(4, 64, 28, 'S').pauseFor(0), point(-18, 64, 28, 'W').pauseFor(0)))
    );

    public static FestivalNpcActorRuntime.Waypoint actor(boolean even, String id) {
        return (even ? EVEN_MAIN : ODD_MAIN).get(id);
    }

    public static FestivalNpcActorRuntime.Waypoint player(boolean even, boolean award, int slot) {
        var slots = even ? (award ? EVEN_AWARD : EVEN_INTRO) : (award ? ODD_AWARD : ODD_INTRO);
        int extra = Math.max(0, slot - (slots.size() - 1));
        var position = slots.get(Math.min(slot, slots.size() - 1));
        return extra == 0 ? position : new FestivalNpcActorRuntime.Waypoint(
            position.position().add((award ? 1 : -1) * extra, 0, 0), position.yaw());
    }
}
