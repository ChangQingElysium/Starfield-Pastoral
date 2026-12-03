package com.stardew.craft.gingerisland;

import com.google.gson.Gson;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import net.minecraft.world.level.ChunkPos;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredRegister;

/** Fixed Caldera map. Source cells are world X/Z; generate only the chunks a visitor actually loads. */
public final class CalderaTerrain extends FlatLevelSource {
    public static final DeferredRegister<Codec<? extends ChunkGenerator>> GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR,"stardewcraft");
    private static final Codec<CalderaTerrain> TERRAIN_CODEC = RecordCodecBuilder.create(i -> i.group(
            FlatLevelGeneratorSettings.CODEC.fieldOf("settings").forGetter(CalderaTerrain::settings),
            com.stardew.craft.port.PortCodecs.optionalFieldOf(com.mojang.serialization.Codec.BOOL, "high_basin", false).forGetter(g -> g.highBasin)
    ).apply(i,CalderaTerrain::new));
    static {
        GENERATORS.register("caldera", () -> TERRAIN_CODEC);
        GENERATORS.register("island_template", () -> com.stardew.craft.dimension.IslandTemplateTerrain.CODEC);
    }
    public static final int SEA_LEVEL = 52;
    private static final int LAVA = 93;
    private record Feature(BlockPos position, BlockState state) {}
    private record Landscape(int min, int size, int[][] columns, String[][][] palms) {}
    private record Footprint(int left, int north, int width, int depth, int[] columns, int[][] plants) {
        int at(int x, int z) {
            int dx = x - left, dz = z - north;
            return dx >= 0 && dz >= 0 && dx < width && dz < depth ? columns[dz * width + dx] : 0;
        }
    }
    // A finite palette avoids allocating a height/material pair for every lookup.
    private static final int[][] FOOTHILL_COLUMNS = new int[128 * 8][2];
    static {
        for (int i = 0; i < FOOTHILL_COLUMNS.length; i++) {
            FOOTHILL_COLUMNS[i][0] = i / 8;
            FOOTHILL_COLUMNS[i][1] = i % 8;
        }
    }
    private static final class Surface {
        static final RimRow[] RIM = read("caldera_rim", RimRow[].class);
        static final Landscape MAP = read("caldera_landscape", Landscape.class);
        static final Footprint FLANKS = read("caldera_foothills", Footprint.class);
        static final java.util.Set<Long> FLANK_CHUNKS = flankChunks();
        static final Map<ChunkPos,List<Planting>> GROVES = foothillPlants();

        private static java.util.Set<Long> flankChunks() {
            var chunks = new java.util.HashSet<Long>();
            for (int i = 0; i < FLANKS.columns.length; i++) {
                if (FLANKS.columns[i] == 0) continue;
                int x = FLANKS.left + i % FLANKS.width;
                int z = FLANKS.north + i / FLANKS.width;
                chunks.add(ChunkPos.asLong(x >> 4, z >> 4));
            }
            return java.util.Set.copyOf(chunks);
        }
        static final Map<ChunkPos,List<Feature>> FEATURES = byChunk(features());
        private static Map<ChunkPos,List<Feature>> byChunk(Map<Long,BlockState> cells) {
            var chunks = new HashMap<ChunkPos,List<Feature>>();
            cells.forEach((key,state) -> {
                var pos = BlockPos.of(key);
                chunks.computeIfAbsent(new ChunkPos(pos), unused -> new ArrayList<>()).add(new Feature(pos,state));
            });
            return chunks;
        }
        private static <T> T read(String file, Class<T> type) {
            try (var stream = CalderaTerrain.class.getResourceAsStream("/data/stardewcraft/ginger_island/" + file + ".json");
                 var reader = new InputStreamReader(java.util.Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
                return new Gson().fromJson(reader, type);
            } catch (Exception ex) { throw new IllegalStateException("Cannot load summit terrain",ex); }
        }
    }
    private final boolean highBasin;

    public CalderaTerrain(FlatLevelGeneratorSettings settings, boolean highBasin) {
        super(settings);
        this.highBasin = highBasin;
    }

    private int[] terrainColumn(int x, int z) {
        if (!highBasin) return column(x, z);
        int value = HighBasin.MAP.at(x, z);
        return value == 0 ? SEA_BED : FOOTHILL_COLUMNS[value];
    }

    private static final class HighBasin {
        static final Footprint MAP;
        static {
            try (var stream = CalderaTerrain.class.getResourceAsStream("/data/stardewcraft/ginger_island/caldera_high_basin.json.gz");
                 var reader = new InputStreamReader(new java.util.zip.GZIPInputStream(
                         java.util.Objects.requireNonNull(stream)), StandardCharsets.UTF_8)) {
                MAP = new Gson().fromJson(reader, Footprint.class);
            } catch (java.io.IOException e) {
                throw new IllegalStateException("Cannot load Caldera shoreline", e);
            }
        }
    }

    private record Landmark(Map<Long,BlockState> before, Map<Long,BlockState> after) {}

    private static final class BasinStructures {
        static final List<Landmark> LANDMARKS;
        static final Map<Long,BlockState> FINAL_AT_OVERLAPS;
        static final int FIRST_SHORE_PATCH;
        static final int CROWN_LANDMARK;
        static final int SIDE_RIM_LANDMARK;
        static final int CLIFF_CARVING_LANDMARK;
        static final int FLANK_PEAKS_LANDMARK;
        static final int SOUTH_GARDEN;
        static final int SOUTH_SPURS;
        static final int CARVING_CORNICE;
        static final int LAKE_INLETS;
        static final int SOUTH_WATERLINE;
        static final int INSCRIPTION_SHOULDERS;
        static final int NORTH_DIVIDE;
        static final int CRATER_SIDES;
        static final int SOUTH_LANDING;
        static final int LAKE_PLATFORMS;
        static final int CARVING_FOOT;
        static final int NORTH_BAYS;
        static final int LAKESIDE_PALMS;
        static final int NORTH_ROCK_FACE;
        static final int APPROACH_RIDGE;
        static final int UPPER_INLETS;
        static final int NORTH_HEADLANDS;
        static final int FORGE_INLETS;
        static final int SOUTH_FORKS;
        static final int NORTH_TALUS;
        static final int WEST_CAUSEWAY;
        static final int PASSAGE_MOUTHS;
        static final Map<ChunkPos,List<Feature>> FEATURES;
        static {
            var cells = highFeatures();
            var landmarks = new ArrayList<Landmark>();
            applyDesign(cells, landmarks, foundry());
            var ledge = carvingLedge();
            var monument = GingerIslandBlocks.get("ginger_caldera_monument");
            // Its base extends a full cell below the origin. Burying an
            // extension would trigger multiblock removal in visited chunks.
            ledge.keySet().removeIf(key -> cells.containsKey(key) && cells.get(key).is(monument));
            applyDesign(cells, landmarks, ledge);
            // Grove pairs at the north saddle, then the lower southern bank.
            int[][] crowns = {{11,0,2},{32,-2,1},{-3,8,0},{48,5,2},{8,61,0},{34,64,1}};
            for (var site : crowns) applyDesign(cells, landmarks, summitPalm(cells,site));
            FIRST_SHORE_PATCH = landmarks.size();
            // Caldera southern bank. The western shelf turns in toward the shortcut.
            // The longer eastern bank has two separate stands and an exposed rock saddle.
            applyDesign(cells, landmarks, shoreShelf(cells, 4, new int[]{48,48,49,49,49,50,50,51,52},
                    new int[]{95,96,96,97,97,97,96,96,95},
                    new int[][]{{4,49,0,2},{6,49,1,1},{8,50,0,0},{10,51,2,1},{12,53,1,3}}));
            applyDesign(cells, landmarks, shoreShelf(cells, 33, new int[]{53,52,51,51,51,50,50,50},
                    new int[]{96,97,97,98,98,97,97,96},
                    new int[][]{{33,54,2,0},{35,52,0,2},{37,52,1,1},{39,51,0,0}}));
            applyDesign(cells, landmarks, shoreShelf(cells, 44, new int[]{50,50,50,49,49,50,49,49,48,48,49},
                    new int[]{95,96,97,97,98,98,98,97,97,96,96},
                    new int[][]{{45,51,1,0},{47,50,0,2},{49,51,2,3},{51,50,0,0},{53,49,1,1}}));
            applyDesign(cells, landmarks, northEscarpment());
            CROWN_LANDMARK = landmarks.size();
            applyDesign(cells, landmarks, inscriptionCrest(cells));
            // On the southwest face the wash opens below the shortcut; on the
            // east the bluff splits around a longer, diagonal drainage line.
            applyDesign(cells, landmarks, southWash(cells, 60,
                    new int[]{6,6,5,5,4,3,3,2,2,1,0,-1,-1,-2,-3,-4,-4,-5},
                    new int[]{1,1,2,2,3,3,3,4,4,4,4,3,3,3,2,2,1,1}));
            applyDesign(cells, landmarks, southWash(cells, 58,
                    new int[]{40,40,41,42,42,43,44,44,45,46,47,47,48,49,50,50,51,52,53,54,54},
                    new int[]{1,2,2,2,3,3,4,4,5,5,5,5,4,4,4,3,3,3,2,1,1}));
            SIDE_RIM_LANDMARK = landmarks.size();
            // Each transverse section gives Z, crest X, crest Y, and the
            // width of the cap toward the lake. Taper it into the low saddles.
            applyDesign(cells, landmarks, rimShoulder(cells, -1, new int[][]{
                    {6,0,100,1}, {9,1,103,2}, {12,1,104,4}, {15,0,104,4},
                    {18,-3,102,2}, {21,-7,101,1}, {24,-11,101,2},
                    {27,-13,103,2}, {31,-14,103,3}, {35,-13,100,1},
                    {38,-12,100,2}, {41,-11,99,2}, {44,-10,96,1}, {46,-9,94,0}}));
            applyDesign(cells, landmarks, rimShoulder(cells, 1, new int[][]{
                    {6,46,102,1}, {9,45,103,2}, {12,46,104,4}, {16,49,104,5},
                    {19,54,103,3}, {22,59,102,2}, {25,63,102,2},
                    {28,65,102,4}, {31,65,102,4}, {34,64,101,3},
                    {37,64,99,1}, {40,65,99,2}, {43,65,100,2},
                    {46,62,97,1}, {48,61,94,0}}));
            CLIFF_CARVING_LANDMARK = landmarks.size();
            applyDesign(cells, landmarks, cliffCarving(cells));
            FLANK_PEAKS_LANDMARK = landmarks.size();
            // West: the shorter, sharper horn above the inlet. East: a broad
            // dome with a second nose descending toward the outside of the lake.
            applyDesign(cells, landmarks, headlandPeak(cells, -6,
                    new int[]{99,100,101,102,103,105,106,107,108,108,107,106,105,104,102,101,100},
                    new int[]{10,10,11,11,12,12,12,13,13,13,13,12,12,11,11,10,10}));
            applyDesign(cells, landmarks, headlandPeak(cells, 34,
                    new int[]{100,101,102,103,104,105,107,108,108,109,109,110,109,109,108,107,106,106,105,103,102,100},
                    new int[]{9,9,10,11,11,12,12,12,13,13,13,13,12,12,12,12,11,11,10,10,10,9}));
            SOUTH_GARDEN = landmarks.size();
            southGarden(cells, landmarks);
            // Low broken edges along the west elbow, treasure spit and southern neck.
            applyDesign(cells, landmarks, pathLedge(cells, new int[][]{
                    {35,4,7},{36,2,3},{37,1,1},{38,0,0},{39,-1,-1},{40,-1,-1},
                    {38,6,8},{38,10,11},{39,10,11},{40,11,12},{41,12,14}}));
            applyDesign(cells, landmarks, pathLedge(cells, new int[][]{
                    {31,26,28},{32,29,29},{33,30,31},{34,32,32},{35,32,33},
                    {36,30,32},{37,27,29},{38,25,25}}));
            applyDesign(cells, landmarks, pathLedge(cells, new int[][]{
                    {41,22,23},{42,24,24},
                    {43,24,24},{45,20,20},{47,20,20},{48,19,20},{49,19,19},{50,19,19}}));
            SOUTH_SPURS = landmarks.size();
            // The lower face is hidden in the top-down map. Extend its two
            // incised valleys downhill, with shorter shelves on the west bank.
            southSpur(cells, landmarks, new int[][]{
                    {54,-12,1,2,0},{57,-11,4,3,3},{61,-9,5,3,5},{64,-10,5,4,6},
                    {67,-12,4,4,5},{70,-14,3,5,4},{73,-17,2,3,2},{76,-18,1,2,0}});
            southSpur(cells, landmarks, new int[][]{
                    {57,-6,2,1,0},{61,-4,3,2,-2},{65,-3,3,3,-4},
                    {69,-6,3,2,-4},{73,-8,4,2,-3},{76,-12,3,2,0}});
            southSpur(cells, landmarks, new int[][]{
                    {61,13,2,2,0},{65,13,3,3,2},{68,12,4,4,3},{71,10,3,3,5},
                    {73,8,3,2,4},{76,6,2,2,2},{79,5,2,1,0}});
            southSpur(cells, landmarks, new int[][]{
                    {57,31,2,2,0},{60,30,3,3,-2},{64,28,4,3,-3},{67,29,3,3,-4},
                    {70,32,4,3,-5},{74,34,3,4,-3},{78,34,2,3,0}});
            southSpur(cells, landmarks, new int[][]{
                    {57,36,2,2,0},{60,35,4,4,3},{64,34,4,3,5},{67,36,4,4,6},
                    {70,39,5,4,5},{73,42,4,4,4},{76,43,3,2,2},{79,45,2,1,0}});
            southSpur(cells, landmarks, new int[][]{
                    {53,53,2,2,0},{56,54,3,4,2},{60,55,4,5,4},{63,57,5,5,6},
                    {66,58,6,4,5},{69,56,5,3,4},{72,55,4,3,3},{76,55,3,2,0}});
            CARVING_CORNICE = landmarks.size();
            carvingCornice(cells, landmarks);
            LAKE_INLETS = landmarks.size();
            // Sections give Z, outward reach from the former waterline, crest Y,
            // and setback of the crest from the new waterline.
            lakeInlet(cells, landmarks, -1, new int[][]{
                    {18,0,100,5}, {21,3,101,5}, {25,6,103,6}, {28,8,104,7},
                    {31,9,103,7}, {34,10,102,6}, {37,13,101,5}, {39,13,100,6},
                    {41,11,99,6}, {43,6,98,5}, {45,0,97,4}});
            lakeInlet(cells, landmarks, 1, new int[][]{
                    {17,0,101,6}, {20,3,102,7}, {23,6,103,7}, {26,8,104,8},
                    {30,9,103,7}, {33,11,102,7}, {36,13,101,6}, {39,14,101,7},
                    {42,13,100,7}, {45,10,100,6}, {47,7,99,6}, {49,4,98,5}, {52,0,96,4}});
            SOUTH_WATERLINE = landmarks.size();
            // Last wet Z at each X: a short shelf under the west planting, the
            // notch beside the main stair, and the longer shelf under the east grove.
            southWaterline(cells, landmarks, 5, new int[]{
                    47,46,45,44,44,45,47,50,52,54});
            southWaterline(cells, landmarks, 24, new int[]{
                    52,53,54,55,56,55,54,53,52,51,50});
            southWaterline(cells, landmarks, 36, new int[]{
                    50,49,48,48,49,50,50,49,47,46,45,44,44,45,46,47,48,48,49,48});
            INSCRIPTION_SHOULDERS = landmarks.size();
            // X, ridge height, ridge Z, and lake-facing break in slope, from the
            // two saddles to the lower corners of the engraved panel.
            inscriptionShoulder(cells, landmarks, new int[][]{
                    {5,101,8,12},{8,102,8,11},{11,104,7,12},{13,107,7,13},
                    {15,108,8,14},{17,108,9,13},{19,109,8,12},{21,110,7,11}});
            inscriptionShoulder(cells, landmarks, new int[][]{
                    {24,110,7,11},{27,108,8,12},{30,108,8,13},{32,107,9,14},
                    {34,105,10,14},{36,102,9,12},{38,101,7,11},{40,101,7,10}});
            NORTH_DIVIDE = landmarks.size();
            // Sections across the Caldera skyline: X, crest Z, elevation and
            // width of the exposed cap. The central rise carries the carving.
            northDivide(cells, landmarks, new int[][]{
                    {-24,11,95,1},{-18,7,100,2},{-12,2,107,2},{-8,-4,111,3},
                    {-4,-6,113,3},{0,-7,112,2},{5,-8,107,1},{8,-8,108,2},
                    {12,-9,112,3},{16,-9,117,3},{21,-9,121,3},{24,-8,122,3},
                    {27,-9,120,3},{32,-10,115,2},{36,-11,110,1},{40,-10,111,2},
                    {44,-9,115,3},{49,-10,117,4},{53,-8,115,3},{58,-4,112,3},
                    {64,2,106,2},{69,8,100,1},{75,12,95,1}});
            CRATER_SIDES = landmarks.size();
            // The side walls of Caldera.tmx connect the northern shoulders to the
            // planted south bank. Stations give crest X/Z and height above datum.
            craterSide(cells, landmarks, -1, new int[][]{
                    {-4,12,100},{-9,17,105},{-15,20,109},{-17,24,111},{-18,28,107},
                    {-18,31,103},{-22,33,106},{-26,36,109},{-27,39,108},
                    {-24,42,104},{-19,45,101},{-11,48,98},{-7,51,94}});
            craterSide(cells, landmarks, 1, new int[][]{
                    {48,13,99},{54,16,104},{60,19,109},{65,21,112},{68,24,111},
                    {69,28,106},{70,30,104},{73,32,106},{77,34,109},{79,38,112},
                    {79,41,111},{77,44,107},{73,47,103},{66,50,100},{60,52,97},{55,53,94}});
            SOUTH_LANDING = landmarks.size();
            applyDesign(cells, landmarks, southLanding(cells));
            LAKE_PLATFORMS = landmarks.size();
            // Caldera.tmx: the casting sits on a fan of dry rock. The fan
            // narrows before a second, east-facing spit bearing the chest.
            // Keep the pipe outlets in lava on both sides of the northern seat.
            lakePlatform(cells, landmarks, new int[][] {
                    {24,19,26,20,25}, {25,16,29,19,27}, {26,14,31,16,29},
                    {27,14,30,15,28}, {28,15,28,17,26}, {29,17,26,20,25},
                    {30,20,25,22,24}}, new int[][] {
                    {25,19,20}, {26,16,21}, {27,16,20}, {28,18,19}});
            lakePlatform(cells, landmarks, new int[][] {
                    {30,27,29,28,28}, {31,24,33,27,31}, {32,24,35,26,33},
                    {33,23,37,25,35}, {34,23,39,25,37}, {35,23,39,25,37},
                    {36,23,37,25,36}, {37,23,36,24,33}, {38,24,32,25,30},
                    {39,24,28,25,26}}, new int[][] {
                    {32,31,32}, {33,30,35}, {34,31,37}, {35,32,36}, {36,32,34}});
            CARVING_FOOT = landmarks.size();
            // Two tongues of bedrock under the Caldera inscription. Keep the
            // recess between them open to the lake and the monkey's pool wet.
            carvingFoot(cells, landmarks, 9,
                    new int[]{12,13,13,13,14,14,15,14,14,13,12},
                    new int[]{96,97,97,96,96,97,98,97,98,97,96});
            carvingFoot(cells, landmarks, 27,
                    new int[]{12,13,13,14,15,15,15,14,14,13,12,13,14},
                    new int[]{96,97,98,98,97,97,96,96,97,98,97,96,95});
            NORTH_BAYS = landmarks.size();
            // First wet Z from west to east. The shorter western recess pinches
            // into a rock nose; the eastern recess opens twice under the long ridge.
            var bayContact = GingerIslandBlocks.get("ginger_caldera_wall");
            northBay(cells, landmarks, bayContact, -12, new int[]{
                    35,32,27,24,21,19,17,16,15,14,14,13,13,13,14,15,16,17,18,18,18});
            northBay(cells, landmarks, bayContact, 38, new int[]{
                    18,18,17,16,15,14,13,13,14,15,16,16,15,14,13,12,12,12,13,14,15,17,19,22,26,32,35});
            LAKESIDE_PALMS = landmarks.size();
            // The Caldera side groves stand between the southern garden and the
            // distant engraved ridge. There is open water between their crowns.
            int[][] lakesidePalms = {
                    {-12,100,23,1}, {-19,98,42,0}, {-7,97,49,2},
                    {59,100,14,2}, {71,103,33,1}, {62,97,47,0}
            };
            for (var site : lakesidePalms) {
                var tree = new HashMap<Long,BlockState>();
                palm(tree, site[0], site[1], site[2], site[3]);
                gardenPlant(cells, landmarks, tree, new BlockPos(site[0], site[1] - 1, site[2]));
            }
            NORTH_ROCK_FACE = landmarks.size();
            // X, front of the ochre cap, lakeward toe, cap elevation. The two
            // broken spurs bracket the shorter recessed bed below the carving.
            northRockFace(cells, landmarks, new int[][] {
                    {1,9,11,99}, {4,12,15,102}, {7,14,18,104}, {10,14,19,105},
                    {12,13,17,103}, {14,12,13,102}, {16,11,12,101},
                    {19,12,13,101}, {21,12,14,101}, {24,11,13,101},
                    {26,12,14,101}, {29,13,16,102}, {32,15,19,104},
                    {34,16,20,105}, {37,15,18,104}, {40,13,16,102},
                    {43,11,14,101}, {46,10,12,100}
            });
            APPROACH_RIDGE = landmarks.size();
            applyDesign(cells, landmarks, approachRidge(cells));
            UPPER_INLETS = landmarks.size();
            // First wet Z across the two gulfs. Leave a planted spur between
            // the eastern recesses and a longer dry shoulder under the west grove.
            northBay(cells, landmarks, bayContact, -15, new int[]{
                    36,36,33,29,26,21,17,15,13,14,15,15,14,14,13,12,11,8,5,6,7,8,9,11,14},
                    new BlockPos(5,101,14), new BlockPos(5,102,14), new BlockPos(5,103,14),
                    new BlockPos(5,101,15), new BlockPos(5,102,15));
            northBay(cells, landmarks, bayContact, 36, new int[]{
                    15,12,9,6,4,6,9,10,11,12,12,13,13,12,12,11,11,10,9,14,17,18,19,20,20,23,27,30,35,35,35,35}, new BlockPos(60,98,33));
            // The old eastern cliff palm has an empty wall socket. The
            // adjoining rock course already rests on the red bed at this height.
            var palmRoot = new BlockPos(65,98,31);
            var socket = palmRoot.west();
            applyDesign(cells, landmarks, Map.of(palmRoot.asLong(), planned(cells,palmRoot),
                    socket.below().asLong(), planned(cells,socket.below()),
                    socket.north().asLong(), planned(cells,socket.north()),
                    socket.asLong(), planned(cells,socket.north())));
            NORTH_HEADLANDS = landmarks.size();
            // The western knob has a short, steep inner face. The higher eastern
            // headland trails towards the sea before it joins the side wall.
            craterRimRock(cells, landmarks, Direction.NORTH, new int[][]{
                    {-26,9,94}, {-21,7,101}, {-17,6,107}, {-14,5,111}, {-12,4,113},
                    {-10,4,111}, {-7,3,106}, {-4,2,101}, {0,1,100}});
            craterRimRock(cells, landmarks, Direction.NORTH, new int[][]{
                    {42,2,101}, {46,1,103}, {49,0,107}, {53,1,111}, {56,1,114},
                    {59,2,114}, {62,3,111}, {65,6,108}, {67,9,103}, {70,12,97}});
            plantRidgePalms(cells, landmarks, new int[][]{{-18,5,0},{52,2,1}});
            FORGE_INLETS = landmarks.size();
            // Leave a tongue below each end of the carving. Between the tongues
            // the open lava separates the four copper outlets from the north bank.
            var forgeContact = GingerIslandBlocks.get("ginger_volcano_wall");
            northBay(cells, landmarks, forgeContact, 10, new int[]{
                    19,17,15,13,12,10,10,11,11,12,13,14,14});
            northBay(cells, landmarks, forgeContact, 23, new int[]{
                    14,13,12,11,10,10,11,11,12,14,16,18,19}, new BlockPos(28,101,14), new BlockPos(29,101,14));
            SOUTH_FORKS = landmarks.size();
            // Transverse cuts through the existing slope. Each row gives Z
            // then pairs of X and relief in half blocks. Zero at each end
            // ties the beds back to the unaltered shoulders.
            foldedSlope(cells, landmarks, new int[][]{
                    {71, 4,0, 9,0, 13,0, 17,0, 23,0, 27,0, 33,0},
                    {75, 4,0, 9,2, 13,7, 17,-4, 23,0, 27,3, 33,0},
                    {78, 3,0, 10,6, 15,-3, 19,9, 21,8, 25,-2, 33,0},
                    {80, 2,0, 8,5, 13,-5, 18,10, 21,6, 25,-4, 31,0},
                    {83, 1,0, 5,6, 10,-4, 14,8, 18,3, 24,-4, 29,0},
                    {86, 1,0, 4,3, 8,-3, 12,5, 15,2, 21,-2, 26,0},
                    {89, 2,0, 4,0, 6,0, 9,0, 14,-2, 18,2, 24,0},
                    {93, 0,0, 3,0, 6,0, 9,0, 13,0, 17,0, 23,0}});
            foldedSlope(cells, landmarks, new int[][]{
                    {55, 47,0, 54,0, 60,0, 65,0, 71,0},
                    {59, 46,0, 54,-2, 60,4, 64,1, 71,0},
                    {63, 45,0, 52,-4, 58,6, 64,-3, 71,0},
                    {66, 46,0, 52,-5, 56,8, 61,-4, 71,0},
                    {70, 44,0, 49,-3, 53,6, 59,-5, 68,0},
                    {74, 43,0, 47,-2, 51,3, 56,-4, 65,0},
                    {79, 42,0, 45,0, 50,0, 53,0, 63,0}});
            foldedSlope(cells, landmarks, new int[][]{
                    {56, -32,0, -26,0, -21,0, -16,0, -11,0},
                    {60, -33,0, -25,2, -21,6, -16,-4, -11,0},
                    {64, -33,0, -27,4, -23,8, -18,-5, -12,0},
                    {67, -34,0, -29,4, -26,6, -20,-3, -14,0},
                    {71, -35,0, -31,2, -28,3, -23,-2, -17,0},
                    {75, -37,0, -33,0, -30,0, -25,0, -19,0}});
            NORTH_TALUS = landmarks.size();
            // Sections along the two short toes visible below the inscribed peak.
            // Each gives X and the Z of the upper bed, break in slope and waterline.
            // The notch at X=15..18 leaves the northern monkey pool open.
            talusBelowCarving(cells, landmarks, new int[][] {
                    {8,7,8,10}, {10,14,16,18}, {12,12,15,18}, {13,12,14,16},
                    {15,10,11,12}, {17,11,12,12}, {19,10,12,14}, {22,10,12,14}});
            talusBelowCarving(cells, landmarks, new int[][] {
                    {23,10,12,14}, {25,10,11,13}, {27,11,13,15}, {29,12,15,18},
                    {31,12,15,17}, {33,13,15,16}, {35,15,17,18}, {38,4,6,8}});
            WEST_CAUSEWAY = landmarks.size();
            // Caldera's west spur has a broad outside elbow and an inner lava
            // pocket. Keep the approach to the shortcut and the old dry tread.
            lakePlatform(cells, landmarks, new int[][] {
                    {33,4,9,5,8}, {34,1,11,3,10}, {35,0,12,1,11},
                    {36,-2,13,0,12}, {37,-2,13,-1,12}, {38,-3,4,-2,3},
                    {39,-3,4,-2,3}, {40,-3,3,-2,2}, {41,-2,3,-1,2},
                    {42,-2,2,-1,2}, {43,-1,2,0,2}, {44,-1,2,0,2}},
                    new int[][] {{35,2,3}, {36,0,3}, {37,0,2}, {38,0,1}});
            // The other end flares into the central tongue on both sides.
            lakePlatform(cells, landmarks, new int[][] {
                    {35,19,21,20,21}, {36,17,21,18,21}, {37,14,21,15,21},
                    {41,14,21,15,21}, {42,16,21,18,21}, {43,18,21,19,21}},
                    new int[0][]);
            PASSAGE_MOUTHS = landmarks.size();
            summitDoor(cells, landmarks, VolcanoSummit.RIDGE_STAIR, true);
            summitDoor(cells, landmarks, VolcanoSummit.WEST_STAIR, false);
            // A newly generated chunk already contains the end of the construction
            // sequence. Record the final state only where a later pass supersedes
            // an earlier one, so replay on a mixed-age summit cannot undo it.
            var overlaps = new HashMap<Long,BlockState>();
            for (var landmark : landmarks) {
                landmark.after.forEach((key, state) -> {
                    var latest = cells.get(key);
                    if (latest != state) overlaps.put(key, latest);
                });
            }
            FINAL_AT_OVERLAPS = Map.copyOf(overlaps);
            LANDMARKS = List.copyOf(landmarks);
            FEATURES = Surface.byChunk(cells);
        }

        private static void applyDesign(Map<Long,BlockState> cells, List<Landmark> landmarks,
                                        Map<Long,BlockState> design) {
            if (design.isEmpty()) return;
            var before = new HashMap<Long,BlockState>();
            design.keySet().forEach(key -> before.put(key,cells.getOrDefault(key,basinRock(BlockPos.of(key)))));
            landmarks.add(new Landmark(Map.copyOf(before),Map.copyOf(design)));
            cells.putAll(design);
        }
    }

    private static BlockState basinRock(BlockPos pos) {
        int x = pos.getX(), z = pos.getZ();
        int[] ground = FOOTHILL_COLUMNS[HighBasin.MAP.at(x,z)];
        return material(x,pos.getY(),z,ground,true);
    }

    private static Map<Long,BlockState> summitPalm(Map<Long,BlockState> occupied, int[] site) {
        var locations = new ArrayList<BlockPos>();
        for (int dx=-3; dx<=3; dx++) {
            for (int dz=-3; dz<=3; dz++) {
                int x = site[0]+dx, z = site[1]+dz;
                int ground = basinHeight(x,z);
                if (ground >= 96) locations.add(new BlockPos(x,ground+1,z));
            }
        }
        locations.sort(java.util.Comparator.comparingInt(p ->
                net.minecraft.util.Mth.square(p.getX()-site[0])+net.minecraft.util.Mth.square(p.getZ()-site[1])));
        for (var p : locations) {
            var parts = new HashMap<Long,BlockState>();
            palm(parts,p.getX(),p.getY(),p.getZ(),site[2]);
            if (parts.keySet().stream().noneMatch(key -> occupied.containsKey(key) || !basinRock(BlockPos.of(key)).isAir()))
                return parts;
        }
        return Map.of();
    }

    private static int basinHeight(int x, int z) { return HighBasin.MAP.at(x,z) / 8; }

    private static Map<Long,BlockState> highFeatures() {
        var map = new HashMap<Long,BlockState>();
        decor(map, "ginger_caldera_forge", VolcanoSummit.FORGE, Direction.SOUTH);
        decor(map, "ginger_caldera_monument", ORIGINAL_CARVING, Direction.SOUTH);
        var chest = ModBlocks.VOLCANO_TREASURE.get().defaultBlockState()
                .setValue(VolcanoTreasureBlock.RARE,true).setValue(VolcanoTreasureBlock.SUMMIT,true);
        map.put(VolcanoSummit.REWARD.asLong(),chest);
        for (var exit : List.of(VolcanoSummit.MAIN_STAIR, VolcanoSummit.WEST_STAIR)) {
            stairCut(exit).forEach((pos,state) -> map.put(pos.asLong(),state));
        }
        var stone = GingerIslandBlocks.get("ginger_north_cliff_block").defaultBlockState();
        var cap = GingerIslandBlocks.get("ginger_north_cliff_slab").defaultBlockState();
        var basalt = GingerIslandBlocks.get("ginger_volcano_wall").defaultBlockState();
        var redRock = GingerIslandBlocks.get("ginger_caldera_floor").defaultBlockState();
        for (int x=10; x<=34; x++) {
            int bay = x<17 ? 17-x : Math.max(0,x-27);
            int shore=6;
            while (shore<18 && HighBasin.MAP.at(x,shore+1)%8 != 2) shore++;
            if (shore>=18) continue;
            int y=98-Math.min(2,bay/3);
            for (int z=shore-2; z<=shore; z++) {
                if (basinHeight(x,z)<y-1) continue;
                map.put(new BlockPos(x,y,z).asLong(),redRock);
                map.put(new BlockPos(x,y+1,z).asLong(),stone);
            }
            // Two blunt buttresses flank the hollow over the northern water.
            boolean toe=x>=13 && x<=16 || x>=27 && x<=30;
            var lip=new BlockPos(x,y+1,shore+1);
            map.put(lip.asLong(),cap);
            if (toe) {
                for (int height = LAVA + 1; height <= y; height++) {
                    map.put(new BlockPos(x,height,shore+1).asLong(),height == y ? basalt : redRock);
                }
            }
        }
        // Sloping palms grow out of the rim at the edges of the two shoulders.
        int[][] palms = {{-8,7},{5,3},{15,-2},{32,0},{45,6},{58,9},
                {-12,18},{62,19},{-15,30},{65,32},{-12,45},{62,48}};
        for (var site : palms) placeHighCliffPalm(map, site[0], site[1]);
        String[] leaves = {"ginger_island_broadleaf_rosette","ginger_island_yellowgreen_leaf_clump","ginger_island_curled_fern"};
        for (int[] site : HighBasin.MAP.plants) {
            var root = new BlockPos(site[0], basinHeight(site[0],site[1])+1,site[1]);
            var parts = new HashMap<Long,BlockState>();
            if (site[2]<3) palm(parts,root.getX(),root.getY(),root.getZ(),site[2]);
            else decor(parts,leaves[site[2]-3],root,Direction.from2DDataValue(site[3]));
            if (parts.keySet().stream().anyMatch(key -> {
                var pos=BlockPos.of(key);
                return map.containsKey(key) || pos.getY()<=basinHeight(pos.getX(),pos.getZ());
            })) continue;
            map.putAll(parts);
        }
        return map;
    }

    private static Map<Long,BlockState> foundry() {
        var cells = new HashMap<Long,BlockState>();
        var former = (MapDecorStaticBlock) GingerIslandBlocks.get("ginger_caldera_forge");
        for (var p : former.placementPositions(VolcanoSummit.FORGE,Direction.SOUTH))
            cells.put(p.asLong(),basinRock(p));
        // Keep the articulated pipe ends in the liquid. Only the weight of
        // the central casting and its front tread rests on a solid rock spit.
        int[][] terraces = {{19,20,25},{20,19,26},{21,19,26},{22,18,27},{23,18,27},{24,19,26},{25,20,25}};
        var core = GingerIslandBlocks.get("ginger_caldera_wall").defaultBlockState();
        var crust = GingerIslandBlocks.get("ginger_caldera_floor").defaultBlockState();
        for (var row : terraces) {
            int z = row[0];
            for (int x = row[1]; x <= row[2]; x++)
                for (int y = basinHeight(x,z)+1; y <= LAVA+1; y++)
                    cells.put(new BlockPos(x,y,z).asLong(), y >= LAVA ? crust : core);
        }
        var forge = ModBlocks.CALDERA_SUMMIT_FORGE.get();
        var main = forge.defaultBlockState().setValue(MapDecorStaticBlock.FACING,Direction.SOUTH);
        var anchor = VolcanoSummit.HIGH_FORGE;
        for (var p : forge.placementPositions(anchor,Direction.SOUTH))
            cells.put(p.asLong(),p.equals(anchor) ? main : main.setValue(MapDecorStaticBlock.PART,MapDecorStaticBlock.Part.EXTENSION));
        return cells;
    }

    /** Talus under the inscription follows the triangular peak. Fill the gap
     * below its base and let the lower red bed turn around two separate toes. */
    private static Map<Long,BlockState> carvingLedge() {
        var cells = new HashMap<Long,BlockState>();
        var rock = GingerIslandBlocks.get("ginger_north_cliff_block").defaultBlockState();
        var foot = GingerIslandBlocks.get("ginger_caldera_floor").defaultBlockState();
        var slab = GingerIslandBlocks.get("ginger_north_cliff_slab").defaultBlockState();
        int[] edges = {8,9,10,10,9,9,8,8,8,8,8,8,8,9,10,10,9,8};
        for (int i = 0; i < edges.length; i++) {
            int x = 13 + i;
            int shoulder = Math.max(0, Math.max(18-x,x-26));
            for (int z = 6; z <= edges[i]; z++) {
                int crest = 103 - shoulder - Math.max(0,z-7) * 2;
                int natural = basinHeight(x,z);
                for (int y = natural + 1; y <= crest; y++) {
                    BlockState surface = y <= 97 ? foot : rock;
                    cells.put(new BlockPos(x,y,z).asLong(),surface);
                }
                if (z == edges[i] && crest >= natural && z >= 9)
                    cells.put(new BlockPos(x,crest+1,z).asLong(),slab);
            }
        }
        return cells;
    }

    private static Map<Long,BlockState> shoreShelf(Map<Long,BlockState> occupied, int left,
                                                        int[] front, int[] ridge, int[][] plants) {
        var cells = new HashMap<Long,BlockState>();
        var cap = GingerIslandBlocks.get("ginger_north_cliff_block").defaultBlockState();
        var base = GingerIslandBlocks.get("ginger_caldera_wall").defaultBlockState();
        // Each short cross-section rises from the dark lake face to an ochre crest,
        // then beds back into the existing bank. Keep both original stair landings open.
        for (int i = 0; i < front.length; i++) {
            int x = left + i;
            for (int depth = 0; depth < 4; depth++) {
                int z = front[i] + depth;
                int surface = basinHeight(x,z);
                int top = ridge[i] - Math.abs(depth - 1);
                if (top < surface || HighBasin.MAP.at(x,z) % 8 == 2) continue;
                var foot = new BlockPos(x,surface,z);
                if (occupied.containsKey(foot.asLong()) || occupied.containsKey(foot.above().asLong())) continue;
                for (int y = surface; y <= top; y++) {
                    cells.put(new BlockPos(x,y,z).asLong(), y == top ? cap : base);
                }
            }
        }
        String[] leaves = {"ginger_island_bright_longleaf_assembly","ginger_island_curled_fern",
                "ginger_island_broadleaf_rosette"};
        for (var site : plants) {
            var ground = new BlockPos(site[0], basinHeight(site[0],site[1]), site[1]);
            while (cells.containsKey(ground.above().asLong())) ground = ground.above();
            var parts = new HashMap<Long,BlockState>();
            decor(parts,leaves[site[2]],ground.above(),Direction.from2DDataValue(site[3]));
            if (occupied.containsKey(ground.asLong()) || parts.keySet().stream().anyMatch(key ->
                    occupied.containsKey(key) || cells.containsKey(key) || !basinRock(BlockPos.of(key)).isAir())) continue;
            cells.putIfAbsent(ground.asLong(),basinRock(ground));
            cells.putAll(parts);
        }
        return cells;
    }

    /** The Caldera engraving sits above a projecting cap, a recessed dark bed
     * and two rust-coloured toes. Keep the lake continuous underneath the eaves. */
    private static Map<Long,BlockState> northEscarpment() {
        var cells = new HashMap<Long,BlockState>();
        var cap = GingerIslandBlocks.get("ginger_north_cliff_block").defaultBlockState();
        var lower = GingerIslandBlocks.get("ginger_caldera_floor").defaultBlockState();
        // From the western return around the first pier, past the hollow to the eastern pier.
        int[] edge = {9,10,10,11,12,12,13,13,12,11,11,11,10,10,11,11,12,12,12,11,10,10,9};
        int[] toe = {99,98,98,97,96,95,94,94,96,97,98,98,98,98,98,97,96,94,95,96,97,98,99};
        for (int i = 0; i < edge.length; i++) {
            int x = 11 + i;
            int shoulder = Math.max(0, Math.max(16-x, x-28));
            int crest = 100 - (shoulder+1)/2;
            for (int z = 8; z <= edge[i]; z++) {
                for (int y = Math.min(toe[i],crest-2); y <= crest; y++) {
                    // Pull the seam back one cell from the cap and the two buttresses.
                    if (z == edge[i] && y == crest-1) continue;
                    var state = y == crest ? cap : lower;
                    cells.put(new BlockPos(x,y,z).asLong(),state);
                }
            }
        }
        return cells;
    }

    private static final BlockPos ORIGINAL_CARVING = new BlockPos(25,104,7);
    private static final BlockPos CROWN_CARVING = ORIGINAL_CARVING.above(3);

    private static Map<Long,BlockState> inscriptionCrest(Map<Long,BlockState> occupied) {
        var cells = new HashMap<Long,BlockState>();
        var stone = GingerIslandBlocks.get("ginger_north_cliff_block").defaultBlockState();
        var plaque = GingerIslandBlocks.get("ginger_caldera_monument");
        var slab = GingerIslandBlocks.get("ginger_north_cliff_slab");
        // The engraving crowns the *front* of the ridge. A narrow spine joins
        // its point to the summit; two wider ledges carry its two lower corners.
        int[] ridge = {106,107,108,109,109,109,105,105,104,103,101};
        for (int z = 1; z <= ridge.length; z++) {
            for (int x = 12; x <= 32; x++) {
                int offset = Math.abs(x-22);
                int fall = z >= 7 ? Math.max(0, offset-4) : offset*2/3;
                int height = ridge[z-1] - fall;
                int ground = basinHeight(x,z);
                for (int y = 99; y <= 108; y++) {
                    var existing = occupied.get(new BlockPos(x,y,z).asLong());
                    if (existing != null && (existing.is(stone.getBlock()) || existing.is(slab)))
                        ground = Math.max(ground,y);
                }
                boolean seat = z >= 7 && z <= 8 && offset <= 4;
                // Return each end to the natural surface well before the palms.
                // The shoulders step back from the base; the corners of the
                // inscription have a continuous rock seat across its full width.
                int rise = Math.min(5, Math.max(0,(10-offset)/2));
                if (z < 4) rise = Math.min(rise,z);
                if (z >= 9) {
                    // Two buttresses turn outward below the engraving. Between
                    // them the recessed bed casts a shadow above the lake.
                    if (ground < 98) continue;
                    int spur = Math.min(Math.abs(x-18), Math.abs(x-26));
                    height -= Math.min(2,spur / 2);
                }
                if (!seat) height = Math.min(height,ground+rise);
                for (int y = Math.min(ground+1,103); y <= Math.max(height,106); y++) {
                    var pos = new BlockPos(x,y,z);
                    var existing = occupied.getOrDefault(pos.asLong(),basinRock(pos));
                    if (existing.is(plaque)) {
                        cells.put(pos.asLong(),y <= height ? stone : Blocks.AIR.defaultBlockState());
                    } else if (y > ground && y <= height && existing.isAir()) {
                        cells.put(pos.asLong(), stone.setValue(GingerIslandSurfaceBlock.VARIANT,
                                Math.floorMod((x+1)/4 + (y-98)/2 + z/4,7) < 2 ? 2 : 0));
                    }
                }
            }
        }
        // The lower row occupies the upper row of the retired plaque. Reserve
        // the full collision volume even where the old extension was cleared.
        var carving = new HashMap<Long,BlockState>();
        decor(carving,"ginger_caldera_monument",CROWN_CARVING,Direction.SOUTH);
        cells.putAll(carving);
        return cells;
    }

    private static final BlockPos CLIFF_CARVING = new BlockPos(30, 102, 11);

    /** The original relief occupies most of the northern headland. Its base sits
     * one course above the fractured lake cornice, with rock behind its sloping edges. */
    private static Map<Long,BlockState> cliffCarving(Map<Long,BlockState> fixtures) {
        var design = new HashMap<Long,BlockState>();
        var stone = GingerIslandBlocks.get("ginger_north_cliff_block").defaultBlockState();
        var previous = GingerIslandBlocks.get("ginger_caldera_monument");
        var old = (MapDecorStaticBlock) previous;
        for (var pos : old.placementPositions(CROWN_CARVING, Direction.SOUTH))
            design.put(pos.asLong(), stone);

        var carving = ModBlocks.CALDERA_CLIFF_CARVING.get();
        var main = carving.defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.SOUTH);
        var extensions = main.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
        var footprint = carving.placementPositions(CLIFF_CARVING, Direction.SOUTH);
        for (var pos : footprint) {
            design.put(pos.asLong(), pos.equals(CLIFF_CARVING) ? main : extensions);
        }
        // Follow the stepped profile of the inscription into the rock. Below
        // its lip, leave the original recessed band and its two natural piers.
        for (int x = 9; x <= 34; x++) {
            int distance = Math.abs(x-22);
            for (int z = 3; z <= 12; z++) {
                int crest = switch (z) {
                    case 12 -> 101 - Math.max(0, distance-9);
                    case 11, 10, 9 -> 102 + Math.max(0, 9-distance);
                    default -> 112 - Math.max(0, distance-1) - Math.max(0, 6-z);
                };
                if (z >= 10 && distance > 7) crest -= (distance-7)/2;
                for (int y = 99; y <= crest; y++) {
                    var pos = new BlockPos(x,y,z);
                    if (design.containsKey(pos.asLong())) continue;
                    var existing = fixtures.getOrDefault(pos.asLong(), basinRock(pos));
                    if (!existing.isAir()) continue;
                    // Only the plinth has a forward-projecting foot. Above it
                    // the visible stone must stay behind the engraved face.
                    if (z >= 11 && y >= CLIFF_CARVING.getY()) continue;
                    design.put(pos.asLong(),stone.setValue(GingerIslandSurfaceBlock.VARIANT,
                            Math.floorMod(x/4 + z/3 + y/2, 7) < 2 ? 2 : 0));
                }
            }
        }
        return design;
    }

    /** Profiles seen from the lake. The cap bridges the two toes. The shadow
     * contact recedes under it, opening towards the middle of the forge bay. */
    private static void carvingCornice(Map<Long,BlockState> cells, List<Landmark> landmarks) {
        int[] capEdge = {11,12,12,13,13,14,14,14,13,13,12,12,12,12,12,13,13,14,14,13,13,12,11};
        int[] seamEdge = {11,11,11,12,12,13,14,13,12,12,11,11,10,10,11,12,12,13,13,13,12,11,11};
        int[] footEdge = {11,11,12,12,13,13,14,14,13,12,11,11,11,10,11,11,12,13,14,14,13,12,11};
        var ochre = GingerIslandBlocks.get("ginger_north_cliff_block");
        var foot = GingerIslandBlocks.get("ginger_caldera_floor");
        // Migrate the two piers and the intervening hollow independently.
        for (int[] span : new int[][]{{11,20},{21,26},{27,33}}) {
            var design = new HashMap<Long,BlockState>();
            for (int x = span[0]; x <= span[1]; x++) {
                int i = x-11;
                for (int y = 99; y <= 101; y++) {
                    int edge = y == 101 ? capEdge[i] : y == 100 ? seamEdge[i] : footEdge[i];
                    var face = y == 101 ? ochre : foot;
                    for (int z = 10; z <= 14; z++) {
                        var pos = new BlockPos(x,y,z);
                        var before = planned(cells,pos);
                        if (!before.isAir() && !before.is(ochre) && !before.is(foot)) continue;
                        if (z < edge-1 && !before.isAir()) continue;
                        var after = z > edge ? Blocks.AIR.defaultBlockState()
                                : before.is(face) ? before : face.defaultBlockState();
                        if (after != before) design.put(pos.asLong(),after);
                    }
                }
            }
            BasinStructures.applyDesign(cells,landmarks,design);
        }
    }

    /** Bed the engraved face into the two lobes visible on Caldera's northern rim. */
    private static void inscriptionShoulder(Map<Long, BlockState> terrain, List<Landmark> landmarks,
                                            int[][] sections) {
        var cap = GingerIslandBlocks.get("ginger_north_cliff_block");
        var lip = GingerIslandBlocks.get("ginger_north_cliff_slab").defaultBlockState();
        var foot = GingerIslandBlocks.get("ginger_caldera_floor");
        var core = GingerIslandBlocks.get("ginger_caldera_wall");
        var basalt = GingerIslandBlocks.get("ginger_volcano_wall");
        var crustLip = ModBlocks.CALDERA_CRUST_SLAB.get().defaultBlockState();
        var bedrock = java.util.Set.of(cap, foot, core, basalt, Blocks.BASALT);
        var design = new HashMap<Long, BlockState>();
        for (int i = 1; i < sections.length; i++) {
            var a = sections[i - 1];
            var b = sections[i];
            for (int x = a[0]; x < b[0]; x++) {
                double t = (double) (x - a[0]) / (b[0] - a[0]);
                double crest = a[1] + t * (b[1] - a[1]);
                double ridge = a[2] + t * (b[2] - a[2]);
                double edge = a[3] + t * (b[3] - a[3]);
                for (int z = 0; z <= Math.ceil(edge); z++) {
                    double slope = z < ridge ? (ridge - z) * 1.15 : (z - ridge) * .66;
                    double surface = crest - slope - Math.max(0, z - edge + 2) * 1.75;
                    // The two outer noses descend into the lake bed. Between them
                    // the inscribed stone projects over a recess with two old piers.
                    boolean outerNose = x <= 15 || x >= 29;
                    if (outerNose && z > ridge)
                        surface = Math.min(surface, LAVA + 2.35 * (edge - z + 1));
                    if (!outerNose && z >= CLIFF_CARVING.getZ()) continue;
                    int top = (int) Math.floor(surface);
                    if (z >= CLIFF_CARVING.getZ() && x >= 12 && x <= 31)
                        top = Math.min(top, 101 + Math.max(0, Math.abs(x - 22) - 7));
                    if (top <= LAVA) continue;
                    var base = new BlockPos(x, outerNose ? LAVA : top, z);
                    while (base.getY() > LAVA - 8 && (planned(terrain, base).isAir()
                            || planned(terrain, base).is(Blocks.LAVA))) base = base.below();
                    var support = planned(terrain, base);
                    if (base.getY() >= top || !bedrock.contains(support.getBlock())) continue;
                    int contact = (int) Math.floor(crest - 6 + Math.max(0, z - ridge) * .32);
                    boolean added = false;
                    for (int y = base.getY() + 1; y <= top; y++) {
                        var pos = new BlockPos(x, y, z);
                        var before = planned(terrain, pos);
                        if (!before.isAir() && !before.is(Blocks.LAVA)) {
                            // A palm, carved tile, or projecting fixture owns its volume.
                            if (!bedrock.contains(before.getBlock()) && !before.is(lip.getBlock())) break;
                            continue;
                        }
                        var state = y < LAVA ? core.defaultBlockState() : y < contact ? foot.defaultBlockState()
                                : cap.defaultBlockState().setValue(GingerIslandSurfaceBlock.VARIANT,
                                        Math.floorMod(x / 4 + z / 3 + y / 2, 3));
                        design.put(pos.asLong(), state);
                        added = true;
                    }
                    if (!added) continue;
                    design.putIfAbsent(base.asLong(), support);
                    var crown = new BlockPos(x, top + 1, z);
                    if (design.containsKey(crown.below().asLong()) && top == (int) Math.floor(surface)
                            && surface - top >= .5 && planned(terrain, crown).isAir())
                        design.put(crown.asLong(), top < contact ? crustLip : lip);
                }
            }
        }
        BasinStructures.applyDesign(terrain, landmarks, design);
    }

    /** Outer northern rim behind the engraving. Each saddle joins the taller
     * outcrops on its sides. Keep intact trees and their rooting ledges clear. */
    private static void northDivide(Map<Long, BlockState> terrain, List<Landmark> landmarks, int[][] stations) {
        var rock = GingerIslandBlocks.get("ginger_north_cliff_block");
        var slab = GingerIslandBlocks.get("ginger_north_cliff_slab");
        var design = new HashMap<Long, BlockState>();
        var roots = new HashMap<Long, Integer>();
        var naturalRock = java.util.Set.of(rock, slab, GingerIslandBlocks.get("ginger_caldera_floor"),
                GingerIslandBlocks.get("ginger_caldera_wall"), GingerIslandBlocks.get("ginger_volcano_wall"));
        terrain.forEach((key, state) -> {
            var p = BlockPos.of(key);
            if (p.getZ() < -45 || p.getZ() > 30 || p.getX() < -40 || p.getX() > 90
                    || state.isAir() || naturalRock.contains(state.getBlock())) return;
            roots.merge(ChunkPos.asLong(p.getX(), p.getZ()), p.getY(), Math::min);
        });
        var clearance = new HashMap<Long, Integer>();
        roots.forEach((key, y) -> {
            int x = ChunkPos.getX(key), z = ChunkPos.getZ(key);
            for (int dx = -19; dx <= 19; dx++) for (int dz = -19; dz <= 19; dz++) {
                int ceiling = y - 1 + (int) (1.35 * Math.hypot(dx, dz));
                clearance.merge(ChunkPos.asLong(x + dx, z + dz), ceiling, Math::min);
            }
        });
        for (int i = 1; i < stations.length; i++) {
            var a = stations[i - 1];
            var b = stations[i];
            for (int x = a[0]; x < b[0]; x++) {
                double t = (x - a[0]) / (double) (b[0] - a[0]);
                double axis = a[1] + t * (b[1] - a[1]);
                double crest = a[2] + t * (b[2] - a[2]);
                double brow = a[3] + t * (b[3] - a[3]);
                for (int z = (int) axis - 31; z <= axis + 20; z++) {
                    double depth = z - axis;
                    double drop = depth < 0 ? -depth * 1.02 : .42 * depth + 1.52 * Math.max(0, depth - brow);
                    double height = Math.min(crest - drop, clearance.getOrDefault(ChunkPos.asLong(x,z), 128));
                    int ground = basinHeight(x, z);
                    double edge = Math.min(Math.min(x - stations[0][0], stations[stations.length - 1][0] - x),
                            Math.min(depth + 31, 20 - depth));
                    height = Math.min(height, ground + 1.15 * edge);
                    int top = (int) Math.floor(height);
                    if (top <= ground || HighBasin.MAP.at(x,z) % 8 == 2) continue;
                    int base = ground;
                    while (!planned(terrain, new BlockPos(x,base + 1,z)).isAir() && base <= top) base++;
                    if (top <= base) continue;
                    var support = new BlockPos(x,base,z);
                    var bearing = planned(terrain, support);
                    if (!bearing.is(rock) && !bearing.is(slab) && !bearing.is(ModBlocks.GRASS_BLOCK.get())) continue;
                    design.put(support.asLong(), bearing.is(slab) ? rock.defaultBlockState() : bearing);
                    for (int y = base + 1; y <= top; y++) {
                        int variant = y < crest - 6 + depth * .24 ? 1 : y < crest - 3 ? 2 : 0;
                        design.put(new BlockPos(x,y,z).asLong(), rock.defaultBlockState()
                                .setValue(GingerIslandSurfaceBlock.VARIANT, variant));
                    }
                    if (height - top >= .48)
                        design.put(new BlockPos(x,top + 1,z).asLong(), slab.defaultBlockState());
                }
            }
        }
        BasinStructures.applyDesign(terrain, landmarks, design);
        // Pairs on the central saddle and isolated trees on the side outcrops
        // leave the carved apex visible from the ninth-floor stair.
        plantRidgePalms(terrain, landmarks, new int[][]{
                {-9,-4,1},{2,-7,0},{13,-9,2},{17,-12,0},{30,-10,1},{44,-10,2},{54,-6,0}});
    }

    private static void plantRidgePalms(Map<Long,BlockState> terrain, List<Landmark> landmarks, int[][] sites) {
        var rock = GingerIslandBlocks.get("ginger_north_cliff_block");
        for (var site : sites) {
            BlockPos root = null;
            int score = Integer.MAX_VALUE;
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
                int x = site[0] + dx, z = site[1] + dz;
                for (int y = 123; y >= 104; y--) {
                    var ground = new BlockPos(x,y,z);
                    if (!planned(terrain, ground).is(rock) || !planned(terrain, ground.above()).isAir()) continue;
                    int cost = dx * dx + dz * dz + (123 - y) / 3;
                    if (cost >= score) break;
                    var tree = new HashMap<Long,BlockState>();
                    palm(tree,x,y + 1,z,site[2]);
                    if (tree.keySet().stream().allMatch(k -> planned(terrain,BlockPos.of(k)).isAir())) {
                        root = ground;
                        score = cost;
                    }
                    break;
                }
            }
            if (root != null) {
                var tree = new HashMap<Long,BlockState>();
                palm(tree,root.getX(),root.getY() + 1,root.getZ(),site[2]);
                tree.put(root.asLong(), planned(terrain,root));
                BasinStructures.applyDesign(terrain, landmarks, tree);
            }
        }
    }

    /** Build a steep inner scarp and a long seaward dip slope around each bay.
     * Sample along the curved crest so a bend joins across depth as well as width. */
    private static void craterSide(Map<Long, BlockState> terrain, List<Landmark> landmarks,
                                   int outward, int[][] stations) {
        var outwardFace = outward < 0 ? Direction.WEST : Direction.EAST;
        craterRimRock(terrain, landmarks, outwardFace, stations);
        // Caldera's side palms lean off the rock. Place the approved wall-rooted
        // tree on exposed ledges and keep its trunk clear of the face as it turns.
        var cap = GingerIslandBlocks.get("ginger_north_cliff_block");
        var sites = outward < 0 ? new int[][]{{-18,22},{-26,38}} : new int[][]{{66,21},{79,37},{73,46}};
        var tree = (CliffPalmBlock) GingerIslandBlocks.get("ginger_south_palm_cliff");
        var facing = CliffPalmBlock.facingForWall(outwardFace);
        for (var site : sites) {
            BlockPos root = null;
            int best = Integer.MIN_VALUE;
            for (int dx = -4; dx <= 4; dx++) for (int dz = -3; dz <= 3; dz++) {
                int x = site[0] + dx, z = site[1] + dz;
                for (int y = 113; y >= 100; y--) {
                    var candidate = new BlockPos(x, y, z);
                    if (!planned(terrain, candidate.relative(outwardFace.getOpposite())).is(cap)) continue;
                    int score = y - dx * dx - dz * dz;
                    if (score > best && tree.placementPositions(candidate, facing).stream()
                            .allMatch(p -> planned(terrain, p).isAir())) {
                        root = candidate;
                        best = score;
                    }
                    break;
                }
            }
            if (root != null) {
                var planting = new HashMap<Long, BlockState>();
                decor(planting, "ginger_south_palm_cliff", root, facing);
                // On visited summits verify the actual root support with the whole palm.
                var support = root.relative(outwardFace.getOpposite());
                planting.put(support.asLong(), planned(terrain, support));
                BasinStructures.applyDesign(terrain, landmarks, planting);
            }
        }
    }

    private static void craterRimRock(Map<Long, BlockState> terrain, List<Landmark> landmarks,
                                      Direction seaward, int[][] stations) {
        var cap = GingerIslandBlocks.get("ginger_north_cliff_block");
        var capSlab = GingerIslandBlocks.get("ginger_north_cliff_slab");
        var wall = GingerIslandBlocks.get("ginger_caldera_wall");
        var red = GingerIslandBlocks.get("ginger_caldera_floor");
        var bedrock = java.util.Set.of(cap, capSlab, wall, red, GingerIslandBlocks.get("ginger_volcano_wall"),
                Blocks.BASALT, ModBlocks.GRASS_BLOCK.get(), ModBlocks.CALDERA_CRUST_SLAB.get());
        boolean north = seaward == Direction.NORTH;
        int xRadius = north ? 24 : 40;
        int zRadius = north ? 40 : 24;
        var heights = new HashMap<Long, Double>();
        for (int i = 1; i < stations.length; i++) {
            var a = stations[i - 1];
            var b = stations[i];
            int length = (int) Math.ceil(Math.hypot(b[0] - a[0], b[1] - a[1]));
            for (int step = 0; step <= length; step++) {
                double t = (double) step / length;
                double cx = a[0] + (b[0] - a[0]) * t;
                double cz = a[1] + (b[1] - a[1]) * t;
                double crest = a[2] + (b[2] - a[2]) * t;
                for (int z = (int) cz - zRadius; z <= cz + zRadius; z++) {
                    for (int x = (int) cx - xRadius; x <= cx + xRadius; x++) {
                        double cross = (x - cx) * seaward.getStepX() + (z - cz) * seaward.getStepZ();
                        double along = north ? x - cx : z - cz;
                        double distance = Math.hypot(cross * (cross < 0 ? 1.85 : .89), along * 1.5);
                        double height = crest - distance - .55 * Math.max(0, distance - 3.4);
                        if (height > SEA_LEVEL + 2) heights.merge(ChunkPos.asLong(x, z), height, Math::max);
                    }
                }
            }
        }

        // Tie into each older planting at its actual elevation. A root or crown
        // left intact inside a new cliff would disappear just as surely as a removed tree.
        var clearance = new HashMap<Long, Double>();
        // The low palms sit in the saddle beside the two northern summits.
        // Let rock rise more steeply behind them, tapering into the full
        // relief without a vertical step at the edge of the clearance area.
        int radius = north ? 12 : 7;
        double rootSlope = north ? 2.7 : 1.6;
        terrain.forEach((key, state) -> {
            if (state.isAir() || !state.getFluidState().isEmpty() || bedrock.contains(state.getBlock())) return;
            var p = BlockPos.of(key);
            for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
                long column = ChunkPos.asLong(p.getX() + dx, p.getZ() + dz);
                if (heights.containsKey(column))
                    clearance.merge(column, p.getY() - 1.5 + rootSlope * Math.hypot(dx, dz), Math::min);
            }
        });

        var design = new HashMap<Long, BlockState>();
        heights.forEach((column, profile) -> {
            int x = ChunkPos.getX(column), z = ChunkPos.getZ(column);
            double height = Math.min(profile, clearance.getOrDefault(column, profile));
            var waterline = new BlockPos(x, LAVA, z);
            if (!planned(terrain, waterline).getFluidState().isEmpty()) return;
            // On the seaward side the old hillside descends far below lake level.
            // Find its real surface and taper into it all the way to the coastal shelf.
            var pos = waterline;
            while (pos.getY() > SEA_LEVEL && planned(terrain, pos).isAir()) pos = pos.below();
            while (!planned(terrain, pos.above()).isAir() && pos.getY() < 128) pos = pos.above();
            height = Math.min(height, pos.getY() + Math.max(0, (pos.getY() - SEA_LEVEL - 3) * .66));
            int top = (int) Math.floor(height);
            var bearing = planned(terrain, pos);
            if (pos.getY() >= top || !bedrock.contains(bearing.getBlock())) return;
            // Include the bearing even when unchanged. Excavated ground and
            // replacement containers must veto installing a ledge above them.
            boolean halfBlock = bearing.is(capSlab) || bearing.is(ModBlocks.CALDERA_CRUST_SLAB.get());
            design.put(pos.asLong(), halfBlock ? red.defaultBlockState() : bearing);
            double across = x * seaward.getStepX() + z * seaward.getStepZ();
            double seam = 100.5 + 1.7 * Math.sin(((north ? x : z) + across * .35) * .18);
            for (int y = pos.getY() + 1; y <= top; y++) {
                pos = pos.above();
                var state = y + .65 < seam ? red.defaultBlockState()
                        : y <= seam + .65 ? wall.defaultBlockState() : cap.defaultBlockState()
                        .setValue(GingerIslandSurfaceBlock.VARIANT, y < seam + 3 ? 2 : 0);
                design.put(pos.asLong(), state);
            }
            if (height - top >= .48) design.put(pos.above().asLong(),
                    (top > seam ? capSlab : ModBlocks.CALDERA_CRUST_SLAB.get()).defaultBlockState());
        });
        // Each patch checks its original states on migration. A player's change
        // on one hillside need not prevent the opposite end of the rim from upgrading.
        applyRockPatches(terrain, landmarks, design);
    }

    private static void applyRockPatches(Map<Long,BlockState> terrain, List<Landmark> landmarks,
                                         Map<Long,BlockState> design) {
        var patches = new java.util.TreeMap<Long, Map<Long, BlockState>>();
        design.forEach((key, state) -> {
            var pos = BlockPos.of(key);
            patches.computeIfAbsent(ChunkPos.asLong(pos.getX() >> 3, pos.getZ() >> 3),
                    ignored -> new HashMap<>()).put(key, state);
        });
        patches.values().forEach(patch -> BasinStructures.applyDesign(terrain, landmarks, patch));
    }

    /** Carry short rock shelves obliquely across the old contours. Preserve the
     * supports and visual clearance of the plantings, including wall vines. */
    private static void foldedSlope(Map<Long,BlockState> terrain, List<Landmark> landmarks, int[][] rows) {
        var cap = GingerIslandBlocks.get("ginger_north_cliff_block");
        var lip = GingerIslandBlocks.get("ginger_north_cliff_slab");
        var floor = GingerIslandBlocks.get("ginger_caldera_floor");
        var slab = ModBlocks.CALDERA_CRUST_SLAB.get();
        var rocks = java.util.Set.of(cap, lip, floor, slab, GingerIslandBlocks.get("ginger_volcano_wall"),
                GingerIslandBlocks.get("ginger_caldera_wall"), Blocks.BASALT);
        var limits = new HashMap<Long, Double>();
        terrain.forEach((key, state) -> {
            if (state.isAir() || rocks.contains(state.getBlock()) || !state.getFluidState().isEmpty()) return;
            var at = BlockPos.of(key);
            if (at.getZ() < rows[0][0] - 5 || at.getZ() > rows[rows.length - 1][0] + 5) return;
            for (int dz = -4; dz <= 4; dz++) for (int dx = -4; dx <= 4; dx++) {
                var column = ChunkPos.asLong(at.getX() + dx, at.getZ() + dz);
                limits.merge(column, Math.max(0, Math.hypot(dx, dz) - 1), Math::min);
            }
        });
        var design = new HashMap<Long, BlockState>();
        for (int i = 1; i < rows.length; i++) {
            var a = rows[i - 1];
            var b = rows[i];
            for (int z = a[0]; z < b[0]; z++) {
                double t = (double)(z - a[0]) / (b[0] - a[0]);
                for (int j = 1; j + 3 < a.length; j += 2) {
                    double left = Mth.lerp(t, a[j], b[j]);
                    double right = Mth.lerp(t, a[j + 2], b[j + 2]);
                    double low = Mth.lerp(t, a[j + 1], b[j + 1]);
                    double high = Mth.lerp(t, a[j + 3], b[j + 3]);
                    for (int x = (int)Math.ceil(left); x < right; x++) {
                        double offset = .5 * Mth.lerp((x - left) / (right - left), low, high);
                        if (x >= 17 && x <= 22 && z >= 68 && z <= 77) continue;
                        double limit = limits.getOrDefault(ChunkPos.asLong(x,z), 5.0);
                        offset = com.stardew.craft.port.PortJava.clamp(offset, -limit, limit);
                        if (Math.abs(offset) < .25) continue;
                        var ground = new BlockPos(x, 112, z);
                        while (ground.getY() > SEA_LEVEL && planned(terrain,ground).isAir()) ground = ground.below();
                        var old = planned(terrain,ground);
                        if (!rocks.contains(old.getBlock())) continue;
                        boolean half = old.is(lip) || old.is(slab);
                        int surface = ground.getY() * 2 + (half ? 1 : 2);
                        int height = surface + (int)Math.round(offset * 2);
                        if (height == surface) continue;
                        int top = Math.floorDiv(height - 1, 2);
                        // The lowest exposed layer must still have a solid bed.
                        var bearing = new BlockPos(x, Math.min(top,ground.getY()) - 1, z);
                        if (!rocks.contains(planned(terrain,bearing).getBlock())) continue;
                        design.put(bearing.asLong(), planned(terrain,bearing));
                        design.put(ground.above().asLong(), Blocks.AIR.defaultBlockState());
                        for (int y = bearing.getY() + 1; y <= Math.max(top, ground.getY()); y++) {
                            var pos = new BlockPos(x,y,z);
                            BlockState next;
                            if (y > top) next = Blocks.AIR.defaultBlockState();
                            else if (y == top && (height & 1) != 0) next = lip.defaultBlockState();
                            else if (y == top) next = old.is(cap) ? old : cap.defaultBlockState();
                            else if (y == ground.getY() && !half) next = old;
                            else if (y < top - 1 && z + .45 * x > 83) next = floor.defaultBlockState();
                            else next = cap.defaultBlockState().setValue(GingerIslandSurfaceBlock.VARIANT, 2);
                            design.put(pos.asLong(), next);
                        }
                    }
                }
            }
        }
        applyRockPatches(terrain, landmarks, design);
    }

    /** Southern rock shelf. The tread rises from the existing lava neck, with an
     * uneven shoulder on each side and a short roof over the descending stairs. */
    private static Map<Long, BlockState> southLanding(Map<Long, BlockState> terrain) {
        var design = new HashMap<Long, BlockState>();
        var stone = GingerIslandBlocks.get("ginger_caldera_floor").defaultBlockState();
        var cap = GingerIslandBlocks.get("ginger_north_cliff_block").defaultBlockState();
        var slab = ModBlocks.CALDERA_CRUST_SLAB.get().defaultBlockState();
        var lip = GingerIslandBlocks.get("ginger_north_cliff_slab").defaultBlockState();
        var natural = java.util.Set.of(stone.getBlock(), cap.getBlock(), slab.getBlock(), lip.getBlock(),
                GingerIslandBlocks.get("ginger_caldera_wall"), GingerIslandBlocks.get("ginger_volcano_wall"));
        // Z increases south. Each section gives left/right shore extents and
        // the crown's elevation in half blocks above Y=95 (the path surface).
        int[][] sections = {{46,20,22,1},{47,20,22,1},{48,19,22,2},{49,19,22,3},
                {50,19,22,3},{51,20,23,4},{52,20,23,5},{53,19,24,5},{54,18,25,6},
                {55,17,25,7},{56,16,26,8},{57,16,27,9},{58,16,27,10},{59,15,27,10},
                {60,16,27,10},{61,16,28,11},{62,16,28,12},{63,17,28,12},{64,18,27,10},
                {65,18,27,8},{66,18,26,6},{67,19,26,3},{68,20,25,0},{69,20,24,-2}};
        for (var row : sections) {
            int z = row[0];
            for (int x = row[1]; x <= row[2]; x++) {
                if (planned(terrain, new BlockPos(x, LAVA, z)).is(Blocks.LAVA)) continue;
                int left = z <= 51 || z >= 55 && z <= 56 ? 20 : 21;
                int right = z >= 53 && z <= 55 ? 23 : 22;
                boolean path = x >= left && x <= right && z <= 58;
                int distance = Math.max(0, Math.max(left - x, x - right));
                double edge = x < left ? (z < 60 ? .86 : 1.18) : (z < 55 ? .72 : .9);
                double height = 95 + row[3] * .5 - distance * edge
                        - (z >= 64 ? (z - 63) * .48 : 0);
                int half = (int) Math.round(2 * height);
                int surface = Math.floorDiv(half - 1, 2);
                var ground = new BlockPos(x, 89, z);
                while (ground.getY() <= surface && natural.contains(planned(terrain, ground.above()).getBlock()))
                    ground = ground.above();
                if (!natural.contains(planned(terrain, ground).getBlock()) || ground.getY() > surface) continue;
                for (int y = ground.getY(); y <= surface; y++) {
                    var pos = new BlockPos(x,y,z);
                    var before = planned(terrain, pos);
                    if (!before.isAir() && !natural.contains(before.getBlock())) break;
                    boolean halfTop = y == surface && (half & 1) != 0;
                    boolean crust = path || y <= 95 || x == 20 && z <= 54;
                    var after = halfTop ? (crust ? slab : lip) : (crust ? stone : cap);
                    design.put(pos.asLong(), after);
                }
            }
        }
        // Fill the old shaft, then cut the new downward flight into the crest.
        // Caldera.tmx shows the treads from above with low banks on either side.
        stairCut(VolcanoSummit.MAIN_STAIR).keySet().forEach(pos -> design.put(pos.asLong(), stone));
        recessLanding(terrain, design, VolcanoSummit.UPPER_MAIN_STAIR, natural);
        // Reserve the landing's headroom so visited maps with player structures
        // there keep their original entrance and trigger as one unit.
        for (var row : sections) {
            if (row[0] > 60) break;
            int z = row[0];
            int y = z == 59 ? 100 : z == 60 ? 99 : 95 + (row[3] + 1) / 2;
            for (int x = 21; x <= 22; x++) for (int dy = 0; dy < 3; dy++)
                design.put(new BlockPos(x, y + dy, z).asLong(), Blocks.AIR.defaultBlockState());
        }
        return design;
    }

    private static void recessLanding(Map<Long,BlockState> terrain, Map<Long,BlockState> design,
                                      BlockPos mouth, java.util.Set<Block> natural) {
        var stone = GingerIslandBlocks.get("ginger_caldera_floor").defaultBlockState();
        var cap = GingerIslandBlocks.get("ginger_north_cliff_block").defaultBlockState();
        var slab = ModBlocks.CALDERA_CRUST_SLAB.get().defaultBlockState();
        var lip = GingerIslandBlocks.get("ginger_north_cliff_slab").defaultBlockState();
        var lining = GingerIslandBlocks.get("ginger_caldera_wall").defaultBlockState();
        for (int x = -1; x <= 2; x++) {
            boolean inside = x == 0 || x == 1;
            for (int z = -2; z <= 4; z++) {
                // Surface heights in halves, relative to the bottom tread.
                int half = inside && z <= 2 ? 2 - z : z < 1 ? 4 : 3;
                if (z >= 3) half = 4;
                if (z == 4 && x == 2) half = 2;
                int surface = Math.floorDiv(half - 1,2);
                for (int y = -2; y <= 5; y++) {
                    var pos = mouth.offset(x,y,z);
                    var before = planned(terrain,pos);
                    if (!before.isAir() && !natural.contains(before.getBlock())) continue;
                    var next = y > surface ? Blocks.AIR.defaultBlockState() : stone;
                    if (y == surface) {
                        if (inside && z <= 2) next = (half & 1) == 0 ? stone : slab;
                        else next = (half & 1) == 0 ? cap : lip;
                    }
                    // Two blocks of clearance behind the last tread. The low
                    // shelf continues over the recess into the planted bank.
                    if (inside && z == 3) {
                        next = Blocks.AIR.defaultBlockState();
                        if (y < 0) next = lining;
                        if (y == 2) next = lip;
                    }
                    design.put(pos.asLong(),next);
                }
            }
        }
    }

    /** Long southern approach. The old recessed flight becomes a continuous crest.
     * Keep the palm canopies and their rooting slopes clear when shaping either flank. */
    private static Map<Long,BlockState> approachRidge(Map<Long,BlockState> terrain) {
        var design = new HashMap<Long,BlockState>();
        var cap = GingerIslandBlocks.get("ginger_north_cliff_block");
        var lip = GingerIslandBlocks.get("ginger_north_cliff_slab");
        var crust = GingerIslandBlocks.get("ginger_caldera_floor");
        var slab = ModBlocks.CALDERA_CRUST_SLAB.get();
        var bed = GingerIslandBlocks.get("ginger_caldera_wall");
        var seam = GingerIslandBlocks.get("ginger_volcano_wall");
        java.util.Set<Block> rock = java.util.Set.of(cap, lip, crust, slab, bed, seam, Blocks.BASALT, ModBlocks.GRASS_BLOCK.get());
        // Two wall vines and two understory plants are transplanted intact to
        // exposed faces beside the new walking surface.
        BlockPos[][] plantings = {
                {new BlockPos(24,97,63), new BlockPos(29,99,66)},
                {new BlockPos(21,90,71), new BlockPos(26,97,73)},
                {new BlockPos(18,90,70), new BlockPos(16,99,71)},
                {new BlockPos(22,88,72), new BlockPos(26,98,72)}
        };
        var lifted = new HashMap<Long,BlockState>();
        for (var pair : plantings) {
            var root = pair[0];
            var state = planned(terrain,root);
            var plant = (MapDecorStaticBlock) state.getBlock();
            for (var pos : plant.placementPositions(root,state.getValue(MapDecorStaticBlock.FACING))) {
                lifted.put(pos.asLong(),planned(terrain,pos));
                design.put(pos.asLong(),Blocks.AIR.defaultBlockState());
            }
        }
        var ceilings = new HashMap<Long, Double>();
        terrain.forEach((key,state) -> {
            var p = BlockPos.of(key);
            if (p.getX() < 0 || p.getX() > 45 || p.getZ() < 46 || p.getZ() > 92 || state.isAir()
                    || state.is(Blocks.LAVA) || rock.contains(state.getBlock()) || lifted.containsKey(key)) return;
            for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
                double limit = p.getY() - .6 + 4.2 * Math.hypot(dx,dz);
                ceilings.merge(ChunkPos.asLong(p.getX() + dx, p.getZ() + dz),limit,Math::min);
            }
        });
        // Z, path X, elevation in half blocks, then the west and east
        // shoulders. The first shoulder spreads by the old flight; the opposite
        // shoulder opens where the path bends towards the upper flight.
        int[][] profile = {{54,21,196,2,2},{57,21,199,3,1},{59,21,200,4,1},
                {61,22,202,4,2},{64,22,204,2,3},{66,22,205,1,4},
                {68,21,207,2,4},{70,20,209,3,2},{71,19,210,3,1},
                {73,19,211,2,2},{75,19,212,2,3},{77,18,208,3,3},
                {80,17,201,4,1},{85,16,182,2,1},{88,15,164,1,0}};
        for (int i = 1; i < profile.length; i++) {
            var from = profile[i - 1];
            var to = profile[i];
            for (int z = from[0]; z < to[0]; z++) {
                double t = (z - from[0]) / (double)(to[0] - from[0]);
                int pathX = (int)Math.round(from[1] + t * (to[1] - from[1]));
                double ridge = Math.round(from[2] + t * (to[2] - from[2])) * .5;
                for (int x = pathX - 17; x <= pathX + 19; x++) {
                    int side = Math.max(pathX - x, x - pathX - 2);
                    int sideIndex = x < pathX ? 3 : 4;
                    double shoulder = from[sideIndex] + t * (to[sideIndex] - from[sideIndex]);
                    double drop = .53 * Math.max(0, side) + .97 * Math.max(0, side - shoulder);
                    // Ease the foot into the old slope. Spines on opposite
                    // sides alternate between broader treads and exposed beds.
                    int ground = basinHeight(x,z);
                    double margin = Math.min(Math.min(x - pathX + 17, pathX + 19 - x),
                            Math.min(88 - z, z - 53));
                    double height = Math.min(ridge - drop, ground + 1 + margin * 1.8);
                    if (side <= 0 && z <= 76) height = ridge;
                    height = Math.min(height, ceilings.getOrDefault(ChunkPos.asLong(x,z),130.0));
                    int half = (int)Math.round(height * 2);
                    int top = Math.floorDiv(half - 1, 2);
                    // Guard the original supporting rock, the new volume and
                    // two headroom cells along the surviving playable tread.
                    int base = ground;
                    while (base > 65 && !rock.contains(planned(terrain,new BlockPos(x,base,z)).getBlock())) base--;
                    if (base > top || base <= 65) continue;
                    for (int y = base; y <= top; y++) {
                        var pos = new BlockPos(x, y, z);
                        var old = planned(terrain, pos);
                        if (!old.isAir() && !rock.contains(old.getBlock()) && !lifted.containsKey(pos.asLong())) break;
                        boolean crown = y == top;
                        // The shore's dark lava crust gives way to ochre bedrock
                        // on the climb. Exposed red strata cut across the ridge.
                        double bedding = z + .42 * (x - pathX);
                        boolean crustExposed = (side <= 0 && z < 58) || (side <= 2 && bedding >= 63.5 && bedding < 65);
                        boolean halfTop = crown && (half & 1) != 0;
                        BlockState state;
                        if (crustExposed && crown) state = (halfTop ? slab : crust).defaultBlockState();
                        else if (halfTop) state = lip.defaultBlockState();
                        else if (!old.isAir() && !lifted.containsKey(pos.asLong()) && !old.is(lip) && !old.is(slab)) state = old;
                        else if (y < height - 5 && y < 97 + .12 * (z - 64)) state = bed.defaultBlockState();
                        else state = cap.defaultBlockState().setValue(GingerIslandSurfaceBlock.VARIANT,
                                y < height - 2 && y + (x - pathX) * .18 < 100 ? 2 : 0);
                        design.put(pos.asLong(), state);
                    }
                    if (side <= 0 && z <= 72) {
                        for (int y = top + 1; y <= top + 3; y++) {
                            design.put(new BlockPos(x, y, z).asLong(), Blocks.AIR.defaultBlockState());
                        }
                    }
                }
            }
        }
        recessLanding(terrain,design,VolcanoSummit.RIDGE_STAIR,rock);
        for (var pair : plantings) {
            var root = pair[0];
            var state = planned(terrain,root);
            var plant = (MapDecorStaticBlock) state.getBlock();
            var facing = state.getValue(MapDecorStaticBlock.FACING);
            var shift = pair[1].subtract(root);
            for (var pos : plant.placementPositions(root,facing)) {
                design.put(pos.offset(shift).asLong(), lifted.get(pos.asLong()));
            }
        }
        return design;
    }

    static boolean upgradeRidge(ServerLevel level) {
        var ridge = BasinStructures.LANDMARKS.get(BasinStructures.APPROACH_RIDGE);
        boolean installed = applyLandmark(level, ridge);
        if (!installed) {
            // The two flights lie in different chunks. A player edit on an
            // older flank must not bind a newly generated shaft to a filled stair.
            var oldFoot = VolcanoSummit.mainStair(level).south(2);
            if (!level.getBlockState(oldFoot).getCollisionShape(level, oldFoot).isEmpty()) {
                var mouth = VolcanoSummit.RIDGE_STAIR;
                installed = BlockPos.betweenClosedStream(mouth.offset(0,-1,-2),mouth.offset(1,3,3))
                        .allMatch(pos -> level.getBlockState(pos) == ridge.after.get(pos.asLong()));
            }
        }
        if (installed) level.players().forEach(CalderaTerrain::liftFromRidge);
        return installed;
    }

    static void liftFromRidge(net.minecraft.server.level.ServerPlayer player) {
        var pos = player.blockPosition();
        if (player.isSpectator() || pos.getX()<1 || pos.getX()>42 || pos.getZ()<52 || pos.getZ()>89
                || pos.getY()<68 || pos.getY()>108) return;
        if (coveredByLandmark(player, BasinStructures.LANDMARKS.get(BasinStructures.APPROACH_RIDGE))) {
            liftAboveRock(player, 32, VolcanoSummit.RIDGE_STAIR);
        }
    }

    /** Each shoreline section gives its Z, wet toes and the limits of the dry crown. */
    private static void lakePlatform(Map<Long, BlockState> terrain, List<Landmark> landmarks,
                                     int[][] shore, int[][] shoulders) {
        var design = new HashMap<Long, BlockState>();
        var bed = GingerIslandBlocks.get("ginger_caldera_wall").defaultBlockState();
        var crust = GingerIslandBlocks.get("ginger_caldera_floor").defaultBlockState();
        var slab = ModBlocks.CALDERA_CRUST_SLAB.get().defaultBlockState();
        for (var row : shore) {
            int z = row[0];
            for (int x = row[1]; x <= row[2]; x++) {
                var cap = new BlockPos(x, LAVA + 1, z);
                var existing = planned(terrain, cap);
                if (!existing.isAir() && !existing.is(slab.getBlock())) continue;
                // Build the submerged face down to the actual lake bed. Keep
                // the same warm fractured strata visible just below the lip.
                for (var pos = cap.below(); planned(terrain, pos).is(Blocks.LAVA); pos = pos.below()) {
                    design.put(pos.asLong(), pos.getY() == LAVA ? crust : bed);
                }
                boolean crown = x >= row[3] && x <= row[4];
                // A crack crosses the east point and another follows the
                // southwest fold below the forge; intact rock separates them.
                boolean fracture = z < 30 ? x == row[3] + 1 : x == row[4] - 1 && z < 37;
                design.put(cap.asLong(), crown
                        ? crust.setValue(GingerIslandSurfaceBlock.VARIANT, fracture ? 1 : 0) : slab);
            }
        }
        // Half-height approaches wrap around the two exposed crowns. Leave the
        // work face, chest and narrow joining path at their original elevation.
        for (int i = 0; i < shoulders.length; i++) {
            var row = shoulders[i];
            for (int x = row[1]; x <= row[2]; x++) {
                var pos = new BlockPos(x, LAVA + 2, row[0]);
                if (!planned(terrain, pos).isAir()) continue;
                var support = pos.below();
                design.putIfAbsent(support.asLong(), planned(terrain, support));
                boolean high = i > 0 && i + 1 < shoulders.length
                        && x > row[1] + 1 && x < row[2] - 1
                        && x >= shoulders[i-1][1] && x <= shoulders[i-1][2]
                        && x >= shoulders[i+1][1] && x <= shoulders[i+1][2];
                design.put(pos.asLong(), high ? crust : slab);
            }
        }
        BasinStructures.applyDesign(terrain, landmarks, design);
    }

    static void upgradeLakePlatforms(ServerLevel level) {
        var landmarks = BasinStructures.LANDMARKS;
        for (int i = BasinStructures.LAKE_PLATFORMS; i < BasinStructures.CARVING_FOOT; i++)
            applyLandmark(level, landmarks.get(i));
    }

    private static void carvingFoot(Map<Long, BlockState> terrain, List<Landmark> landmarks,
                                    int left, int[] edge, int[] ledgeY) {
        var design = new HashMap<Long, BlockState>();
        var stone = GingerIslandBlocks.get("ginger_caldera_floor").defaultBlockState();
        var slab = ModBlocks.CALDERA_CRUST_SLAB.get().defaultBlockState();
        var ochreSlab = GingerIslandBlocks.get("ginger_north_cliff_slab");
        for (int i = 0; i < edge.length; i++) {
            for (int z = 9; z <= edge[i]; z++) {
                int x = left + i;
                // On the lake side the old ochre cap left a few yellow tips
                // below the seam. Continue the red bed around these exposed ends.
                for (int y = LAVA + 1; y < 100; y++) {
                    var tip = new BlockPos(x, y, z);
                    var old = planned(terrain, tip);
                    if (old.is(ochreSlab)) design.put(tip.asLong(), slab.getBlock().withPropertiesOf(old));
                }
                if (planned(terrain, new BlockPos(x, LAVA, z)).is(Blocks.LAVA)) continue;
                int top = Math.min(100, ledgeY[i] + edge[i] - z);
                for (int y = LAVA + 1; y <= top; y++) {
                    var pos = new BlockPos(x, y, z);
                    var old = planned(terrain, pos);
                    if (!old.isAir() && !old.is(slab.getBlock())) continue;
                    // The lower shelves die out at the toe. Under an existing
                    // overhang carry the bearing stone all the way to its soffit.
                    boolean tip = y == top && z == edge[i] && planned(terrain, pos.above()).isAir();
                    design.put(pos.asLong(), tip ? slab : stone);
                }
            }
        }
        // The western toe is two adjacent half blocks, keyed into the rock
        // immediately behind them. Its narrow overhang leaves lava underneath.
        if (left == 9) design.put(new BlockPos(11, 97, 13).asLong(), slab);
        BasinStructures.applyDesign(terrain, landmarks, design);
    }

    static void upgradeCarvingFoot(ServerLevel level) {
        var landmarks = BasinStructures.LANDMARKS;
        for (int i = BasinStructures.CARVING_FOOT; i < BasinStructures.NORTH_BAYS; i++)
            applyLandmark(level, landmarks.get(i));
    }

    private static void northBay(Map<Long, BlockState> terrain, List<Landmark> landmarks,
                                 Block contact, int left, int[] firstWet, BlockPos... detachedLip) {
        var floor = GingerIslandBlocks.get("ginger_caldera_floor");
        var wall = GingerIslandBlocks.get("ginger_caldera_wall");
        var capSlab = GingerIslandBlocks.get("ginger_north_cliff_slab");
        var crustSlab = ModBlocks.CALDERA_CRUST_SLAB.get();
        var rocks = java.util.Set.of(floor, wall, GingerIslandBlocks.get("ginger_volcano_wall"),
                GingerIslandBlocks.get("ginger_north_cliff_block"), capSlab, crustSlab, Blocks.BASALT);
        var cut = new HashMap<Long, BlockState>();
        for (int i = 0; i < firstWet.length; i++) {
            int x = left + i, shore = firstWet[i];
            for (int z = shore - 4; z < 40; z++) {
                var line = new BlockPos(x, LAVA, z);
                if (planned(terrain, line).is(Blocks.LAVA)) break;
                if (!rocks.contains(planned(terrain, line).getBlock())) continue;
                int inland = shore - z;
                // The ledges step back from the dark lake-facing foot. The
                // floor deepens over the first two wet cells to meet the old bed.
                int top = LAVA + (inland > 0 ? 1 + inland * (inland + 1) / 2 : inland == 0 ? -1 : -2);
                var surface = line;
                while (rocks.contains(planned(terrain, surface.above()).getBlock())) surface = surface.above();
                if (surface.getY() <= top || !planned(terrain, surface.above()).isAir()) continue;
                // Include the bearing and clearance in the old-save check so
                // an excavation or structure on this bank preserves the cove.
                cut.put(surface.above().asLong(), Blocks.AIR.defaultBlockState());
                var bearing = new BlockPos(x, top - 1, z);
                cut.put(bearing.asLong(), planned(terrain, bearing));
                for (int y = top; y <= surface.getY(); y++) {
                    var pos = new BlockPos(x, y, z);
                    var state = y == top ? (inland > 0 ? floor : wall).defaultBlockState()
                            : y <= LAVA ? Blocks.LAVA.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    cut.put(pos.asLong(), state);
                }
            }
        }
        // The cut exposes the inside of the old ochre cap. Carry the reddish
        // bed seen under the inscription along the newly exposed faces. Only
        // rock against the cut is dressed, including turns around the two noses.
        var exposed = new HashMap<Long, BlockState>();
        for (var entry : cut.entrySet()) {
            if (!entry.getValue().isAir() && !entry.getValue().is(Blocks.LAVA)) continue;
            var p = BlockPos.of(entry.getKey());
            if (planned(terrain, p).isAir()) continue;
            for (var direction : Direction.Plane.HORIZONTAL) {
                var face = p.relative(direction);
                var next = cut.getOrDefault(face.asLong(), planned(terrain, face));
                if (!rocks.contains(next.getBlock()) || next.is(crustSlab) || next.is(capSlab)) continue;
                int bedding = 98 + (int) Math.round(1.6 * Math.sin((face.getX() - left) * .22));
                if (face.getY() <= bedding) {
                    exposed.put(face.asLong(), (face.getY() == bedding ? contact : floor).defaultBlockState());
                }
            }
        }
        cut.putAll(exposed);
        // Remove only the mapped tips with no remaining bearing. Their
        // previous states are checked with the rest of the inlet.
        for (var pos : detachedLip) cut.put(pos.asLong(), Blocks.AIR.defaultBlockState());
        BasinStructures.applyDesign(terrain, landmarks, cut);
    }

    private static void talusBelowCarving(Map<Long, BlockState> terrain, List<Landmark> landmarks, int[][] sections) {
        var design = new HashMap<Long, BlockState>();
        var bed = GingerIslandBlocks.get("ginger_caldera_floor").defaultBlockState();
        var joint = GingerIslandBlocks.get("ginger_caldera_wall").defaultBlockState();
        var basalt = GingerIslandBlocks.get("ginger_volcano_wall");
        var lip = ModBlocks.CALDERA_CRUST_SLAB.get().defaultBlockState();
        for (int i = 1; i < sections.length; i++) {
            var a = sections[i - 1];
            var b = sections[i];
            for (int x = a[0]; x < b[0] + (i == sections.length - 1 ? 1 : 0); x++) {
                double t = (double)(x - a[0]) / (b[0] - a[0]);
                double upper = Mth.lerp(t, a[1], b[1]);
                double shelf = Mth.lerp(t, a[2], b[2]);
                double toe = Mth.lerp(t, a[3], b[3]);
                double jointHeight = 97.5 + .085 * (x - 22);
                for (int z = (int)upper - 1; z <= toe; z++) {
                    double surface = z <= shelf
                            ? Mth.clampedLerp(100.7, jointHeight, (z - upper) / (shelf - upper))
                            : Mth.lerp((z - shelf) / (toe - shelf), jointHeight, LAVA + 1.4);
                    int halfSteps = (int)Math.round(surface * 2);
                    int top = (halfSteps - 1) / 2;
                    // Grow from the actual bed of the two inlets. The original
                    // pre-inlet column height no longer describes that bed.
                    var bearing = new BlockPos(x, top, z);
                    while (bearing.getY() > LAVA - 8) {
                        var state = planned(terrain, bearing);
                        if (!(state.isAir() || state.is(Blocks.LAVA))) break;
                        bearing = bearing.below();
                    }
                    if (bearing.getY() >= top) continue;
                    var support = planned(terrain, bearing);
                    if (!support.is(bed.getBlock()) && !support.is(joint.getBlock())
                            && !support.is(lip.getBlock()) && !support.is(Blocks.BASALT)
                            && !support.is(GingerIslandBlocks.get("ginger_volcano_wall"))
                            && !support.is(GingerIslandBlocks.get("ginger_north_cliff_block"))) continue;
                    design.put(bearing.asLong(), support.is(lip.getBlock()) ? bed : support);
                    for (int y = bearing.getY() + 1; y <= top; y++) {
                        boolean half = y == top && (halfSteps & 1) != 0;
                        var state = y <= LAVA ? joint : half ? lip : bed;
                        design.put(new BlockPos(x, y, z).asLong(), state);
                    }
                    var clearance = new BlockPos(x, top + 1, z);
                    design.put(clearance.asLong(), planned(terrain, clearance));
                }
                // Two small outcrops beneath the outer thirds of the relief.
                // Their crests dip towards the open middle; a continuous shelf
                // here reads as an artificial beam from the level of the forge.
                int distance = Math.min(Math.abs(x - 14), Math.abs(x - 28));
                if (distance <= 4) {
                    int crest = 100 - (distance + 1) / 2;
                    int nose = (x < 21 ? 15 : 16) - (distance + 1) / 2;
                    for (int y = crest - 2; y <= crest; y++) {
                        int front = y == crest - 2 ? nose - 1 : nose;
                        for (int z = front; z >= front - 4; z--) {
                            var pos = new BlockPos(x, y, z);
                            var old = design.getOrDefault(pos.asLong(), planned(terrain,pos));
                            if (!old.isAir()) break;
                            boolean exposedTop = y == crest && planned(terrain,pos.above()).isAir();
                            design.put(pos.asLong(), exposedTop && z == front ? lip : bed);
                        }
                    }
                }
                // The source shows red-brown bedrock under the inscription.
                // The basalt seam continues above and beside these exposures.
                for (int y = 98; y <= 100; y++) {
                    for (int z = 10; z <= 15; z++) {
                        var pos = new BlockPos(x, y, z);
                        if (planned(terrain,pos).is(basalt) && planned(terrain,pos.south()).isAir()
                                && x >= 12 && x <= 32) design.put(pos.asLong(), bed);
                    }
                }
            }
        }
        BasinStructures.applyDesign(terrain, landmarks, design);
    }

    private static void northRockFace(Map<Long, BlockState> terrain, List<Landmark> landmarks, int[][] stations) {
        var cap = GingerIslandBlocks.get("ginger_north_cliff_block").defaultBlockState();
        var lip = GingerIslandBlocks.get("ginger_north_cliff_slab").defaultBlockState();
        var bed = GingerIslandBlocks.get("ginger_caldera_floor").defaultBlockState();
        var seam = GingerIslandBlocks.get("ginger_volcano_wall").defaultBlockState();
        for (int i = 1; i < stations.length; i++) {
            var left = stations[i - 1];
            var right = stations[i];
            var section = new HashMap<Long, BlockState>();
            for (int x = left[0]; x < right[0]; x++) {
                double t = (double)(x - left[0]) / (right[0] - left[0]);
                double brow = left[1] + t * (right[1] - left[1]);
                double foot = left[2] + t * (right[2] - left[2]);
                double crest = left[3] + t * (right[3] - left[3]);
                for (int z = 8; z <= foot; z++) {
                    // Preserve the open pool and headroom for the northern monkey family.
                    if (x >= 14 && x <= 18 && z >= 13) continue;
                    double rise = z <= brow ? crest - .35 * (brow - z)
                            : crest - (crest - LAVA - .6) * (z - brow) / (foot - brow);
                    int top = (int)Math.floor(rise);
                    // Follow the existing lake bed, including under the two rock toes.
                    for (int y = basinHeight(x,z) + 1; y <= top; y++) {
                        var pos = new BlockPos(x, y, z);
                        var old = planned(terrain, pos);
                        if (!old.isAir() && !old.is(Blocks.LAVA)) {
                            if (!old.is(cap.getBlock()) && !old.is(bed.getBlock()) && !old.is(seam.getBlock())
                                    && !old.is(lip.getBlock()) && !old.is(ModBlocks.CALDERA_CRUST_SLAB.get())
                                    && !old.is(GingerIslandBlocks.get("ginger_caldera_wall"))) break;
                            // Tie the new face to its original bearing on existing saves.
                            section.put(pos.asLong(), old);
                            continue;
                        }
                        boolean half = y == top && rise - top < .5;
                        double band = 98.4 + .048 * (x - 21) - .18 * (z - 12);
                        BlockState stone;
                        if (y > band + 1.3) stone = half ? lip : cap;
                        else if (half) stone = ModBlocks.CALDERA_CRUST_SLAB.get().defaultBlockState();
                        else if (y > band && z < brow + 1) stone = seam;
                        else stone = bed;
                        section.put(pos.asLong(), stone);
                    }
                }
            }
            BasinStructures.applyDesign(terrain, landmarks, section);
        }
    }

    static void upgradeNorthRockFace(ServerLevel level) {
        var marks = BasinStructures.LANDMARKS;
        for (int i = BasinStructures.NORTH_ROCK_FACE; i < BasinStructures.APPROACH_RIDGE; i++) applyLandmark(level, marks.get(i));
        level.players().forEach(CalderaTerrain::liftFromNorthFace);
    }

    static void liftFromNorthFace(net.minecraft.server.level.ServerPlayer player) {
        var feet = player.blockPosition();
        if (player.isSpectator() || feet.getX() < 0 || feet.getX() > 46 || feet.getZ() < 7
                || feet.getZ() > 21 || feet.getY() < 84 || feet.getY() > 106) return;
        var marks = BasinStructures.LANDMARKS;
        for (int i = BasinStructures.NORTH_ROCK_FACE; i < BasinStructures.APPROACH_RIDGE; i++) {
            if (coveredByLandmark(player, marks.get(i))) {
                liftAboveRock(player, 24, VolcanoSummit.mainStair(player.serverLevel()));
                return;
            }
        }
    }

    static void plantLakesidePalms(ServerLevel level) {
        var landmarks = BasinStructures.LANDMARKS;
        for (int i = BasinStructures.LAKESIDE_PALMS; i < BasinStructures.NORTH_ROCK_FACE; i++) {
            applyLandmark(level, landmarks.get(i));
        }
    }

    static void upgradeNorthBays(ServerLevel level) {
        var landmarks = BasinStructures.LANDMARKS;
        for (int i = BasinStructures.NORTH_BAYS; i < BasinStructures.LAKESIDE_PALMS; i++) applyLandmark(level, landmarks.get(i));
        level.players().forEach(CalderaTerrain::recoverFromFormerBank);
    }

    static void upgradeNorthHeadlands(ServerLevel level) {
        var marks = BasinStructures.LANDMARKS;
        for (int i = BasinStructures.NORTH_HEADLANDS; i < BasinStructures.FORGE_INLETS; i++) applyLandmark(level, marks.get(i));
        level.players().forEach(CalderaTerrain::liftFromHeadland);
    }

    static void liftFromHeadland(net.minecraft.server.level.ServerPlayer player) {
        var feet = player.blockPosition();
        if (player.isSpectator() || feet.getZ() < -39 || feet.getZ() > 52
                || feet.getX() < -50 || feet.getX() > 94 || feet.getY() > 135) return;
        var marks = BasinStructures.LANDMARKS;
        for (int i = BasinStructures.NORTH_HEADLANDS; i < BasinStructures.FORGE_INLETS; i++) {
            if (coveredByLandmark(player, marks.get(i))) {
                liftAboveRock(player, 36, VolcanoSummit.mainStair(player.serverLevel()));
                return;
            }
        }
    }

    static void upgradeSouthForks(ServerLevel level) {
        var marks = BasinStructures.LANDMARKS;
        for (int i = BasinStructures.SOUTH_FORKS; i < BasinStructures.NORTH_TALUS; i++) applyLandmark(level, marks.get(i));
        level.players().forEach(CalderaTerrain::liftFromSouthFork);
    }

    static void liftFromSouthFork(net.minecraft.server.level.ServerPlayer player) {
        var feet = player.blockPosition();
        if (player.isSpectator() || feet.getZ() < 35 || feet.getZ() > 138
                || feet.getX() < -55 || feet.getX() > 96 || feet.getY() > 110) return;
        var marks = BasinStructures.LANDMARKS;
        for (int i = BasinStructures.SOUTH_FORKS; i < BasinStructures.NORTH_TALUS; i++) {
            if (coveredByLandmark(player, marks.get(i))) {
                liftAboveRock(player, 24, VolcanoSummit.mainStair(player.serverLevel()));
                return;
            }
        }
    }

    static void upgradeNorthTalus(ServerLevel level) {
        var marks = BasinStructures.LANDMARKS;
        for (int i = BasinStructures.NORTH_TALUS; i < BasinStructures.WEST_CAUSEWAY; i++) applyLandmark(level, marks.get(i));
        level.players().forEach(CalderaTerrain::liftFromNorthTalus);
    }

    static void liftFromNorthTalus(net.minecraft.server.level.ServerPlayer player) {
        var pos = player.blockPosition();
        if (player.isSpectator() || pos.getX() < 7 || pos.getX() > 39 || pos.getZ() < 2 || pos.getZ() > 19
                || pos.getY() < LAVA - 7 || pos.getY() > 101) return;
        var marks = BasinStructures.LANDMARKS;
        for (int i = BasinStructures.NORTH_TALUS; i < BasinStructures.WEST_CAUSEWAY; i++) {
            if (coveredByLandmark(player, marks.get(i))) {
                liftAboveRock(player, 12, VolcanoSummit.mainStair(player.serverLevel()));
                return;
            }
        }
    }

    private static void summitDoor(Map<Long,BlockState> terrain, List<Landmark> landmarks, BlockPos stair, boolean main) {
        var changes = new HashMap<Long,BlockState>();
        var stone = GingerIslandBlocks.get("ginger_dwarf_brick").defaultBlockState();
        var cap = GingerIslandBlocks.get(main ? "ginger_north_cliff_block" : "ginger_dwarf_capstone").defaultBlockState();
        var lamp = ModBlocks.MINE_LAMP.get().defaultBlockState()
                .setValue(com.stardew.craft.block.mine.MineLampBlock.FACING,Direction.NORTH)
                .setValue(com.stardew.craft.block.mine.MineLampBlock.THEME,com.stardew.craft.block.mine.MineLampBlock.Theme.LAVA);
        for (int x=-1; x<=2; x++) {
            boolean pier = x == -1 || x == 2;
            for (int h=pier ? 1 : 4; h<=4; h++) {
                var pos = stair.offset(x,h,0);
                var old = planned(terrain,pos);
                if (!old.isAir() && !old.is(GingerIslandBlocks.get("ginger_north_cliff_block"))) return;
                changes.put(pos.asLong(), h == 4 ? cap : stone);
            }
            if (pier) {
                var front = stair.offset(x,3,-1);
                if (planned(terrain,front).isAir()) changes.put(front.asLong(),lamp);
            }
        }
        BasinStructures.applyDesign(terrain,landmarks,changes);
    }

    static void markSummitDoors(ServerLevel level) {
        var marks = BasinStructures.LANDMARKS;
        for (int i=BasinStructures.PASSAGE_MOUTHS; i<marks.size(); i++) applyLandmark(level, marks.get(i));
    }

    static void upgradeWestCauseway(ServerLevel level) {
        var marks = BasinStructures.LANDMARKS;
        for (int i = BasinStructures.WEST_CAUSEWAY; i < BasinStructures.PASSAGE_MOUTHS; i++) applyLandmark(level, marks.get(i));
        level.players().forEach(CalderaTerrain::liftFromWestCauseway);
    }

    static void liftFromWestCauseway(net.minecraft.server.level.ServerPlayer player) {
        var pos = player.blockPosition();
        if (player.isSpectator() || pos.getX() < -4 || pos.getX() > 22 || pos.getZ() < 32 || pos.getZ() > 45
                || pos.getY() < LAVA - 7 || pos.getY() > LAVA + 2) return;
        var marks = BasinStructures.LANDMARKS;
        for (int i = BasinStructures.WEST_CAUSEWAY; i < BasinStructures.PASSAGE_MOUTHS; i++) {
            if (coveredByLandmark(player, marks.get(i))) {
                liftAboveRock(player, 12, VolcanoSummit.WEST_STAIR);
                return;
            }
        }
    }

    static void openForgeInlets(ServerLevel level) {
        var marks = BasinStructures.LANDMARKS;
        for (int i = BasinStructures.FORGE_INLETS; i < BasinStructures.SOUTH_FORKS; i++) applyLandmark(level, marks.get(i));
        level.players().forEach(CalderaTerrain::recoverFromFormerBank);
    }

    static void openUpperInlets(ServerLevel level) {
        var marks = BasinStructures.LANDMARKS;
        for (int i = BasinStructures.UPPER_INLETS; i < BasinStructures.NORTH_HEADLANDS; i++) applyLandmark(level, marks.get(i));
        level.players().forEach(CalderaTerrain::recoverFromFormerBank);
    }

    static void recoverFromFormerBank(net.minecraft.server.level.ServerPlayer player) {
        var level = player.serverLevel();
        var support = BlockPos.containing(player.getX(), player.getY() - .2, player.getZ());
        if (support.getZ() < 0 || support.getZ() > 40 || support.getX() < -15 || support.getX() > 67
                || support.getY() < LAVA || support.getY() > 112 || !player.onGround()
                || player.isSpectator() || player.getAbilities().flying || player.isPassenger()) return;
        var lake = new BlockPos(support.getX(), LAVA, support.getZ());
        if (!level.getBlockState(lake).is(Blocks.LAVA)
                || !level.noCollision(player, player.getBoundingBox().move(0, -.2, 0))) return;
        for (int i = BasinStructures.NORTH_BAYS; i < BasinStructures.SOUTH_FORKS; i++) {
            if (i >= BasinStructures.LAKESIDE_PALMS && i < BasinStructures.UPPER_INLETS
                    || i >= BasinStructures.NORTH_HEADLANDS && i < BasinStructures.FORGE_INLETS) continue;
            var old = BasinStructures.LANDMARKS.get(i).before;
            var bearing = old.get(support.asLong());
            if (bearing == null || old.get(support.above().asLong()) != Blocks.AIR.defaultBlockState()) continue;
            var shape = bearing.getCollisionShape(level, support);
            if (shape.isEmpty() || Math.abs(player.getY() - support.getY() - shape.max(Direction.Axis.Y)) > .22) continue;
            // A player saved standing on the former surface should resume on
            // the nearest dry lip. Respect a surviving player-built platform.
            for (int north = 1; north <= 32; north++) {
                var column = lake.north(north);
                // On login only the chunk containing the old shelf may be ready.
                level.getChunkAt(column);
                var bank = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
                if (bank.getY() <= LAVA + 1 || !level.getFluidState(bank.below()).isEmpty()) continue;
                var at = LeoTreehouseDoor.landing(level, bank, player);
                if (at.isPresent()) {
                    var feet = at.get();
                    com.stardew.craft.warp.ModTeleport.to(player, level, feet.x, feet.y, feet.z,
                            player.getYRot(), player.getXRot());
                    player.fallDistance = 0;
                    return;
                }
            }
        }
    }

    static boolean upgradeSouthLanding(ServerLevel level) {
        return applyLandmark(level, BasinStructures.LANDMARKS.get(BasinStructures.SOUTH_LANDING));
    }

    /** Recover a visitor saved in the old ground profile when another player upgraded the island. */
    static void liftFromOldLanding(net.minecraft.server.level.ServerPlayer player) {
        var level = player.serverLevel();
        var feet = player.blockPosition();
        if (player.isSpectator() || feet.getX() < 15 || feet.getX() > 28
                || feet.getZ() < 46 || feet.getZ() > 69 || feet.getY() < 90 || feet.getY() > 102) return;
        level.getChunkAt(feet);
        if (coveredByLandmark(player, BasinStructures.LANDMARKS.get(BasinStructures.SOUTH_LANDING))) {
            liftAboveRock(player, 10, VolcanoSummit.UPPER_MAIN_STAIR);
        }
    }

    private static boolean coveredByLandmark(net.minecraft.server.level.ServerPlayer player, Landmark shelf) {
        var level = player.serverLevel();
        var bounds = player.getBoundingBox().deflate(1.0e-6);
        var body = net.minecraft.world.phys.shapes.Shapes.create(bounds);
        var corners = BlockPos.betweenClosed(BlockPos.containing(bounds.minX,bounds.minY,bounds.minZ),
                BlockPos.containing(bounds.maxX,bounds.maxY,bounds.maxZ));

        for (var pos : corners) {
            var key = pos.asLong();
            var raised = shelf.after.get(key);
            if (raised == null || raised == shelf.before.get(key) || raised != level.getBlockState(pos)) continue;
            var shape = raised.getCollisionShape(level, pos).move(pos.getX(),pos.getY(),pos.getZ());
            if (net.minecraft.world.phys.shapes.Shapes.joinIsNotEmpty(body,shape,net.minecraft.world.phys.shapes.BooleanOp.AND)) {
                return true;
            }
        }
        return false;
    }

    private static void liftAboveRock(net.minecraft.server.level.ServerPlayer player, int maxRise, BlockPos stair) {
        var level = player.serverLevel();
        var feet = player.blockPosition();
        // Keep the saved horizontal position and view, including on the
        // half-height caps. Check the player's full footprint and headroom.
        for (int up = 0; up <= maxRise; up++) {
            var bearing = feet.above(up);
            var shape = level.getBlockState(bearing).getCollisionShape(level, bearing);
            if (shape.isEmpty()) continue;
            double y = bearing.getY() + shape.max(Direction.Axis.Y);
            if (y <= player.getY() || !level.getWorldBorder().isWithinBounds(bearing)
                    || !level.getFluidState(BlockPos.containing(player.getX(), y, player.getZ())).isEmpty()) continue;
            var body = player.getBoundingBox().move(0, y - player.getY(), 0);
            if (!level.noCollision(player, body) || level.noCollision(player, body.move(0, -.03, 0))) continue;
            com.stardew.craft.warp.ModTeleport.to(player, level, player.getX(), y, player.getZ(),
                    player.getYRot(), player.getXRot());
            player.fallDistance = 0;
            return;
        }
        VolcanoPassages.land(player, level, stair.north(2).above(2), Direction.NORTH);
    }

    private static BlockState planned(Map<Long,BlockState> cells, BlockPos pos) {
        var state = cells.get(pos.asLong());
        return state == null ? basinRock(pos) : state;
    }

    /** Extend the two lateral arms of the lake between the existing palm headlands.
     * Each sealed inlet and its retaining bank migrate together on visited summits. */
    private static void lakeInlet(Map<Long, BlockState> terrain, List<Landmark> landmarks,
                                  int outward, int[][] sections) {
        var cap = GingerIslandBlocks.get("ginger_north_cliff_block");
        var foot = GingerIslandBlocks.get("ginger_caldera_floor");
        var dark = GingerIslandBlocks.get("ginger_caldera_wall");
        var seam = GingerIslandBlocks.get("ginger_volcano_wall");
        var lip = GingerIslandBlocks.get("ginger_north_cliff_slab");
        var limits = new HashMap<Long, Integer>();
        int start = sections[0][0], end = sections[sections.length - 1][0];
        terrain.forEach((key, state) -> {
            var p = BlockPos.of(key);
            if ((p.getX() - 22) * outward < 16 || p.getZ() < start - 5 || p.getZ() > end + 5
                    || state.isAir() || state.is(cap) || state.is(foot) || state.is(dark)
                    || state.is(seam) || state.is(lip)) return;
            // Feather both the cut and the back slope into the intact palm roots.
            for (int dz = -5; dz <= 5; dz++) for (int dx = -5; dx <= 5; dx++) {
                int limit = (int) (2.2 * Math.hypot(dx, dz));
                limits.merge(ChunkPos.asLong(p.getX() + dx, p.getZ() + dz), limit, Math::min);
            }
        });
        int[] oldShore = new int[end - start + 1];
        int[] waterline = new int[oldShore.length];
        for (int i = 1; i < sections.length; i++) {
            int[] a = sections[i - 1], b = sections[i];
            for (int z = a[0]; z <= b[0]; z++) {
                int shore = outward < 0 ? -40 : 90;
                while ((shore - 22) * outward > 0 && HighBasin.MAP.at(shore, z) % 8 != 2)
                    shore -= outward;
                oldShore[z - start] = shore;
                double t = (double) (z - a[0]) / (b[0] - a[0]);
                waterline[z - start] = shore + outward * (int) Math.round(a[1] + t * (b[1] - a[1]));
            }
        }
        var design = new HashMap<Long, BlockState>();
        for (int i = 1; i < sections.length; i++) {
            int[] a = sections[i - 1], b = sections[i];
            for (int z = a[0] + 1; z <= b[0] && z < end; z++) {
                double t = (double) (z - a[0]) / (b[0] - a[0]);
                int shore = oldShore[z - start];
                // Beyond the end of the west inlet the first lava is on the
                // far side of the walkable shortcut. Keep the entire neck.
                if (outward < 0 && shore > -4) continue;
                int reach = (waterline[z - start] - shore) * outward;
                double crest = a[2] + t * (b[2] - a[2]);
                double setback = a[3] + t * (b[3] - a[3]);

                for (int offset = 1; offset < reach + setback + 24; offset++) {
                    int x = shore + outward * offset;
                    int back = offset - reach;
                    int old = basinHeight(x, z);
                    // Include previously authored cut faces, slabs and added rock courses.
                    while (!planned(terrain, new BlockPos(x, old + 1, z)).isAir()
                            && planned(terrain, new BlockPos(x, old + 1, z)).getFluidState().isEmpty()) old++;
                    while (planned(terrain, new BlockPos(x, old, z)).isAir()) old--;
                    // The bank turns in two axes. Distance to the nearest
                    // water (including the next section) rounds its two noses.
                    double inland = Math.max(0, back);
                    for (int other = Math.max(start, z - 12); other <= Math.min(end, z + 12); other++) {
                        double across = Math.max(0, outward * (x - waterline[other - start]));
                        inland = Math.min(inland, Math.hypot(across, other - z));
                    }
                    int target;
                    if (back <= 0) {
                        target = LAVA - Math.min(4, 1 - back);
                    } else if (inland < setback) {
                        // Red vertical toe, then a broken shelf rising to the upper cap.
                        target = (int) Math.round(LAVA + 2 + (crest - LAVA - 2) * inland / setback);
                    } else {
                        target = Math.max(old, (int) Math.round(crest - Math.max(0, back - setback - 2) * .94));
                    }
                    int limit = Math.min(limits.getOrDefault(ChunkPos.asLong(x, z), 32),
                            2 * Math.min(z - start, end - z));
                    // The back of the rim is part of the existing mountainside.
                    // Let the new cap die into it rather than extruding a high spur.
                    int rise = Math.min(limit, Math.max(0, 7 - Math.max(0, back - 4) / 2));
                    target = com.stardew.craft.port.PortJava.clamp(target, old - limit, old + rise);
                    if (back > 0 && back <= 4 && old + limit > LAVA) target = Math.max(target, LAVA + 1);
                    boolean flooded = back <= 0 && target < LAVA && limit > 0;
                    if (target == old && !flooded) continue;
                    int ceiling = Math.max(old, flooded ? LAVA : target);
                    int contact = (int) Math.round(crest - 4 - Math.max(0, setback - back) * .65);
                    for (int y = Math.min(old, target); y <= ceiling; y++) {
                        var p = new BlockPos(x, y, z);
                        var prior = planned(terrain, p);
                        BlockState next;
                        if (y > target) {
                            next = y <= LAVA && flooded ? Blocks.LAVA.defaultBlockState() : Blocks.AIR.defaultBlockState();
                        } else if (y < LAVA || y < contact && (back <= setback || y < target - 2)) {
                            next = (y < LAVA ? dark : foot).defaultBlockState();
                        } else if (y == contact && back < setback && target > y + 1) {
                            next = seam.defaultBlockState();
                        } else {
                            next = cap.defaultBlockState().setValue(GingerIslandSurfaceBlock.VARIANT,
                                    Math.floorMod(Math.floorDiv(x + z, 6) + Math.floorDiv(y, 3), 3));
                        }
                        if (prior != next) design.put(p.asLong(), next);
                    }
                }
            }
        }
        BasinStructures.applyDesign(terrain, landmarks, design);
    }

    private static void southWaterline(Map<Long, BlockState> terrain, List<Landmark> landmarks,
                                       int left, int[] shore) {
        var design = new HashMap<Long, BlockState>();
        var crust = GingerIslandBlocks.get("ginger_caldera_floor");
        var ochre = GingerIslandBlocks.get("ginger_north_cliff_block");
        var rock = GingerIslandBlocks.get("ginger_caldera_wall");
        var shelf = ModBlocks.CALDERA_CRUST_SLAB.get().defaultBlockState();
        var cap = GingerIslandBlocks.get("ginger_north_cliff_slab").defaultBlockState();
        for (int i = 0; i < shore.length; i++) {
            int x = left + i;
            int oldShoreZ = 58;
            while (oldShoreZ >= 43 && !planned(terrain, new BlockPos(x, LAVA, oldShoreZ)).is(Blocks.LAVA)) oldShoreZ--;
            if (oldShoreZ < 43 || oldShoreZ == shore[i]) continue;
            int end = oldShoreZ < shore[i] ? shore[i] + 2 : oldShoreZ;
            for (int z = Math.min(oldShoreZ, shore[i]) + 1; z <= end; z++) {
                var at = new BlockPos(x, LAVA, z);
                if (oldShoreZ > shore[i]) {
                    int inland = z - shore[i];
                    if (!planned(terrain, at.above()).isAir()
                            || inland >= 3 && !planned(terrain, at.above(2)).isAir()) continue;
                    // Build the submerged foot from the intact lake bed upwards.
                    for (var p = at; planned(terrain, p).is(Blocks.LAVA); p = p.below())
                        design.put(p.asLong(), p.equals(at) ? crust.defaultBlockState() : rock.defaultBlockState());
                    design.put(at.above().asLong(), inland == 1 ? shelf : crust.defaultBlockState());
                    if (inland >= 3) design.put(at.above(2).asLong(), ochre.defaultBlockState());
                } else {
                    // An extension or plant above the column owns its support too.
                    int top = LAVA;
                    while (!planned(terrain, new BlockPos(x, top + 1, z)).isAir()) top++;
                    boolean natural = true;
                    for (int y = LAVA; y <= top; y++) {
                        var state = planned(terrain, new BlockPos(x, y, z));
                        if (!state.is(crust) && !state.is(ochre) && !state.is(rock)) {
                            natural = false;
                            break;
                        }
                    }
                    if (!natural) continue;
                    int inland = Math.max(0, z - shore[i]);
                    int lipY = LAVA + inland;
                    if (top < lipY) continue;
                    // A shallow cove over an intact sill. Guard its floor and
                    // neighbours during migration so a player's excavation stays dry.
                    if (inland == 0) {
                        for (var direction : Direction.values()) {
                            var neighbour = at.relative(direction);
                            design.putIfAbsent(neighbour.asLong(), planned(terrain, neighbour));
                        }
                    }
                    var lip = switch (inland) {
                        case 0 -> Blocks.LAVA.defaultBlockState();
                        case 1 -> shelf;
                        default -> cap;
                    };
                    design.put(new BlockPos(x, lipY, z).asLong(), lip);
                    for (int y = lipY + 1; y <= top + 1; y++)
                        design.put(new BlockPos(x, y, z).asLong(), Blocks.AIR.defaultBlockState());
                }
            }
        }
        BasinStructures.applyDesign(terrain, landmarks, design);
    }

    /** Ground plants are anchored at the lower leaf/node on Caldera.AlwaysFront.
     * Narrow vines hang from the nearest outward face with two rock courses.
     * Each planting checks its support separately when updating an existing save. */
    private static void southGarden(Map<Long,BlockState> cells, List<Landmark> landmarks) {
        int[][] palms = {{-1,89,63},{18,96,64},{43,95,60}};
        for (var site : palms) {
            var root = new BlockPos(site[0],site[1],site[2]);
            var parts = new HashMap<Long,BlockState>();
            palm(parts,root.getX(),root.getY(),root.getZ(),0);
            gardenPlant(cells,landmarks,parts,root.below());
        }
        int[][] rosettes = {{47,97,53,0},{53,96,56,2},{10,95,60,1},{34,97,60,2},
                {54,85,65,0},{31,94,65,3},{37,91,66,2},{13,91,69,0},
                {-7,96,58,2},{-13,93,61,1}};
        for (var site : rosettes) {
            var root = new BlockPos(site[0],site[1],site[2]);
            var parts = new HashMap<Long,BlockState>();
            decor(parts,"ginger_island_broadleaf_rosette",root,Direction.from2DDataValue(site[3]));
            gardenPlant(cells,landmarks,parts,root.below());
        }
        // At the bottom of the west wash the original rosette projects from
        // the rock. Extend the supported brow one block to clear its rear leaves.
        var westPocket = new HashMap<Long,BlockState>();
        var rosette = new BlockPos(-7,85,68);
        decor(westPocket,"ginger_island_broadleaf_rosette",rosette,Direction.WEST);
        boolean clear = westPocket.keySet().stream().allMatch(key -> planned(cells,BlockPos.of(key)).isAir());
        for (int x = -8; x <= -6; x++) {
            var base = new BlockPos(x,83,68);
            var rock = planned(cells,base);
            clear &= rock.is(GingerIslandBlocks.get("ginger_north_cliff_block")) && planned(cells,base.above()).isAir();
            westPocket.put(base.asLong(),rock);
            westPocket.put(base.above().asLong(),rock);
        }
        if (clear) BasinStructures.applyDesign(cells,landmarks,westPocket);
        var vine = ModBlocks.CALDERA_RIM_VINE.get();
        int[][] vines = {{-5,96,56,3},{55,95,57,0},{40,98,58,0},{2,95,60,0},{54,90,60,0},
                {24,97,63,3},{10,91,68,0},{3,84,68,0},{21,90,71,0},{45,85,70,3}};
        for (var site : vines) {
            var root = new BlockPos(site[0],site[1],site[2]);
            var outward = Direction.from2DDataValue(site[3]);
            var main = vine.defaultBlockState().setValue(MapDecorStaticBlock.FACING,outward);
            var parts = new HashMap<Long,BlockState>();
            for (var pos : vine.placementPositions(root,outward))
                parts.put(pos.asLong(),pos.equals(root) ? main : main.setValue(MapDecorStaticBlock.PART,MapDecorStaticBlock.Part.EXTENSION));
            var support = root.relative(outward.getOpposite());
            gardenPlant(cells,landmarks,parts,support,support.below());
        }
    }

    private static void gardenPlant(Map<Long,BlockState> cells, List<Landmark> landmarks,
                                    Map<Long,BlockState> plant, BlockPos... supports) {
        if (plant.keySet().stream().anyMatch(key -> !planned(cells,BlockPos.of(key)).isAir())) return;
        for (var support : supports) {
            var state = planned(cells,support);
            if (!state.is(GingerIslandBlocks.get("ginger_north_cliff_block"))
                    && !state.is(GingerIslandBlocks.get("ginger_caldera_floor"))
                    && !state.is(GingerIslandBlocks.get("ginger_caldera_wall"))
                    && !state.is(GingerIslandBlocks.get("ginger_volcano_wall"))) return;
            plant.put(support.asLong(),state);
        }
        BasinStructures.applyDesign(cells,landmarks,plant);
    }

    private static Map<Long,BlockState> pathLedge(Map<Long,BlockState> cells, int[][] rows) {
        var design = new HashMap<Long,BlockState>();
        var rock = GingerIslandBlocks.get("ginger_caldera_floor");
        var shelf = ModBlocks.CALDERA_CRUST_SLAB.get().defaultBlockState();
        for (var row : rows) {
            for (int x = row[1]; x <= row[2]; x++) {
                var foot = new BlockPos(x,LAVA+1,row[0]);
                var support = planned(cells,foot);
                if (!support.is(rock) || !planned(cells,foot.above()).isAir()) continue;
                design.put(foot.asLong(),shelf);
                design.put(foot.above().asLong(),Blocks.AIR.defaultBlockState());
            }
        }
        return design;
    }

    private static Map<Long,BlockState> headlandPeak(Map<Long,BlockState> fixtures, int left,
                                                     int[] ridgeHeights, int[] ridgeDepths) {
        var design = new HashMap<Long,BlockState>();
        var rock = GingerIslandBlocks.get("ginger_north_cliff_block");
        var lip = GingerIslandBlocks.get("ginger_north_cliff_slab").defaultBlockState();
        for (int i = 0; i < ridgeHeights.length; i++) {
            int x = left + i;
            for (int dz = -7; dz <= 6; dz++) {
                int z = ridgeDepths[i] + dz;
                if (HighBasin.MAP.at(x,z) % 8 == 2) continue;
                // The toes broaden to the rear. The short, steeper lake face
                // breaks at half courses before it reaches the lower escarpment.
                double height = ridgeHeights[i] - (dz < 0 ? -dz*.85 : dz*1.42);
                int ground = basinHeight(x,z);
                // Judge the exposed cap. A thin buried layer of red rock is
                // bedrock too; treating it as a protected tree cuts vertical
                // slots through the peak. Leave crowns and planted ledges clear.
                for (int y = ridgeHeights[i]+8; y > ground; y--) {
                    var existing = fixtures.get(new BlockPos(x,y,z).asLong());
                    if (existing != null && !existing.isAir()) { ground = y; break; }
                }
                var surface = new BlockPos(x,ground,z);
                if (!fixtures.getOrDefault(surface.asLong(),basinRock(surface)).is(rock)) continue;
                int edge = Math.min(Math.min(i, ridgeHeights.length-1-i), Math.min(dz+7, 6-dz));
                height = Math.min(height, ground + Math.min(5.0, edge*.9));
                int top = (int)Math.floor(height);
                boolean half = height-top >= .36;
                if (ground > top) continue;
                for (int y = ground+1; y <= top; y++) {
                    int bedding = Math.floorMod(x/4 + z/3 + y/2, 7);
                    design.put(new BlockPos(x,y,z).asLong(),
                            rock.defaultBlockState().setValue(GingerIslandSurfaceBlock.VARIANT, bedding < 2 ? 2 : 0));
                }
                if (half) design.put(new BlockPos(x,top+1,z).asLong(), lip);
            }
        }
        return design;
    }

    /** A steep lake face and a longer backslope meet at the crest. Existing
     * palms and rock fixtures bound the new ground all around their roots. */
    private static Map<Long,BlockState> rimShoulder(Map<Long,BlockState> fixtures, int outward, int[][] stations) {
        var rock = GingerIslandBlocks.get("ginger_north_cliff_block").defaultBlockState();
        var red = GingerIslandBlocks.get("ginger_caldera_floor").defaultBlockState();
        var dark = GingerIslandBlocks.get("ginger_volcano_wall").defaultBlockState();
        int left = java.util.Arrays.stream(stations).mapToInt(row -> row[1]).min().orElseThrow() - 18;
        int right = java.util.Arrays.stream(stations).mapToInt(row -> row[1]).max().orElseThrow() + 18;
        var ceiling = new HashMap<Long,Integer>();
        fixtures.forEach((key,state) -> {
            if (state.isAir()) return;
            var p = BlockPos.of(key);
            if (p.getX() < left || p.getX() > right || p.getZ() < stations[0][0]-4
                    || p.getZ() > stations[stations.length-1][0]+4) return;
            for (int dz=-4; dz<=4; dz++) for (int dx=-4; dx<=4; dx++) {
                int limit = p.getY() - 1 + 2 * (Math.abs(dx) + Math.abs(dz));
                ceiling.merge(ChunkPos.asLong(p.getX()+dx,p.getZ()+dz), limit, Math::min);
            }
        });
        var shoulder = new HashMap<Long,BlockState>();
        for (int i=1; i<stations.length; i++) {
            var a = stations[i-1];
            var b = stations[i];
            for (int z=a[0]; z<b[0]; z++) {
                double t = (z-a[0])/(double)(b[0]-a[0]);
                double spine = a[1]+t*(b[1]-a[1]);
                double crest = a[2]+t*(b[2]-a[2]);
                double brow = a[3]+t*(b[3]-a[3]);
                for (int x=(int)Math.floor(spine)-14; x<=(int)Math.ceil(spine)+14; x++) {
                    if (HighBasin.MAP.at(x,z)%8 == 2) continue;
                    double depth = (x-spine)*outward;
                    double face = Math.max(0,-depth-brow);
                    double drop = depth > 0 ? Math.max(0,depth-1)*1.10
                            : Math.min(4,face*3.2) + Math.max(0,face-1.25)*1.3;
                    int floor = basinHeight(x,z);
                    int top = Math.min((int)Math.round(crest-drop),
                            ceiling.getOrDefault(ChunkPos.asLong(x,z), Integer.MAX_VALUE));
                    // A short recess cuts into the lake face beneath the cap.
                    // It opens out across strike and closes at the headland.
                    boolean recess = outward < 0 ? z>=11 && z<=15 : z>=25 && z<=33;
                    int contact = (int)Math.round(crest - 4 - Math.max(0,depth)*.35);
                    for (int y=floor+1; y<=top; y++) {
                        if (recess && face>.15 && y==contact && top>contact) continue;
                        // The red foot is exposed on the inward face. The dark
                        // contact dips with the bed, then vanishes under the cap.
                        var state = y < contact ? red : y == contact && top >= y+2 ? dark : rock;
                        shoulder.put(new BlockPos(x,y,z).asLong(),state);
                    }
                }
            }
        }
        return shoulder;
    }

    /** Stations describe Z, centre X, west and east half-widths, and signed
     * relief above the existing slope. A broad crown breaks into a short
     * outward-facing scarp. The opposite side tapers into its drainage. */
    private static void southSpur(Map<Long,BlockState> cells, List<Landmark> landmarks, int[][] stations) {
        var ochre = GingerIslandBlocks.get("ginger_north_cliff_block");
        var red = GingerIslandBlocks.get("ginger_caldera_floor").defaultBlockState();
        var dark = GingerIslandBlocks.get("ginger_volcano_wall").defaultBlockState();
        // Grade back into every intact root, stair roof, previous gully and
        // material boundary. A hard per-column exclusion leaves narrow shafts.
        var clearance = new HashMap<Long,Integer>();
        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE;
        for (var station : stations) {
            minX = Math.min(minX,station[1]-station[2]);
            maxX = Math.max(maxX,station[1]+station[3]);
        }
        for (int z = stations[0][0]-3; z <= stations[stations.length-1][0]+3; z++) {
            for (int x = minX-3; x <= maxX+3; x++) {
                int ground = basinHeight(x,z);
                boolean reserved = !basinRock(new BlockPos(x,ground,z)).is(ochre);
                for (int y = ground-6; !reserved && y <= ground+7; y++) {
                    reserved = cells.containsKey(new BlockPos(x,y,z).asLong());
                }
                if (!reserved) continue;
                for (int dz = -3; dz <= 3; dz++) for (int dx = -3; dx <= 3; dx++) {
                    int limit = (int)Math.floor(1.65*Math.hypot(dx,dz));
                    if (limit < 6) clearance.merge(ChunkPos.asLong(x+dx,z+dz),limit,Math::min);
                }
            }
        }
        for (int i = 1; i < stations.length; i++) {
            var a = stations[i-1];
            var b = stations[i];
            var section = new HashMap<Long,BlockState>();
            for (int z = a[0]; z < b[0]; z++) {
                double t = (z-a[0])/(double)(b[0]-a[0]);
                double spine = a[1]+t*(b[1]-a[1]);
                double west = a[2]+t*(b[2]-a[2]);
                double east = a[3]+t*(b[3]-a[3]);
                double height = a[4]+t*(b[4]-a[4]);
                for (int x = (int)Math.ceil(spine-west); x <= spine+east; x++) {
                    double offset = x-spine;
                    double distance = Math.abs(offset)/(offset < 0 ? west : east);
                    boolean scarp = spine < 20 ? offset < 0 : offset > 0;
                    double profile = scarp ? Math.min(1, (1-distance)*2.5) : 1-distance*distance;
                    int relief = (int)Math.round(height*profile);
                    int limit = clearance.getOrDefault(ChunkPos.asLong(x,z),6);
                    relief = com.stardew.craft.port.PortJava.clamp(relief,-limit,limit);
                    if (relief == 0) continue;
                    int surface = basinHeight(x,z);
                    int target = surface+relief;
                    var foot = new BlockPos(x,surface,z);
                    var cap = basinRock(foot);
                    if (relief < 0) {
                        lowerSurface(cells,section,x,z,target);
                    } else {
                        section.put(foot.asLong(),cap);
                        int contact = target - (scarp && distance < .76 ? 2 : 3);
                        for (int y = surface+1; y <= target; y++) {
                            var stone = y < contact ? red : y == contact ? dark : cap;
                            section.put(new BlockPos(x,y,z).asLong(),stone);
                        }
                        section.put(new BlockPos(x,target+1,z).asLong(),Blocks.AIR.defaultBlockState());
                    }
                }
            }
            BasinStructures.applyDesign(cells,landmarks,section);
        }
    }

    private static Map<Long,BlockState> southWash(Map<Long,BlockState> occupied, int start,
                                                   int[] spine, int[] radius) {
        var cut = new HashMap<Long,BlockState>();
        for (int i = 0; i < spine.length; i++) {
            for (int dx = 1-radius[i]; dx < radius[i]; dx++) {
                int x = spine[i] + dx, z = start + i;
                // The outer bank is steep and the inner bank exposes a broader shelf.
                int inset = radius[i] - Math.abs(dx);
                int depth = dx < 0 ? Math.min(3, inset) : (inset+1)/2;
                lowerSurface(occupied, cut, x, z, basinHeight(x,z) - depth);
            }
        }
        return cut;
    }

    private static void lowerSurface(Map<Long,BlockState> occupied, Map<Long,BlockState> cut,
                                     int x, int z, int target) {
        int surface = basinHeight(x,z);
        if (target >= surface || target <= SEA_LEVEL || HighBasin.MAP.at(x,z) % 8 == 2) return;
        // Leave planted roots and stair roofs on their
        // own intact columns. Include the head space in the old-save comparison.
        for (int y = target; y <= surface+1; y++) {
            if (occupied.containsKey(new BlockPos(x,y,z).asLong())) return;
        }
        var ground = new BlockPos(x,target,z);
        cut.put(ground.asLong(),basinRock(new BlockPos(x,surface,z)));
        for (int y = target+1; y <= surface+1; y++)
            cut.put(new BlockPos(x,y,z).asLong(),Blocks.AIR.defaultBlockState());
    }

    // The original boolean was shared by the small furnace with its separate
    // headworks and the later single large casting. Identify the installed blocks.
    static boolean upgradeHighLandmarks(ServerLevel level, int version, boolean headworksPending) {
        var landmarks = BasinStructures.LANDMARKS;
        boolean smallForge = level.getBlockState(VolcanoSummit.FORGE).is(GingerIslandBlocks.get("ginger_caldera_forge"));
        boolean oldHeadworks = smallForge && (version == 1 || headworksPending || level.getBlockState(new BlockPos(19,96,19))
                .is(GingerIslandBlocks.get("ginger_volcano_vent_brick")));
        boolean forgeReady = true;
        int first = version >= 14 ? BasinStructures.SOUTH_LANDING
                : version == 13 ? BasinStructures.CRATER_SIDES
                : version == 12 ? BasinStructures.NORTH_DIVIDE
                : version == 11 ? BasinStructures.INSCRIPTION_SHOULDERS
                : version == 10 ? BasinStructures.SOUTH_WATERLINE
                : version == 9 ? BasinStructures.LAKE_INLETS
                : version == 8 ? BasinStructures.CARVING_CORNICE
                : version == 7 ? BasinStructures.SOUTH_SPURS
                : version == 6 ? BasinStructures.SOUTH_GARDEN
                : version == 5 ? BasinStructures.FLANK_PEAKS_LANDMARK
                : version == 4 ? BasinStructures.CLIFF_CARVING_LANDMARK
                : version == 3 ? BasinStructures.SIDE_RIM_LANDMARK
                : version == 2 ? BasinStructures.CROWN_LANDMARK
                : version == 0 ? 0 : BasinStructures.FIRST_SHORE_PATCH;
        if (oldHeadworks) {
            forgeReady = upgradeOldHeadworks(level);
            first = 1;
        }
        for (int i = first; i < BasinStructures.SOUTH_LANDING; i++) applyLandmark(level,landmarks.get(i));
        return forgeReady;
    }

    private static boolean upgradeOldHeadworks(ServerLevel level) {
        if (!level.getBlockState(VolcanoSummit.FORGE).is(GingerIslandBlocks.get("ginger_caldera_forge"))) return true;
        var forge = com.stardew.craft.port.PortJava.getFirst(BasinStructures.LANDMARKS);
        var before = new HashMap<>(forge.before);
        var after = new HashMap<>(forge.after);
        retiredHeadworks().forEach((key,state) -> {
            before.put(key,state);
            after.putIfAbsent(key,basinRock(BlockPos.of(key)));
        });
        if (!applyLandmark(level,new Landmark(before,after))) return false;
        repairBuriedCarving(level);
        return true;
    }

    // An earlier installation filled the carving's lowest extension with the crest.
    // That removed the multiblock. Only restore the exact footprint left by that build.
    private static void repairBuriedCarving(ServerLevel level) {
        var carving = new HashMap<Long,BlockState>();
        decor(carving,"ginger_caldera_monument",ORIGINAL_CARVING,Direction.SOUTH);
        var buried = carvingLedge();
        var before = new HashMap<Long,BlockState>();
        for (var key : carving.keySet()) before.put(key,buried.getOrDefault(key,basinRock(BlockPos.of(key))));
        applyLandmark(level,new Landmark(before,carving));
    }

    /** Historical authored footprint, used only to check and retire the old furnace. */
    private static Map<Long,BlockState> retiredHeadworks() {
        var cells = new HashMap<Long,BlockState>();
        var bed = GingerIslandBlocks.get("ginger_caldera_wall").defaultBlockState();
        var casing = GingerIslandBlocks.get("ginger_volcano_wall").defaultBlockState();
        var brick = ModBlocks.GRAY_BROWN_BRICKS.get().defaultBlockState();
        var lip = Blocks.WAXED_EXPOSED_CUT_COPPER_SLAB.defaultBlockState();
        var copper = Blocks.WAXED_EXPOSED_CUT_COPPER.defaultBlockState();
        var grate = Blocks.WAXED_CUT_COPPER.defaultBlockState();
        // Footings descend through the liquid to bedrock; the outer elbows
        // remain independent and the far shore stays visible between them.
        for (int x = 17; x <= 28; x++) {
            int end = Math.min(x - 17, 28 - x);
            int front = end == 0 ? 16 : end == 1 ? 17 : 19;
            int back = end < 2 ? 16 : 15;
            for (int z = back; z <= front; z++) {
                for (int y = basinHeight(x,z) + 1; y <= 94; y++)
                    cells.put(new BlockPos(x,y,z).asLong(),bed);
                cells.put(new BlockPos(x,95,z).asLong(),casing);
            }
        }
        for (int x = 19; x <= 26; x++) {
            boolean jamb = x == 19 || x == 26;
            boolean mouth = x == 21 || x == 24;
            for (int z = 16; z <= 18; z++) {
                cells.put(new BlockPos(x,96,z).asLong(),brick);
                cells.put(new BlockPos(x,97,z).asLong(),jamb ? copper : casing);
            }
            if (mouth) {
                // Sealed liquid behind the grate also illuminates the sight glasses at night.
                cells.put(new BlockPos(x,97,17).asLong(),Blocks.LAVA.defaultBlockState());
                cells.put(new BlockPos(x,97,18).asLong(),grate);
            }
            cells.put(new BlockPos(x,98,16).asLong(),jamb ? copper : brick);
            cells.put(new BlockPos(x,98,17).asLong(),jamb ? copper : casing);
            cells.put(new BlockPos(x,98,18).asLong(),jamb ? copper : lip);
            cells.put(new BlockPos(x,99,17).asLong(),jamb ? lip : Blocks.AIR.defaultBlockState());
        }
        for (int x : new int[]{17,18,27,28}) {
            decor(cells,"ginger_volcano_well_pipe",new BlockPos(x,96,16),Direction.NORTH);
        }
        for (int x : new int[]{19,26}) {
            decor(cells,"ginger_volcano_vent_brick",new BlockPos(x,96,19),Direction.SOUTH);
            cells.put(new BlockPos(x,97,19).asLong(),lip);
        }
        return Map.copyOf(cells);
    }

    private static boolean applyLandmark(ServerLevel level, Landmark landmark) {
        boolean changed = false;
        for (var entry : landmark.after.entrySet()) {
            var p = BlockPos.of(entry.getKey());
            var state = level.getBlockState(p);
            if (state == entry.getValue() || state == BasinStructures.FINAL_AT_OVERLAPS.get(entry.getKey())) continue;
            changed = true;
            if (state != landmark.before.get(entry.getKey()) || level.getBlockEntity(p) != null) {
                return false;
            }
        }
        if (!changed) return true;
        MapDecorStaticBlock.runWithDropsSuppressed(() -> {
            // Remove the old root before installing overlapping new cells.
            if (landmark.after.containsKey(VolcanoSummit.HIGH_FORGE.asLong())
                    && level.getBlockState(VolcanoSummit.FORGE).is(GingerIslandBlocks.get("ginger_caldera_forge")))
                level.removeBlock(VolcanoSummit.FORGE,false);
            if (landmark.after.containsKey(CROWN_CARVING.asLong())
                    && level.getBlockState(ORIGINAL_CARVING).is(GingerIslandBlocks.get("ginger_caldera_monument")))
                level.removeBlock(ORIGINAL_CARVING,false);
            if (landmark.after.containsKey(CLIFF_CARVING.asLong())
                    && level.getBlockState(CROWN_CARVING).is(GingerIslandBlocks.get("ginger_caldera_monument")))
                level.removeBlock(CROWN_CARVING,false);
            landmark.after.forEach((key,state) -> {
                var p = BlockPos.of(key);
                var current = level.getBlockState(p);
                if (current != state && current != BasinStructures.FINAL_AT_OVERLAPS.get(key))
                    level.setBlock(p,state,Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            });
        });
        return true;
    }

    @Override protected Codec<? extends ChunkGenerator> codec() { return TERRAIN_CODEC; }
    private static void placeHighCliffPalm(Map<Long,BlockState> map, int nearX, int nearZ) {
        var outward = nearX < 22 ? Direction.WEST : Direction.EAST;
        var palm = (CliffPalmBlock) GingerIslandBlocks.get("ginger_south_palm_cliff");
        var facing = CliffPalmBlock.facingForWall(outward);
        BlockPos best = null;
        int bestScore = Integer.MIN_VALUE;
        for (int x = nearX - 4; x <= nearX + 4; x++) {
            for (int z = nearZ - 4; z <= nearZ + 4; z++) {
                int support = basinHeight(x - outward.getStepX(), z);
                if (support <= basinHeight(x,z) || HighBasin.MAP.at(x,z) % 8 == 2) continue;
                var root = new BlockPos(x,support,z);
                // Include the crown's trunk cells in the clearance test so it does
                // not disappear into the adjacent shoulder after the chunk loads.
                int score = 2 * support - (x-nearX)*(x-nearX) - (z-nearZ)*(z-nearZ);
                if (score <= bestScore) continue;
                boolean clear = palm.placementPositions(root,facing).stream().allMatch(pos ->
                        pos.getY() > basinHeight(pos.getX(),pos.getZ()) && !map.containsKey(pos.asLong()));
                if (clear) {
                    bestScore = score;
                    best = root;
                }
            }
        }
        if (best != null) decor(map,"ginger_south_palm_cliff",best,facing);
    }

    private static final int[] SEA_BED = {47,4};
    private static int[] column(int x, int z) {
        int index = Surface.FLANKS.at(x, z);
        return index != 0 ? FOOTHILL_COLUMNS[index] : originalColumn(x, z);
    }
    private static int[] originalColumn(int x,int z) {
        var map=Surface.MAP;
        int i=x-map.min, j=z-map.min;
        return i>=0 && j>=0 && i<map.size && j<map.size ? map.columns[j*map.size+i] : SEA_BED;
    }

    private static Map<Long,BlockState> features() {
        var map=new HashMap<Long,BlockState>();
        decor(map,"ginger_caldera_monument",new BlockPos(25,102,14),Direction.SOUTH);
        decor(map,"ginger_caldera_forge",VolcanoSummit.FORGE,Direction.SOUTH);
        map.put(VolcanoSummit.CHEST.asLong(),ModBlocks.VOLCANO_TREASURE.get().defaultBlockState()
                .setValue(VolcanoTreasureBlock.RARE,true).setValue(VolcanoTreasureBlock.SUMMIT,true));
        var step = GingerIslandBlocks.get("ginger_north_cliff_slab").defaultBlockState();
        for (var exit : List.of(VolcanoSummit.NINTH_EXIT,VolcanoSummit.SHORTCUT_EXIT)) {
            for (int dx=0; dx<2; dx++) {
                map.put(exit.east(dx).asLong(),step);
                map.put(exit.east(dx).north().above().asLong(),step);
            }
        }
        int[][] palms={{13,10,0},{29,10,1},{6,17,0},{38,16,2},{2,25,2},{44,30,1},
                {1,36,1},{43,39,0},{8,42,0},{31,42,1},{18,46,2},{36,48,0}};
        for (var palm:palms) {
            int y=column(palm[0],palm[1])[0]+1;
            palm(map, palm[0], y, palm[1], palm[2]);
        }
        for (var grove : Surface.GROVES.values()) {
            for (var plant : grove) map.putAll(plant.parts());
        }
        cliffPalm(map,5,24,Direction.WEST);
        cliffPalm(map,40,23,Direction.EAST);
        cliffPalm(map,7,37,Direction.WEST);
        cliffPalm(map,41,37,Direction.EAST);
        cliffPalm(map,14,13,Direction.NORTH);
        cliffPalm(map,29,13,Direction.NORTH);
        String[] plants={"ginger_island_broadleaf_rosette","ginger_island_yellowgreen_leaf_clump","ginger_island_curled_fern"};
        int[][] patches={{8,33},{13,34},{15,35},{18,37},{27,36},{29,35},{32,34},{37,35},
                {7,38},{9,39},{13,41},{16,39},{25,42},{27,44},{35,38},{38,36},
                {42,35},{3,32},{12,44},{14,47},{31,39},{36,42},{40,45},{5,42}};
        for(int i=0;i<patches.length;i++) {
            int x=patches[i][0], z=patches[i][1];
            decor(map,plants[i%3],new BlockPos(x,column(x,z)[0]+1,z),Direction.from2DDataValue(i%4));
        }
        return Map.copyOf(map);
    }
    private static void palm(Map<Long,BlockState> map, int x, int y, int z, int species) {
        for (var cell : Surface.MAP.palms[species]) {
            var pos = new BlockPos(x + Integer.parseInt(cell[0]), y + Integer.parseInt(cell[1]), z + Integer.parseInt(cell[2]));
            var block = BuiltInRegistries.BLOCK.get(new ResourceLocation(cell[3])).defaultBlockState();
            if (block.hasProperty(net.minecraft.world.level.block.RotatedPillarBlock.AXIS))
                block = block.setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, Direction.Axis.byName(cell[4]));
            if (block.hasProperty(LeavesBlock.PERSISTENT)) block = block.setValue(LeavesBlock.PERSISTENT, true);
            map.putIfAbsent(pos.asLong(), block);
        }
    }

    private record Planting(BlockPos root, Map<Long,BlockState> parts) {}
    private static Map<ChunkPos,List<Planting>> foothillPlants() {
        String[] low = {"ginger_island_broadleaf_rosette", "ginger_island_yellowgreen_leaf_clump", "ginger_island_curled_fern"};
        var result = new HashMap<ChunkPos,List<Planting>>();
        var reserved = new java.util.HashSet<Long>();
        for (int[] site : Surface.FLANKS.plants) {
            int x = site[0], z = site[1], species = site[2];
            var root = new BlockPos(x, column(x, z)[0] + 1, z);
            var parts = new HashMap<Long,BlockState>();
            if (species < 3) palm(parts, x, root.getY(), z, species);
            else decor(parts, low[species - 3], root, Direction.from2DDataValue(site[3]));
            var chunk = new ChunkPos(root);
            if (parts.keySet().stream().anyMatch(key -> {
                var pos = BlockPos.of(key);
                return !chunk.equals(new ChunkPos(pos)) || reserved.contains(key)
                        || pos.getY() <= column(pos.getX(), pos.getZ())[0];
            })) continue;
            reserved.addAll(parts.keySet());
            result.computeIfAbsent(chunk, unused -> new ArrayList<>()).add(new Planting(root, parts));
        }
        return result;
    }

    static void restoreFoothillPlants(net.minecraft.server.level.ServerLevel level, ChunkPos chunk) {
        for (var plant : Surface.GROVES.getOrDefault(chunk, List.of())) {
            if (!level.getBlockState(plant.root().below()).is(ModBlocks.GRASS_BLOCK.get())
                    || plant.parts().keySet().stream().anyMatch(k -> !level.isEmptyBlock(BlockPos.of(k)))) continue;
            plant.parts().forEach((key, state) -> level.setBlock(BlockPos.of(key), state,
                    net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE));
        }
    }

    private static void cliffPalm(Map<Long,BlockState> map, int nearX,int nearZ,Direction outward) {
        BlockPos anchor=null;
        int best=Integer.MAX_VALUE;
        for(int x=nearX-3;x<=nearX+3;x++) for(int z=nearZ-3;z<=nearZ+3;z++) {
            int ledge=column(x-outward.getStepX(),z-outward.getStepZ())[0];
            int ground=column(x,z)[0];
            if(ledge<=ground || column(x,z)[1]==2)continue;
            int score=(x-nearX)*(x-nearX)+(z-nearZ)*(z-nearZ);
            if(score<best) {best=score;anchor=new BlockPos(x,ledge,z);}
        }
        if(anchor!=null) decor(map,"ginger_south_palm_cliff",anchor,CliffPalmBlock.facingForWall(outward));
    }

    private static void decor(Map<Long,BlockState> map,String id,BlockPos anchor,Direction facing) {
        var block=(MapDecorStaticBlock) GingerIslandBlocks.get(id);
        var state=block.defaultBlockState().setValue(MapDecorStaticBlock.FACING,facing);
        for(var pos:block.placementPositions(anchor,facing)) {
            var part=pos.equals(anchor)?state:state.setValue(MapDecorStaticBlock.PART,MapDecorStaticBlock.Part.EXTENSION);
            map.putIfAbsent(pos.asLong(),part);
        }
    }

    /** The south shore has two narrow stair cuts. Continue the last tread under the
     * bank so the descent reads as a passage when viewed from the lava lake. */
    private static Map<BlockPos,BlockState> stairCut(BlockPos exit) {
        var ledge = GingerIslandBlocks.get("ginger_north_cliff_block").defaultBlockState();
        var cap = GingerIslandBlocks.get("ginger_north_cliff_slab").defaultBlockState();
        var lining = GingerIslandBlocks.get("ginger_volcano_wall").defaultBlockState();
        var tread = GingerIslandBlocks.get("ginger_caldera_floor").defaultBlockState();
        var proposed = new java.util.LinkedHashMap<BlockPos, BlockState>();
        for (int x = 0; x < 2; x++) {
            proposed.put(exit.offset(x, 2, -2), Blocks.AIR.defaultBlockState());
            proposed.put(exit.offset(x, 1, -2), tread);
            proposed.put(exit.offset(x, 1, -1), cap);
            proposed.put(exit.offset(x, 0, 0), tread);
            // Two full blocks of headroom under the rock lip, with the bottom
            // tread continuing into a shaded landing before the back wall.
            for (int z = 1; z <= 2; z++) {
                proposed.put(exit.offset(x, -1, z), lining);
                proposed.put(exit.offset(x, 0, z), Blocks.AIR.defaultBlockState());
                proposed.put(exit.offset(x, 1, z), Blocks.AIR.defaultBlockState());
                proposed.put(exit.offset(x, 2, z), z == 1 ? cap : ledge);
                if (z == 2) proposed.put(exit.offset(x, 3, z), cap);
            }
            for (int y = -1; y <= 1; y++) proposed.put(exit.offset(x, y, 3), lining);
            proposed.put(exit.offset(x, 2, 3), cap);
        }
        // Dark exposed strata on the inner cheeks, merging into the existing
        // ochre bank above. Keep the two approaches open across their full width.
        for (int x : new int[]{-1, 2}) {
            // Remove the exposed top stone on both sides. A downslope palm
            // reaches into the western column below it; keep its crown intact.
            proposed.put(exit.offset(x, 3, 2), Blocks.AIR.defaultBlockState());
            if (x > 0) proposed.put(exit.offset(x, 2, 2), cap);
            proposed.put(exit.offset(x, 3, 1), Blocks.AIR.defaultBlockState());
            proposed.put(exit.offset(x, 2, 1), x < 0 ? cap : ledge);
            for (int z = 0; z <= 2; z++) {
                proposed.put(exit.offset(x, 0, z), lining);
                proposed.put(exit.offset(x, 1, z), ledge.setValue(GingerIslandSurfaceBlock.VARIANT, 1));
            }
        }
        return proposed;
    }

    static void recessStairMouth(ServerLevel level, BlockPos exit) {
        var proposed = stairCut(exit);
        var cap = GingerIslandBlocks.get("ginger_north_cliff_slab").defaultBlockState();
        for (var pos : proposed.keySet()) {
            boolean originalTread = pos.equals(exit) || pos.equals(exit.east())
                    || pos.equals(exit.north().above()) || pos.equals(exit.north().above().east());
            var old = originalTread ? cap : material(pos.getX(), pos.getY(), pos.getZ(), column(pos.getX(), pos.getZ()));
            if (level.getBlockState(pos) != old || level.getBlockEntity(pos) != null) return;
        }
        proposed.forEach((pos, state) -> level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
    }

    /** The two points beneath the carved north face follow the dry shore cells (18,17) and (26,17). */
    static void placeNorthSpurs(net.minecraft.server.level.ServerLevel summit) {
        rockShelf(summit, 16, 15, 98, 100, 101, 100, 99);
        rockShelf(summit, 17, 16, 98, 100, 99, 97);
        rockShelf(summit, 18, 17, 97);
        rockShelf(summit, 23, 15, 99, 100, 101, 100, 99, 99);
        rockShelf(summit, 24, 16, 97, 99, 100, 99, 97);
        rockShelf(summit, 26, 17, 98);
        var oldWall = GingerIslandBlocks.get("ginger_caldera_wall").defaultBlockState();
        for (int z = 0; z < 48; z++) {
            for (int x = 0; x < 48; x++) {
                int[] bank = column(x, z);
                if (bank[1] != 0 || bank[0] != LAVA + 1 || !alongLava(x, z)) continue;
                var pos = new BlockPos(x, LAVA, z);
                if (summit.getBlockState(pos) == oldWall && summit.getBlockState(pos.above()) == material(x, LAVA + 1, z, bank)) {
                    summit.setBlockAndUpdate(pos, material(x, LAVA, z, bank));
                }
            }
        }
    }

    private static void rockShelf(net.minecraft.server.level.ServerLevel summit, int startX, int z, int... crest) {
        var cap = GingerIslandBlocks.get("ginger_north_cliff_block").defaultBlockState();
        var foot = cap.setValue(GingerIslandSurfaceBlock.VARIANT, 1);
        for (int i = 0; i < crest.length; i++) {
            int x = startX + i;
            int[] natural = column(x, z);
            int ground = natural[0];
            var base = new BlockPos(x, ground, z);
            if (summit.getBlockState(base) != material(x, ground, z, natural)) continue;
            // Keep any building, vegetation or excavation in an already visited caldera.
            boolean clear = true;
            for (int y = ground + 1; y <= crest[i]; y++) {
                if (!summit.isEmptyBlock(new BlockPos(x, y, z))) { clear = false; break; }
            }
            if (!clear) continue;
            for (int y = ground + 1; y <= crest[i]; y++) {
                summit.setBlockAndUpdate(new BlockPos(x, y, z), y == crest[i] ? cap : foot);
            }
        }
    }

    // Half-block surface heights relative to y=100. The former profile is
    // needed only to recognise rock placed by the previous summit installer.
    private record RimRow(int x, int z, int[] crest, int[] former) {}

    static void shapeLakeRim(ServerLevel level, boolean hadFormerCrests) {
        var stone = GingerIslandBlocks.get("ginger_north_cliff_block").defaultBlockState();
        var slab = GingerIslandBlocks.get("ginger_north_cliff_slab").defaultBlockState();
        for (var row : Surface.RIM) {
            for (int i = 0; i < row.crest.length; i++) {
                int x = row.x + i;
                var ground = column(x, row.z);
                if (ground[1] != 1) continue;
                int natural = (ground[0] + 1) * 2;
                int before = hadFormerCrests && row.former != null
                        ? Math.max(natural, 200 + row.former[i]) : natural;
                int after = 200 + row.crest[i];
                if (after == before) continue;
                reshapeRockColumn(level, x, row.z, ground, before, after, stone, slab);
            }
        }
    }

    private static void reshapeRockColumn(ServerLevel level, int x, int z, int[] ground,
                                          int before, int after, BlockState stone, BlockState slab) {
        if (level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) != (before + 1) / 2) return;
        int first = Math.min(ground[0], Math.min(before, after) / 2 - 1);
        int highest = (Math.max(before, after) - 1) / 2;
        // Compare the original surface, the entire cut and its bedding before
        // changing any blocks. A damaged or player-built column remains intact.
        for (int y = first; y <= highest; y++) {
            var pos = new BlockPos(x, y, z);
            if (level.getBlockState(pos) != rimBlock(pos, ground, before, stone, slab)
                    || level.getBlockEntity(pos) != null) return;
            if (2 * y + 2 > after && 2 * y < before) {
                for (var outward : Direction.Plane.HORIZONTAL) {
                    var neighbour = level.getBlockState(pos.relative(outward));
                    if (neighbour.getBlock() instanceof CliffPalmBlock
                            && neighbour.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN
                            && neighbour.getValue(MapDecorStaticBlock.FACING).getClockWise() == outward) return;
                }
            }
        }
        for (int y = first; y <= highest; y++) {
            var pos = new BlockPos(x, y, z);
            var shaped = rimBlock(pos, ground, after, stone, slab);
            if (level.getBlockState(pos) != shaped) level.setBlock(pos, shaped, Block.UPDATE_CLIENTS);
        }
    }

    private static BlockState rimBlock(BlockPos pos, int[] ground, int surface, BlockState stone, BlockState slab) {
        int y = pos.getY();
        if (2 * y >= surface) return Blocks.AIR.defaultBlockState();
        if (2 * y + 1 == surface) return slab;
        if (y <= ground[0]) return material(pos.getX(), y, pos.getZ(), ground);
        int top = surface / 2;
        return stone.setValue(GingerIslandSurfaceBlock.VARIANT, y < top - 2 ? 1 : y == top - 2 ? 2 : 0);
    }

    private static int carvingBedLimit(int x, int z) {
        return 103 - Math.min(2, Math.abs(x - 22) / 2) - Math.max(0, 11 - z);
    }

    /** Exposed country rock behind the carved tablet, in half-blocks above Y=100. */
    static void bedNorthCarving(ServerLevel level) {
        var anchor = new BlockPos(25, 102, 14);
        if (!level.getBlockState(anchor).is(GingerIslandBlocks.get("ginger_caldera_monument"))) return;
        int[][] heights = {
                {4, 5, 6, 7, 8, 9, 10, 9, 8, 7, 6, 5, 4},
                {4, 5, 6, 7, 9, 10, 12, 11, 9, 8, 7, 5, 4},
                {4, 5, 6, 7, 9, 11, 12, 11, 9, 8, 6, 5, 4},
                {3, 5, 6, 7, 8, 10, 11, 10, 8, 7, 6, 5, 4}
        };
        var slab = GingerIslandBlocks.get("ginger_north_cliff_slab").defaultBlockState();
        for (int row = 0; row < heights.length; row++) {
            int z = 10 + row;
            for (int i = 0; i < heights[row].length; i++) {
                int x = 16 + i;
                int[] ground = column(x, z);
                int base = ground[0];
                if (x >= 17 && x <= 27) {
                    base = Math.min(base, carvingBedLimit(x, z));
                }
                int surface = 200 + heights[row][i];
                if (ground[1] != 1 || surface <= 2 * (base + 1)
                        || level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) != base + 1) continue;
                var bed = new BlockPos(x, base, z);
                if (level.getBlockState(bed) != material(x, base, z, ground)) continue;
                int[] raised = {(surface - 1) / 2, 1};
                for (int y = base + 1; 2 * y < surface; y++) {
                    var state = 2 * y + 1 == surface ? slab : material(x, y, z, raised);
                    level.setBlock(new BlockPos(x, y, z), state, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /** Match the outward-growing palms and the continuous ledge below the north carving. */
    static void finishNorthBank(ServerLevel level) {
        rimPalm(level, 13, 10, 0, new BlockPos(13, 97, 10), Direction.WEST);
        rimPalm(level, 29, 10, 1, new BlockPos(29, 100, 11), Direction.EAST);
        rimPalm(level, 6, 17, 0, new BlockPos(6, 97, 17), Direction.WEST);
        rimPalm(level, 38, 16, 2, new BlockPos(38, 101, 14), Direction.EAST);
        bankLedge(level, 15, 14, 99, 100, 101);
        bankLedge(level, 27, 14, 101, 100, 99);
        bankLedge(level, 15, 15, 99, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 100, 99, 99);
        bankLedge(level, 16, 16, 98, 99, 100, 99, 99, 99, 99, 99, 99, 99, 100, 99, 98);
        // The source has a continuous red-brown cross-section beneath its ochre rim.
        // Follow the lake shore in plan so the same bed turns around each buttress.
        var bed = GingerIslandBlocks.get("ginger_caldera_floor").defaultBlockState();
        for (int z = 15; z <= 33; z++) {
            for (int x = 4; x <= 42; x++) {
                int[] rock = column(x, z);
                if (rock[1] != 1 || !alongLava(x, z)) continue;
                int top = Math.min(rock[0], z <= 18 ? 97 : 96);
                for (int y = LAVA + 1; y <= top; y++) {
                    var pos = new BlockPos(x, y, z);
                    if (level.getBlockState(pos) == material(x, y, z, rock)) {
                        level.setBlock(pos, bed, Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
    }

    /** Earlier installations added a tiled apron. Restore the original rock spit
     * only if the forge, the full apron and the rock beneath it are intact. */
    static void restoreForgeFooting(ServerLevel level) {
        var forge = GingerIslandBlocks.get("ginger_caldera_forge");
        if (!level.getBlockState(VolcanoSummit.FORGE).is(forge)) return;
        var tiles = ModBlocks.GRAY_BROWN_BRICKS.get().defaultBlockState();
        var apron = new ArrayList<BlockPos>(14);
        for (int z = 21; z <= 24; z++) {
            for (int x = 21; x <= 24; x++) {
                if (z == 24 && (x == 21 || x == 24)) continue;
                var pos = new BlockPos(x, LAVA + 1, z);
                var ground = column(x, z);
                var above = level.getBlockState(pos.above());
                if (ground[1] != 0 || level.getBlockState(pos) != tiles
                        || level.getBlockState(pos.below()) != material(x, LAVA, z, ground)
                        || !above.isAir() && !above.is(forge) || level.getBlockEntity(pos) != null) return;
                apron.add(pos);
            }
        }
        for (var pos : apron) {
            var original = material(pos.getX(), pos.getY(), pos.getZ(), column(pos.getX(), pos.getZ()));
            level.setBlock(pos, original, Block.UPDATE_CLIENTS);
        }
    }

    static void placeForgeTerrace(ServerLevel level) {
        // Prepare the known rock bedding for the carved face. Lower only complete, exposed columns
        // of the old conical crest behind it; a cut, planted or built-on column stays as found.
        for (int z = 9; z <= 13; z++) {
            for (int x = 17; x <= 27; x++) {
                int[] original = column(x, z);
                int top = original[0];
                int skyline = carvingBedLimit(x, z);
                // The earlier generator carried the z=12 peak one row farther forward.
                if (z == 13 && x >= 19 && x <= 25) {
                    trimSummitColumn(level, x, z, 105 - Math.abs(x - 22), skyline);
                }
                if (original[1] == 1) trimSummitColumn(level, x, z, top, skyline);
            }
        }
        // A second remnant of that generator rises in front of the tablet at eye level.
        for (int x = 20; x <= 24; x++) {
            trimSummitColumn(level, x, 16, Math.min(101, 102 - Math.abs(x - 22)), 99);
        }

        // Caldera.tmx: the north bank overhangs the water between the two basalt toes at (18,17) and (26,17).
        // Project the ochre lip from intact rock; its underside remains open above the lava.
        var rock = GingerIslandBlocks.get("ginger_north_cliff_block");
        var slab = GingerIslandBlocks.get("ginger_north_cliff_slab").defaultBlockState();
        for (int x = 16; x <= 28; x++) {
            boolean shoulder = x == 16 || x == 28;
            var ledge = new BlockPos(x, shoulder ? 98 : 99, 17);
            if (!level.getBlockState(ledge.north()).is(rock) || !level.isEmptyBlock(ledge)) continue;
            level.setBlock(ledge, shoulder ? slab : rock.defaultBlockState(), Block.UPDATE_CLIENTS);
            if (x == 18 || x == 19 || x == 25 || x == 26) {
                var under = ledge.below();
                if (level.getBlockState(under.north()).is(rock) && level.isEmptyBlock(under)) {
                    level.setBlock(under, rock.defaultBlockState().setValue(GingerIslandSurfaceBlock.VARIANT, 1), Block.UPDATE_CLIENTS);
                }
                if (level.isEmptyBlock(ledge.south())) level.setBlock(ledge.south(), slab, Block.UPDATE_CLIENTS);
            }
        }
    }

    private static void trimSummitColumn(ServerLevel level, int x, int z, int originalTop, int limit) {
        if (originalTop <= limit || level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) != originalTop + 1) return;
        var rockColumn = new int[]{originalTop, 1};
        for (int y = limit; y <= originalTop; y++) {
            var pos = new BlockPos(x, y, z);
            if (level.getBlockState(pos) != material(x, y, z, rockColumn) || level.getBlockEntity(pos) != null) return;
        }
        for (int y = originalTop; y > limit; y--) level.removeBlock(new BlockPos(x, y, z), false);
    }

    private static void bankLedge(ServerLevel level, int left, int z, int... heights) {
        var ground = GingerIslandBlocks.get("ginger_north_cliff_block");
        for (int i = 0; i < heights.length; i++) {
            int x = left + i, top = heights[i];
            int[] natural = column(x, z);
            int base = natural[0];
            if (natural[1] != 1 || level.getBlockState(new BlockPos(x, base, z)) != material(x, base, z, natural)) continue;
            // Only extend an intact, exposed rock surface. Preserve edits and the carving's occupied cells.
            while (base < top && level.getBlockState(new BlockPos(x, base + 1, z)).is(ground)) base++;
            boolean clear = true;
            for (int y = base + 1; y <= top; y++) {
                if (!level.isEmptyBlock(new BlockPos(x, y, z))) { clear = false; break; }
            }
            if (!clear) continue;
            for (int y = base + 1; y <= top; y++) {
                level.setBlock(new BlockPos(x, y, z), ground.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static void rimPalm(ServerLevel level, int x, int z, int species, BlockPos root, Direction outward) {
        var former = new HashMap<Long,BlockState>();
        palm(former, x, column(x, z)[0] + 1, z, species);
        for (var cell : former.entrySet()) {
            var pos = BlockPos.of(cell.getKey());
            var state = level.getBlockState(pos);
            if (state.hasProperty(LeavesBlock.DISTANCE)) {
                state = state.setValue(LeavesBlock.DISTANCE, 7);
            }
            if (state != cell.getValue() || level.getBlockEntity(pos) != null) return;
        }
        var tree = (CliffPalmBlock) GingerIslandBlocks.get("ginger_south_palm_cliff");
        var facing = CliffPalmBlock.facingForWall(outward);
        var main = tree.defaultBlockState().setValue(MapDecorStaticBlock.FACING, facing);
        if (!tree.canSurvive(main, level, root) || former.containsKey(root.relative(outward.getOpposite()).asLong())) return;
        for (var pos : tree.placementPositions(root, facing)) {
            if (!level.getWorldBorder().isWithinBounds(pos) || level.isOutsideBuildHeight(pos)) return;
            if (!level.isEmptyBlock(pos) && !former.containsKey(pos.asLong())) return;
            if (!material(pos.getX(), pos.getY(), pos.getZ(), column(pos.getX(), pos.getZ())).isAir()) return;
        }
        var previousRoot = level.getBlockState(root);
        former.replaceAll((key, ignored) -> level.getBlockState(BlockPos.of(key)));
        // Restore any solid ground the old bent trunk displaced on its uphill side.
        for (var key : former.keySet()) {
            var pos = BlockPos.of(key);
            level.setBlock(pos, material(pos.getX(), pos.getY(), pos.getZ(), column(pos.getX(), pos.getZ())),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        if (!level.setBlock(root, main, flags) || !tree.placeExtensions(level, root, main)) {
            MapDecorStaticBlock.runWithDropsSuppressed(() -> level.setBlock(root, previousRoot, flags));
            former.forEach((key, state) -> level.setBlock(BlockPos.of(key), state, flags));
        }
    }

    static void restoreSoutheastShore(net.minecraft.server.level.ServerLevel level) {
        var old = new BlockPos(36, 93, 33);
        var fresh = new BlockPos(37, 97, 35);
        var plant = (MapDecorStaticBlock) GingerIslandBlocks.get("ginger_island_yellowgreen_leaf_clump");
        var state = plant.defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.EAST);
        var extension = state.setValue(MapDecorStaticBlock.PART, MapDecorStaticBlock.Part.EXTENSION);
        var footprint = plant.placementPositions(old, Direction.EAST);
        for (var pos : footprint) {
            if (level.getBlockState(pos) != (pos.equals(old) ? state : extension)
                    || level.getBlockEntity(pos) != null) return;
        }
        // The old clump overwrote both liquid and the bank below ground level.
        MapDecorStaticBlock.runWithDropsSuppressed(() -> level.removeBlock(old, false));
        for (var pos : footprint) {
            level.setBlockAndUpdate(pos, material(pos.getX(), pos.getY(), pos.getZ(), column(pos.getX(), pos.getZ())));
        }
        for (var pos : plant.placementPositions(fresh, Direction.EAST)) {
            if (!level.isEmptyBlock(pos) || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) return;
        }
        level.setBlockAndUpdate(fresh, state);
        plant.placeExtensions(level, fresh, state);
    }

    private static boolean alongLava(int x, int z) {
        return column(x - 1, z)[1] == 2 || column(x + 1, z)[1] == 2
                || column(x, z - 1)[1] == 2 || column(x, z + 1)[1] == 2;
    }

    private static BlockState material(int x,int y,int z,int[] column) {
        return material(x,y,z,column,false);
    }
    private static BlockState material(int x,int y,int z,int[] column,boolean highBasin) {
        int ground=column[0],kind=column[1];
        if(y>ground) {
            if(kind==2 && y<=LAVA) return Blocks.LAVA.defaultBlockState();
            if(y<=SEA_LEVEL) return Blocks.WATER.defaultBlockState();
            return Blocks.AIR.defaultBlockState();
        }
        if(y<Math.min(ground-5, LAVA-4)) return Blocks.BASALT.defaultBlockState();
        if(kind==4) return ModBlocks.SAND.get().defaultBlockState();
        if(kind==3 && y==ground) return ModBlocks.GRASS_BLOCK.get().defaultBlockState();
        if (highBasin && (kind==5 || kind==6)) {
            // The ochre cap wraps over the rim. The rough red foot and a thin
            // dark seam remain visible on the lake side, above the waterline.
            int seam = 96 + (int)Math.round(Math.sin(x * .17 + z * .11));
            if (y < ground && y <= seam + 1) {
                if (kind==6 && y==seam && ground>=seam+3) {
                    return GingerIslandBlocks.get("ginger_volcano_wall").defaultBlockState();
                }
                return GingerIslandBlocks.get("ginger_caldera_floor").defaultBlockState();
            }
            kind=1;
        }
        if (kind==1 && y<=94 && ground>y) {
            return GingerIslandBlocks.get("ginger_volcano_wall").defaultBlockState();
        }
        if (kind==1 || (kind==3 && y<ground)) {
            // Dark ochre bedrock on the two shoulders and the projecting front of the northern escarpment.
            int bedding = Math.floorMod(x/4 + z/5 + y/3, 7);
            return GingerIslandBlocks.get("ginger_north_cliff_block").defaultBlockState()
                    .setValue(GingerIslandSurfaceBlock.VARIANT,bedding<3?2:bedding==4?1:0);
        }
        if (kind == 0 && (y == ground || y == LAVA && ground == LAVA + 1 && (highBasin || alongLava(x,z)))) {
            int hash=Math.floorMod(31*x+13*z+Math.floorDiv(x,3)*7,17);
            return GingerIslandBlocks.get("ginger_caldera_floor").defaultBlockState()
                    .setValue(GingerIslandSurfaceBlock.VARIANT,hash<13?0:hash<16?1:2);
        }
        return GingerIslandBlocks.get("ginger_caldera_wall").defaultBlockState();
    }

    static boolean inFoothills(ChunkPos cp) {
        return Surface.FLANK_CHUNKS.contains(cp.toLong());
    }

    /** Bring forward a single intact column of an earlier generated mountain.
     * Test the entire vertical change first; excavations, structures and containers win. */
    static void restoreFoothillColumn(net.minecraft.server.level.ServerLevel level,
            net.minecraft.world.level.chunk.LevelChunk chunk, int x, int z) {
        int cell = Surface.FLANKS.at(x, z);
        if (cell == 0) return;
        int[] before = originalColumn(x, z), after = FOOTHILL_COLUMNS[cell];
        var pos = new BlockPos.MutableBlockPos();
        int surface = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
        if (surface != Math.max(SEA_LEVEL, before[0])) return;
        // Write the new cap and outer strata, preserving deeper player tunnels.
        int bottom = before[0];
        for (int y = bottom; y <= Math.max(SEA_LEVEL, after[0]); y++) {
            pos.set(x, y, z);
            if (chunk.getBlockState(pos) != material(x, y, z, before) || chunk.getBlockEntity(pos) != null) return;
        }
        for (int y = bottom; y <= after[0]; y++) {
            pos.set(x, y, z);
            var block = material(x, y, z, after);
            if (chunk.getBlockState(pos) != block) {
                level.setBlock(pos, block, net.minecraft.world.level.block.Block.UPDATE_CLIENTS
                        | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE);
            }
        }
    }

    @Override public CompletableFuture<ChunkAccess> fillFromNoise(java.util.concurrent.Executor executor, Blender blender,RandomState random,StructureManager structures,ChunkAccess chunk) {
        return fillAt(chunk, BlockPos.ZERO);
    }

    public CompletableFuture<ChunkAccess> fillAt(ChunkAccess chunk, BlockPos offset) {
        var cursor=new BlockPos.MutableBlockPos();
        var ocean=chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        var surface=chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        int min=chunk.getMinBuildHeight();
        for(int dx=0;dx<16;dx++) for(int dz=0;dz<16;dz++) {
            int x=chunk.getPos().getMinBlockX()+dx-offset.getX(),z=chunk.getPos().getMinBlockZ()+dz-offset.getZ();
            int[] col=terrainColumn(x,z);
            for(int y=min;y<=Math.max(SEA_LEVEL,col[1]==2?LAVA:col[0]);y++) {
                var state=y==min?Blocks.BEDROCK.defaultBlockState():material(x,y,z,col,highBasin);
                chunk.setBlockState(cursor.set(x+offset.getX(),y,z+offset.getZ()),state,false);
                ocean.update(dx,y,dz,state);surface.update(dx,y,dz,state);
            }
        }
        for(var e:(highBasin ? BasinStructures.FEATURES : Surface.FEATURES).getOrDefault(new ChunkPos(chunk.getPos().getWorldPosition().subtract(offset)),List.of())) {
            var pos=e.position().offset(offset);
            chunk.setBlockState(pos,e.state(),false);
            if (e.state().getBlock() instanceof net.minecraft.world.level.block.EntityBlock block) {
                var entity = block.newBlockEntity(pos,e.state());
                if (entity != null) chunk.setBlockEntity(entity);
            }
            ocean.update(pos.getX()&15,pos.getY(),pos.getZ()&15,e.state());
            surface.update(pos.getX()&15,pos.getY(),pos.getZ()&15,e.state());
        }
        return CompletableFuture.completedFuture(chunk);
    }
    @Override public int getBaseHeight(int x,int z,Heightmap.Types type,LevelHeightAccessor level,RandomState random) {
        int[] col=terrainColumn(x,z);
        return type==Heightmap.Types.OCEAN_FLOOR || type==Heightmap.Types.OCEAN_FLOOR_WG
                ? col[0]+1 : Math.max(SEA_LEVEL,col[1]==2?LAVA:col[0])+1;
    }
    @Override public NoiseColumn getBaseColumn(int x,int z,LevelHeightAccessor level,RandomState random) {
        int[] col=terrainColumn(x,z);int min=level.getMinBuildHeight();
        var states=new BlockState[Math.max(SEA_LEVEL,col[1]==2?LAVA:col[0])-min+1];
        for(int i=0;i<states.length;i++) states[i]=i==0?Blocks.BEDROCK.defaultBlockState():material(x,min+i,z,col,highBasin);
        return new NoiseColumn(min,states);
    }
    @Override public int getSeaLevel() { return SEA_LEVEL; }
}
