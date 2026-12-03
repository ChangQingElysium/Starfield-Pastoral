package com.stardew.craft.gingerisland;

import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.core.BlockPos;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Objects;
import java.util.zip.GZIPInputStream;

/** Host map at entry to VolcanoDungeon.GenerateEntities. Queries cover static terrain only.
 * The caller applies current objects, crop/terrain features and character bounding boxes with
 * the collision mask of the particular source call. Building here means the xTile layer.
 */
public final class VolcanoEntityTerrain {
    private static final int WIDTH = 64, CELLS = WIDTH * WIDTH;
    private static final byte WHITE = 0, BLACK = 1, BLUE = 2,
            GRAY = 5, CYAN = 6, SOCKET = 7, LOW_WALL = 8, SPIKER = 9;
    private static final int BACK = 0, BUILDINGS = 1, FRONT = 2, ALWAYS_FRONT = 3, PATHS = 4;
    private static final int STONE = 1, DIRT = 2, DIGGABLE = 4, WATER = 8, NO_FURNITURE = 16;
    private static final Source SOURCE = load();

    private final byte[] pixels = new byte[CELLS];
    private final int[] back = new int[CELLS];
    private final BitSet buildings = new BitSet(CELLS);
    private final BitSet front = new BitSet(CELLS);
    private final BitSet alwaysFront = new BitSet(CELLS);
    private final BitSet waterProperty = new BitSet(CELLS);
    private final int layout, start, end;

    /**
     * All destinations, start/end, packed dirt centers and switches are already oriented.
     * Piece rows are [x,z,atlasSize,col,row]. Gate rows are [x,z,buttonCount] in construction
     * order, using the source anchor (the closed barrier is at z+1). Concatenate the selected
     * switches in the same gate order, including the exit. Layout 0 adds its fixed shortcut
     * internally. Floor 5's well/shop overlays occur after GenerateEntities.
     */
    public static VolcanoEntityTerrain build(int layout, boolean mirrored, List<int[]> pieces,
            BlockPos start, BlockPos end, BitSet dirt, List<int[]> gates, List<BlockPos> switches) {
        // This entry point replays chosen terrain without advancing a caller's random stream.
        var terrain = new VolcanoEntityTerrain(layout, mirrored, pieces, start, end,
                StardewDeterministicRandom.create(0, 0, 0), new BitSet());
        terrain.applyDirtAndGates(dirt, gates, switches);
        return terrain;
    }

    /** Builds through both stairs. The incoming stream is immediately after ApplySetPieces. */
    VolcanoEntityTerrain(int layout, boolean mirrored, List<int[]> pieces, BlockPos startPos, BlockPos endPos,
            StardewDeterministicRandom random, BitSet canisterGround) {
        this.layout = Objects.checkIndex(layout, SOURCE.layouts.length);
        start = site(startPos);
        end = site(endPos);
        boolean mirror = mirrored && layout != 0 && layout != 31;
        Arrays.fill(back, 1); // All six PlaceGroundTile rolls have identical placement properties.
        for (int i = 0; i < CELLS; i++) {
            byte pixel = SOURCE.layouts[layout][mirror ? i ^ 63 : i];
            pixels[i] = pixel == SOCKET ? WHITE : pixel;
        }
        for (int[] piece : pieces) applyPiece(piece[0], piece[1], piece[2], piece[3], piece[4], canisterGround);
        walls(BLACK, 4, random);
        walls(LOW_WALL, 1, random);
        // GenerateBlobs(Blue, fill_center:true): all 16 cardinal masks and all four
        // NW/NE center variants have a Buildings tile, none has Shadow or Passable.
        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < WIDTH; z++) {
                int i = cell(x, z);
                if (pixels[i] == BLUE) {
                    random.nextDouble(); // ApplyToColor: one light roll per lava pixel.
                    back[i] = 4;
                    waterProperty.set(i);
                    buildings.set(i);
                }
            }
        }
        entrance(start % WIDTH, start / WIDTH);
        exit(end % WIDTH, end / WIDTH, true);
    }

    BitSet generateDirt(int[][] sockets, StardewDeterministicRandom random, List<Integer> order) {
        if (layout == 0 || layout == 31) return new BitSet();
        var white = new BitSet(CELLS);
        for (int i = 0; i < CELLS; i++) {
            if (pixels[i] == WHITE) white.set(i);
        }
        var clear = (BitSet) white.clone();
        clear.andNot(buildings);
        var eligible = (BitSet) clear.clone();
        for (int[] socket : sockets) {
            int extent = socket[3]; // Full yellow rectangle, even when a smaller atlas piece fits.
            for (int dz = 0; dz < extent; dz++) {
                int first = cell(socket[0], socket[1] + dz);
                eligible.clear(first, first + extent);
            }
        }
        return VolcanoDirt.generate(white, clear, eligible, random, order);
    }

    void applyDirtAndGates(BitSet dirt, List<int[]> gates, List<BlockPos> switches) {
        if (dirt.length() > CELLS) throw new IllegalArgumentException("Invalid volcano dirt coordinates");
        if (layout != 0 && layout != 31) applyDirt(dirt);
        int nextButton = 0;
        for (int[] gate : gates) {
            gate(gate[0], gate[1]);
            for (int n = 0; n < gate[2]; n++) {
                // setMapTile changes the Back index but retains any instance Water property.
                back[site(switches.get(nextButton++))] = 496;
            }
        }
        if (nextButton != switches.size()) throw new IllegalArgumentException("Gate button count mismatch");
        if (layout == 0) entranceFloor();
    }

    /** Static CanItemBePlacedHere for a non-passable item. Front/AlwaysFront are irrelevant.
     * Export verifies that dungeon indices have no Passable/Shadow properties.
     */
    public boolean item(int i) {
        return valid(i) && back[i] >= 0 && !buildings.get(i) && !waterProperty.get(i)
                && (properties(i) & (WATER | NO_FURNITURE)) == 0;
    }

    /** Both modes of isTileClearForMineObjects; barrels use false, stones true.
     * The caller applies the main entity loop's wider start/end exclusion (radius five).
     */
    public boolean mineObject(int i, boolean ignoreRuins) {
        if (!item(i) || nearStairs(i % WIDTH, i / WIDTH, 2)) return false;
        return pixels[i] != GRAY && !front.get(i) && (properties(i) & STONE) != 0
                && (!ignoreRuins || back[i] < 384);
    }

    public boolean diggable(int i) {
        return valid(i) && (properties(i) & DIGGABLE) != 0;
    }

    /** The monster branch checks Back index 25, including soil painted in a room atlas. */
    public boolean duggySoil(int i) {
        return valid(i) && back[i] == 25;
    }

    /** LavaLurk.IsLavaTile uses Back Water (instance or index property). */
    public boolean lava(int i) {
        return valid(i) && (waterProperty.get(i) || (properties(i) & WATER) != 0);
    }

    /** tryToAddOreClumps, before the ore variant draw or recursive placement. */
    public boolean clumpCenter(int i) {
        return item(i) && !front.get(i) && !diggable(i);
    }

    /** Utility.recursiveObjectPlacement with terrainToExclude="Dirt", including the seed itself. */
    public boolean clumpSpread(int i) {
        // The sheet's only non-null Type values are Stone and Dirt.
        return valid(i) && !buildings.get(i) && !front.get(i) && !alwaysFront.get(i) && !lava(i)
                && (properties(i) & (STONE | DIRT)) == STONE;
    }

    private static boolean valid(int i) {
        return i >= 0 && i < CELLS;
    }

    private static int site(BlockPos pos) {
        if (!inside(pos.getX(), pos.getZ())) throw new IllegalArgumentException("Off-map volcano tile " + pos);
        return cell(pos.getX(), pos.getZ());
    }

    private int properties(int i) {
        return back[i] < 0 ? 0 : SOURCE.properties[back[i]];
    }

    private boolean nearStairs(int x, int z, int radius) {
        return near(x, z, start, radius) || near(x, z, end, radius);
    }

    private static boolean near(int x, int z, int point, int radius) {
        return Math.abs(x - point % WIDTH) <= radius && Math.abs(z - point / WIDTH) <= radius;
    }

    private static boolean inside(int x, int z) {
        return x >= 0 && z >= 0 && x < WIDTH && z < WIDTH;
    }

    private static int cell(int x, int z) {
        return x + WIDTH * z;
    }

    private static void mark(BitSet layer, int x, int z, boolean value) {
        if (inside(x, z)) layer.set(cell(x, z), value);
    }

    private void setBack(int x, int z, int index) {
        if (inside(x, z)) {
            int i = cell(x, z);
            back[i] = index;
            waterProperty.clear(i); // VolcanoDungeon.SetTile creates a fresh StaticTile.
        }
    }

    private void applyPiece(int left, int top, int size, int col, int atlasRow, BitSet canisterGround) {
        Atlas atlas = size > 0 && size < SOURCE.atlases.length ? SOURCE.atlases[size] : null;
        if (atlas == null || !inside(left, top) || !inside(left + size - 1, top + size - 1)
                || col < 0 || col >= atlas.width / size || atlasRow < 0 || atlasRow >= atlas.height / size)
            throw new IllegalArgumentException("Invalid volcano set piece at " + left + "," + top);
        for (int dz = 0; dz <= size; dz++) {
            int row = atlasRow * size + dz;
            if (row >= atlas.height) break;
            for (int dx = 0; dx < size; dx++) {
                int source = col * size + dx + atlas.width * row;
                int x = left + dx, z = top + dz;
                if (!inside(x, z)) continue;
                int dest = cell(x, z);
                if (dz < size) {
                    // Legacy canister scatter uses the clear Stone cells of each piece (including
                    // inherited ground), excluding every Paths marker. Preserve the union on overlap.
                    int paint = atlas.layers[BACK][source];
                    if ((paint < 0 || (SOURCE.properties[paint] & STONE) != 0)
                            && atlas.layers[BUILDINGS][source] < 0 && atlas.layers[FRONT][source] < 0
                            && atlas.layers[PATHS][source] < 0) canisterGround.set(dest);
                    boolean replace = false;
                    for (int layer : atlas.order) {
                        int tile = atlas.layers[layer][source];
                        replace |= tile >= 0;
                        if (!replace) continue;
                        switch (layer) {
                            case BACK -> setBack(x, z, tile);
                            case BUILDINGS -> buildings.set(dest, tile >= 0);
                            case FRONT -> front.set(dest, tile >= 0);
                            case ALWAYS_FRONT -> alwaysFront.set(dest, tile >= 0);
                        }
                    }
                }
                // ApplySetPieces reads an extra Paths row below the override, even across rooms.
                switch (atlas.layers[PATHS][source]) {
                    case 330 -> pixels[dest] = CYAN;
                    case 331 -> pixels[dest] = BLUE;
                    case 333 -> pixels[dest] = BLACK;
                    case 346 -> pixels[dest] = SPIKER;
                }
            }
        }
    }

    private boolean supported(int x, int z, int material, int height) {
        if (!inside(x, z) || pixels[cell(x, z)] != material) return false;
        int count = 1;
        for (int dz = 1; count < height; dz++) {
            if (z + dz >= WIDTH) return true;
            if (pixels[cell(x, z + dz)] != material) break;
            count++;
        }
        for (int dz = 1; count < height; dz++) {
            if (z - dz < 0) return true;
            if (pixels[cell(x, z - dz)] != material) break;
            count++;
        }
        return count >= height;
    }

    private static int heightAt(int[] heights, int x, int z, int height) {
        return inside(x, z) ? heights[cell(x, z)] : height + 1;
    }

    private void walls(int material, int height, StardewDeterministicRandom random) {
        boolean tall = material == BLACK;
        int[] heights = new int[CELLS];
        Arrays.fill(heights, -1);
        // GenerateWalls mutates the pixels in x-major order. Unsupported black becomes
        // chartreuse; unsupported chartreuse becomes white with a single wall and overhang.
        for (int pass = 0; pass <= 1; pass++) {
            for (int x = 0; x < WIDTH; x++) {
                int gap = -1, clearance = tall ? height : 0;
                for (int z = 0; z <= WIDTH; z++) {
                    if (z < WIDTH && pixels[cell(x, z)] == material) {
                        clearance++;
                        continue;
                    }
                    // GenerateWalls rolls a tall variant at every gap, including the sentinel.
                    if (tall && random.nextDouble() < .5) random.nextInt(3);
                    int rise = z == WIDTH ? height : 0;
                    if (z == WIDTH) clearance = height;
                    for (int row = z - 1; row > gap; row--) {
                        int i = cell(x, row);
                        if (clearance < height || (pass == 0 && !supported(x - 1, row, material, height)
                                && !supported(x + 1, row, material, height))) {
                            pixels[i] = tall ? LOW_WALL : WHITE;
                            if (!tall) {
                                random.nextInt(4); // PlaceSingleWall sprite.
                                buildings.set(i);
                                mark(front, x, row - 1, true);
                            }
                        } else if (pass == 1) {
                            buildings.set(i);
                            heights[i] = rise + 1;
                            rise = Math.min(height, rise + 1);
                        }
                    }
                    gap = z;
                    clearance = 0;
                }
            }
        }
        for (int i = 0; i < CELLS; i++) {
            random.nextInt(tall ? 4 : 1); // A variant draw for all 4096 cells, including gaps.
            int h = heights[i];
            if (h < 0) continue;
            int x = i % WIDTH, z = i / WIDTH;
            int left = heightAt(heights, x - 1, z, height);
            int right = heightAt(heights, x + 1, z, height);
            // Source's right branch takes precedence even when both sides are lower.
            int dx = right < h ? 1 : -1;
            int side = dx == 1 ? right : left;
            if (side < h) {
                boolean corner = side == height;
                if (side != height) {
                    if (side >= 0) front.set(i);
                    if (side == -1 && z + 1 < WIDTH && heightAt(heights, x + dx, z + 1, height) >= 0
                            && heights[i + WIDTH] >= 0) {
                        corner = true;
                        if (!tall) front.set(i);
                    }
                }
                if (tall && corner) {
                    if (left == -1 || right == -1) front.set(i);
                    if (left == height || right == height) alwaysFront.set(i);
                }
            }
            if (heightAt(heights, x, z - 1, height) == -1) front.set(i - WIDTH);
        }
    }

    private void stairClear(int x, int z, int first, int last, boolean clearBack) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = first; dz <= last; dz++) {
                if (clearBack) setBack(x + dx, z + dz, -1);
                mark(buildings, x + dx, z + dz, false);
                mark(front, x + dx, z + dz, false);
            }
        }
    }

    private void entrance(int x, int z) {
        stairClear(x, z, 0, 3, true);
        mark(front, x, z - 1, false);
        for (int dz = 0; dz <= 3; dz++) {
            mark(buildings, x - 1, z + dz, true);
            mark(buildings, x + 1, z + dz, true);
        }
        setBack(x, z, 286);
        setBack(x, z + 1, 302);
        mark(front, x, z + 2, true);
        mark(buildings, x, z + 3, true);
    }

    private void exit(int x, int z, boolean stairs) {
        stairClear(x, z, -4, 0, stairs);
        for (int dz = -4; dz <= 0; dz++) {
            mark(buildings, x - 1, z + dz, true);
            mark(buildings, x + 1, z + dz, true);
            if (stairs && dz > -4) setBack(x, z + dz, 12 + (19 + dz) * 16);
        }
        mark(buildings, x, z - 3, true);
        mark(buildings, x, z - 4, true);
        for (int dx = -1; dx <= 1; dx++) mark(alwaysFront, x + dx, z - 4, true);
    }

    private void gate(int x, int z) {
        setBack(x, z + 1, 547);
        for (int dx = -1; dx <= 1; dx++) {
            mark(alwaysFront, x + dx, z - 1, true);
            mark(buildings, x + dx, z + 1, true); // DwarfGate.ApplyTiles closes the center at z+1.
            if (dx != 0) {
                mark(buildings, x + dx, z, true);
                mark(front, x + dx, z - 1, true);
                mark(alwaysFront, x + dx, z - 2, true);
            }
        }
    }

    private void entranceFloor() {
        exit(40, 48, false);
        for (int z = 44; z <= 46; z++) buildings.clear(cell(40, z));
        for (int dx = -1; dx <= 1; dx++) {
            front.clear(cell(40 + dx, 43));
            for (int z = 43; z <= 45; z++) alwaysFront.set(cell(40 + dx, z));
        }
        for (int z = 45; z <= 47; z++) back[cell(40, z)] = 60;
        back[cell(40, 48)] = 555;
        gate(40, 48);
        back[cell(40, 51)] = 496;
        for (int z = 29; z <= 32; z++) buildings.set(cell(34, z));
        exit(44, 50, true);
        entrance(6, 48);
    }

    private void applyDirt(BitSet dirt) {
        for (int i = 0; i < CELLS; i++) {
            int x = i % WIDTH, z = i / WIDTH;
            if (dirt.get(i)) setBack(x, z, 25);
            else if (pixels[i] == WHITE && !buildings.get(i)) {
                int border = dirtBorder(dirt, x, z);
                if (border >= 0) setBack(x, z, border);
            }
        }
    }

    private static boolean hasDirt(BitSet dirt, int x, int z) {
        return inside(x, z) && dirt.get(cell(x, z));
    }

    private static int dirtBorder(BitSet dirt, int x, int z) {
        boolean left = hasDirt(dirt, x - 1, z), right = hasDirt(dirt, x + 1, z);
        boolean up = hasDirt(dirt, x, z - 1), down = hasDirt(dirt, x, z + 1);
        if ((up && down) || (left && right)) return -1;
        if (left) return up ? 59 : down ? 27 : 26;
        if (right) return up ? 43 : down ? 11 : 24;
        if (up) return 41;
        if (down) return 9;
        if (hasDirt(dirt, x - 1, z - 1)) return 42;
        if (hasDirt(dirt, x + 1, z - 1) || hasDirt(dirt, x - 1, z + 1)) return 40;
        if (hasDirt(dirt, x + 1, z + 1)) return 42;
        return -1;
    }

    private record Atlas(int width, int height, int[] order, short[][] layers) {}
    private record Source(byte[] properties, byte[][] layouts, Atlas[] atlases) {}

    private static Source load() {
        String path = "/data/stardewcraft/ginger_island/volcano_entity_terrain.bin";
        try (var in = new DataInputStream(new GZIPInputStream(Objects.requireNonNull(
                VolcanoEntityTerrain.class.getResourceAsStream(path), path)))) {
            byte[] properties = new byte[in.readUnsignedShort()];
            in.readFully(properties);
            byte[][] layouts = new byte[58][CELLS];
            for (byte[] layout : layouts) in.readFully(layout);
            Atlas[] atlases = new Atlas[33];
            for (int n = 0; n < 5; n++) {
                int size = in.readUnsignedByte(), width = in.readUnsignedByte(), height = in.readUnsignedByte();
                int[] order = new int[5];
                short[][] layers = new short[5][width * height];
                for (int j = 0; j < order.length; j++) {
                    order[j] = in.readUnsignedByte();
                    short[] tiles = layers[order[j]];
                    for (int i = 0; i < tiles.length; i++) tiles[i] = in.readShort();
                }
                atlases[size] = new Atlas(width, height, order, layers);
            }
            if (in.read() != -1) throw new IOException("Unexpected trailing volcano terrain data");
            return new Source(properties, layouts, atlases);
        } catch (IOException e) {
            throw new IllegalStateException("Reading " + path, e);
        }
    }
}
