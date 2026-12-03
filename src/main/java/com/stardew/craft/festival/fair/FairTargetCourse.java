package com.stardew.craft.festival.fair;

import java.util.ArrayList;
import java.util.List;

/** TargetGame.addTargets, in the original 64-pixel tiles and 60 Hz motion steps. */
public final class FairTargetCourse {
    record Wave(int tick, int lane, int type, int velocity, int pauseX, int pauseTicks) {}
    final List<Wave> waves = new ArrayList<>();

    FairTargetCourse() {
        row(0, 320, 1500, 5, 4, false, 0);
        row(4000, 448, 1000, 5, 4, true, 0);
        row(8000, 128, 2000, 5, 4, false, 1);
        pair(8000, 576, 384, 5, 2000, 1);
        pair(15000, 576, 128, 4, 4000, 1);
        row(18000, 320, 1500, 5, 4, false, 0);
        row(21000, 448, 1000, 5, 4, true, 0);
        pair(25000, 832, 128, 5, 1500, 2);
        row(27000, 576, 500, 8, 2, true, 0);
        row(28000, 448, 500, 8, 2, true, 0);
        row(29000, 320, 500, 8, 2, true, 0);
        row(30000, 128, 500, 8, 2, true, 0);
        pair(36000, 832, 128, 5, 2000, 2);
        row(41000, 320, 1500, 5, 4, false, 0);
        row(42000, 448, 1000, 5, 4, true, 0);
        row(43000, 128, 1000, 4, 4, false, 0);
        waves.sort(java.util.Comparator.comparingInt(Wave::tick));
    }
    private void row(int ms, int lane, int gap, int count, int speed, boolean right, int type) {
        for (int i = 0; i < count; i++) waves.add(new Wave((ms+i*gap)/50, lane, type, right ? -speed : speed, -1, 0));
    }
    private void pair(int ms, int lane, int pause, int speed, int duration, int type) {
        waves.add(new Wave(ms/50, lane, type, speed, pause, duration/50));
        waves.add(new Wave(ms/50, lane, type, -speed, 960-pause, duration/50));
    }
    public static int accuracy(int hits, int shots) {
        return shots <= 1 ? 0 : (int)Math.rint(100.0 * hits / (shots-1));
    }
    public static double multiplier(int accuracy) {
        if (accuracy >= 100) return 4;
        if (accuracy >= 95) return 3;
        if (accuracy >= 90) return 2.5;
        if (accuracy >= 85) return 2;
        return accuracy >= 75 ? 1.5 : 1;
    }
    static int tokens(int score) {
        if (score < 40) return 0;
        int tokens = 2 * (int)(((score * 2 - 30) / 10) * 2.5);
        return tokens > 280 ? 500 : tokens;
    }
}
