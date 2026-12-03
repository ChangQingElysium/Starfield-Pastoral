package com.stardew.craft.minigame.rail;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Seeded side-view track. Each section starts and ends on a level, solid run-in. */
public final class RailCourse {
    public static final int TILE = 16;
    public static final int SECTION_TILES = 56;
    public static final int ROUTE_SECTIONS = 3;
    public static final int MAIN_LEVEL = 126;

    public enum Collectible { NONE, TOKEN, CRYSTAL }
    public record Tile(int fromY, int toY, boolean gap, Collectible collectible, int collectibleY) {
        double surface(double localX) {
            return fromY + (toY - fromY) * (localX / TILE);
        }
    }

    private final long seed;
    private final List<Tile[]> sections = new ArrayList<>();

    public RailCourse(long seed) {
        this.seed = seed;
    }

    public Tile tile(int index) {
        int absolute = Math.max(0, index);
        int section = absolute / SECTION_TILES;
        while (sections.size() <= section) sections.add(build(sections.size()));
        return sections.get(section)[absolute % SECTION_TILES];
    }

    public static int sectionAt(double position) {
        return Math.max(0, (int) position) / (TILE * SECTION_TILES);
    }

    private Tile[] build(int section) {
        var random = new Random(seed + section * 0x6A09E667F3BCC909L);
        var track = new Tile[SECTION_TILES];
        int cursor = 0;
        int height = MAIN_LEVEL;
        // Each passage pairs a visible run-up with an open gap and a generous landing.
        for (int gate = 0; gate < 4; gate++) {
            int start = 10 + gate * 11 + random.nextInt(2);
            while (cursor < start) {
                boolean token = cursor == start - 3 || cursor == start - 5;
                track[cursor++] = solid(height, token);
            }
            int width = gate == 0 && section == 0 ? 1 : 2;
            if (section >= 3 && gate > 0) width += random.nextInt(2);
            int next = switch (random.nextInt(3)) {
                case 0 -> MAIN_LEVEL - 12;
                case 1 -> MAIN_LEVEL + 10;
                default -> MAIN_LEVEL;
            };
            int air = Math.min(height, next);
            for (int i = 0; i < width; i++) {
                var item = i == width / 2 ? Collectible.CRYSTAL : Collectible.NONE;
                track[cursor++] = new Tile(air, air, true, item, air - 21);
            }
            height = next;
        }
        // Return through a shallow ramp, so a section boundary has a continuous track.
        for (int i = 0; i < 3; i++) {
            int left = height + (MAIN_LEVEL - height) * i / 3;
            int right = height + (MAIN_LEVEL - height) * (i + 1) / 3;
            track[cursor++] = new Tile(left, right, false, Collectible.NONE, left - 9);
        }
        while (cursor < track.length) track[cursor++] = solid(MAIN_LEVEL, false);
        return track;
    }

    private static Tile solid(int y, boolean token) {
        return new Tile(y, y, false, token ? Collectible.TOKEN : Collectible.NONE, y - 10);
    }
}
