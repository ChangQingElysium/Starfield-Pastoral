package com.stardew.craft.gingerisland;

import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.BitSet;

/** VolcanoDungeon.GenerateDirtTiles and its two simultaneous tile erosion passes. */
final class VolcanoDirt {
    private static final int WIDTH = 64;

    static BitSet generate(BitSet white, BitSet clear, StardewDeterministicRandom random) {
        return generate(white, clear, clear, random, null);
    }

    static BitSet generate(BitSet white, BitSet clear, BitSet eligible, StardewDeterministicRandom random,
            java.util.List<Integer> insertionOrder) {
        var dirt = new BitSet(WIDTH * WIDTH);
        for (int patch = 0; patch < 8; patch++) {
            int x = random.nextInt(WIDTH), z = random.nextInt(WIDTH);
            int distance = 2 + random.nextInt(6), radius = 1 + random.nextInt(2);
            int dx = sign(random), dz = sign(random);
            boolean followsX = random.nextInt(2) == 0;
            for (int step = 0; step < distance; step++) {
                for (int col = Math.max(0, x-radius); col <= Math.min(WIDTH-1, x+radius); col++) {
                    for (int row = Math.max(0, z-radius); row <= Math.min(WIDTH-1, z+radius); row++) {
                        int site = row * WIDTH + col;
                        if (white.get(site) && !dirt.get(site)) {
                            dirt.set(site);
                            if (insertionOrder != null) insertionOrder.add(site);
                        }
                    }
                }
                if (followsX) dz += sign(random);
                else dx += sign(random);
                x += dx;
                z += dz;
                radius = com.stardew.craft.port.PortJava.clamp(radius + sign(random), 1, 4);
            }
        }
        for (int pass = 0; pass < 2; pass++) {
            var remove = new BitSet(WIDTH * WIDTH);
            for (int site = dirt.nextSetBit(0); site >= 0; site = dirt.nextSetBit(site+1)) {
                if (!eligible.get(site) || !validRim(dirt, clear, site % WIDTH, site / WIDTH)) remove.set(site);
            }
            dirt.andNot(remove);
        }
        return dirt;
    }

    // A neighboring non-dirt cell needs a drawable edge tile. Because it is adjacent
    // to the current dirt tile there is always at least one cardinal or diagonal contact.
    private static boolean validRim(BitSet dirt, BitSet clear, int x, int z) {
        for (int row = z-1; row <= z+1; row++) {
            for (int col = x-1; col <= x+1; col++) {
                if (at(dirt,col,row)) continue;
                if (!at(clear,col,row) || at(dirt,col-1,row) && at(dirt,col+1,row)
                        || at(dirt,col,row-1) && at(dirt,col,row+1)) return false;
            }
        }
        return true;
    }

    private static boolean at(BitSet cells, int x, int z) {
        return x >= 0 && x < WIDTH && z >= 0 && z < WIDTH && cells.get(z * WIDTH + x);
    }

    private static int sign(StardewDeterministicRandom random) {
        return random.nextInt(2) == 0 ? -1 : 1;
    }

    private VolcanoDirt() {}
}
