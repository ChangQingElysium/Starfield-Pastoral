package com.stardew.craft.minigame.rail;

import java.util.BitSet;
import java.util.OptionalInt;

/** Fixed 60 Hz simulation shared by the cabinet and the authoritative result verifier. */
public final class RailRun {
    public static final int FRAMES_PER_SECOND = 60;
    public static final int MAX_FRAMES = FRAMES_PER_SECOND * 60 * 8;
    public static final int MAX_EDGES = 2048;
    public static final int SECTION_BONUS = 5_000;
    public static final int CRYSTAL_POINTS = 1_000;
    public static final int COIN_POINTS = 30;
    private static final double START_X = 30;
    private static final double FALL_LINE = 170;
    private static final int RESPAWN_FRAMES = 42;
    public enum Mode { ENDLESS, ROUTE }

    private final RailCourse course;
    private final Mode mode;
    private final BitSet collected = new BitSet();
    private double x = START_X, y = RailCourse.MAIN_LEVEL;
    private double velocity, farthest = START_X;
    private int frame, points, coyote, buffered, heldFrames;
    private int lives = 3, respawnFrames, checkpoint;
    private boolean grounded = true, wasDown, finished, cleared;

    public RailRun(long seed, Mode mode) {
        course = new RailCourse(seed);
        this.mode = mode;
    }

    public RailCourse course() { return course; }
    public Mode mode() { return mode; }
    public double x() { return x; }
    public double feetY() { return y; }
    public int frame() { return frame; }
    public int lives() { return lives; }
    public int section() { return RailCourse.sectionAt(x); }
    public boolean grounded() { return grounded; }
    public boolean collected(int tile) { return tile >= 0 && collected.get(tile); }
    public boolean finished() { return finished; }
    public boolean cleared() { return cleared; }
    public boolean respawning() { return respawnFrames > 0; }

    public int score() {
        return points + Math.max(0, (int) ((farthest - START_X) / RailCourse.TILE)) * 10;
    }

    public void step(boolean down) {
        if (finished) return;
        if (++frame >= MAX_FRAMES) {
            finished = true;
            return;
        }
        boolean pressed = down && !wasDown;
        wasDown = down;

        if (respawnFrames > 0) {
            respawnFrames--;
            return;
        }
        if (grounded) coyote = 3;
        else if (coyote > 0) coyote--;
        if (pressed) buffered = 5;
        else if (buffered > 0) buffered--;

        if (buffered > 0 && (grounded || coyote > 0)) {
            velocity = -3.85;
            grounded = false;
            coyote = buffered = heldFrames = 0;
        }

        double oldX = x, oldY = y;
        x += 1.78 + Math.min(section(), 6) * .15;
        int index = (int) (x / RailCourse.TILE);
        var tile = course.tile(index);
        double surface = tile.surface(x - (double) index * RailCourse.TILE);
        if (grounded && !tile.gap()) {
            y = surface;
        } else {
            if (grounded) {
                grounded = false;
                velocity = 0;
            }
            if (!down && velocity < -1.25) velocity = -1.25;
            velocity += down && heldFrames++ < 12 && velocity < 0 ? .18 : .26;
            y += velocity;
            int oldIndex = (int) (oldX / RailCourse.TILE);
            var previousTile = course.tile(oldIndex);
            double previousSurface = previousTile.gap() ? surface
                    : previousTile.surface(oldX - (double) oldIndex * RailCourse.TILE);
            if (!tile.gap() && velocity >= 0 && oldY <= previousSurface && y >= surface) {
                y = surface;
                grounded = true;
                velocity = 0;
            }
        }

        if (y > FALL_LINE) {
            fall();
            return;
        }
        collectNearest(index);
        farthest = Math.max(farthest, x);
        if (section() > checkpoint) {
            checkpoint = section();
            points += SECTION_BONUS;
            if (mode == Mode.ROUTE && checkpoint == RailCourse.ROUTE_SECTIONS) {
                cleared = finished = true;
            }
        }
    }

    private void collectNearest(int index) {
        for (int n = Math.max(0, index - 1); n <= index + 1; n++) {
            var tile = course.tile(n);
            if (tile.collectible() == RailCourse.Collectible.NONE || collected.get(n)) continue;
            if (Math.abs(x - (n + .5) * RailCourse.TILE) > 9 || Math.abs(y - 8 - tile.collectibleY()) > 10) continue;
            points += tile.collectible() == RailCourse.Collectible.CRYSTAL ? CRYSTAL_POINTS : COIN_POINTS;
            collected.set(n);
        }
    }

    private void fall() {
        if (mode == Mode.ENDLESS || --lives == 0) {
            finished = true;
            return;
        }
        x = checkpoint * (double) RailCourse.SECTION_TILES * RailCourse.TILE + START_X;
        y = RailCourse.MAIN_LEVEL;
        velocity = 0;
        grounded = true;
        coyote = buffered = heldFrames = 0;
        respawnFrames = RESPAWN_FRAMES;
    }

    /** Edges mark the frame where the held input flips, starting from released. */
    public static OptionalInt replay(long seed, Mode mode, int frames, int[] edges) {
        if (frames < 1 || frames > MAX_FRAMES || edges.length > MAX_EDGES) return OptionalInt.empty();
        int previous = -1;
        for (int edge : edges) {
            if (edge <= previous || edge >= frames) return OptionalInt.empty();
            previous = edge;
        }
        var run = new RailRun(seed, mode);
        int index = 0;
        boolean down = false;
        while (!run.finished() && run.frame() < frames) {
            if (index < edges.length && run.frame() == edges[index]) {
                down = !down;
                index++;
            }
            run.step(down);
        }
        return run.finished() && run.frame() == frames && index == edges.length
                ? OptionalInt.of(run.score()) : OptionalInt.empty();
    }
}
