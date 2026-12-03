package com.stardew.craft.gingerisland;

import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.io.IOException;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** VolcanoDungeon.GenerateEntities, chooseStoneTypeIndexOnly and tryToAddOreClumps.
 * Projects the day's minerals, forage and breakable canisters into the template used for reversible installation. */
final class VolcanoMinerals {
    record Roll(long seed, int floor, int day, double dailyLuck, double luckMultiplier, boolean dailyCanisters, boolean dailyDirt, boolean caveFungi, boolean planMonsters, boolean musk, boolean orderedPopulation) {
        static Roll forRoom(ServerLevel destination, BlockPos origin, ServerPlayer visitor, int floor, int day, VolcanoLayouts.Plan plan) {
            int layout = plan.index();
            if (layout == 0 || layout == 31) return null;
            var level = visitor.serverLevel();
            var players = VolcanoPassages.onlineFarmers(destination, origin);
            double daily = players.stream().mapToDouble(PlayerStardewDataAPI::getDailyLuck).average().orElse(0);
            double luck = players.stream().mapToDouble(PlayerStardewDataAPI::getLuckLevel).average().orElse(0);
            int approach = VolcanoPassages.floorAt(level, visitor.blockPosition());
            double localDaily = players.stream().filter(p -> p.serverLevel() == level
                    && VolcanoPassages.floorAt(level,p.blockPosition()) == approach)
                    .mapToDouble(PlayerStardewDataAPI::getDailyLuck).average().orElse(0);
            return new Roll(IslandInstanceSlots.generationSeed(destination,origin), floor, day, localDaily, 1f + .035f * (float)luck + (float)daily / 2f, true, true, true, true,
                    players.stream().anyMatch(p -> p.hasEffect(com.stardew.craft.effect.ModMobEffects.MONSTER_MUSK.get())), true);
        }

        void save(CompoundTag entry, String key) {
            var data = new CompoundTag();
            data.putLong("Seed",seed);
            data.putInt("Floor",floor);
            data.putInt("Day",day);
            data.putDouble("DailyLuck",dailyLuck);
            data.putDouble("Multiplier",luckMultiplier);
            data.putBoolean("DailyCanisters",dailyCanisters);
            data.putBoolean("DailyDirt",dailyDirt);
            data.putBoolean("CaveFungi",caveFungi);
            data.putBoolean("PlanMonsters", planMonsters);
            data.putBoolean("Musk", musk);
            data.putBoolean("OrderedPopulation", orderedPopulation);
            entry.put(key,data);
        }

        static Roll load(CompoundTag entry, String key) {
            if (!entry.contains(key,Tag.TAG_COMPOUND)) return null;
            var data = entry.getCompound(key);
            return new Roll(data.getLong("Seed"),data.getInt("Floor"),data.getInt("Day"),
                    data.getDouble("DailyLuck"),data.getDouble("Multiplier"),data.getBoolean("DailyCanisters"),data.getBoolean("DailyDirt"),data.getBoolean("CaveFungi"), data.getBoolean("PlanMonsters"), data.getBoolean("Musk"), data.getBoolean("OrderedPopulation"));
        }
    }

    private static final int WIDTH = 64;
    private static final int AREA = WIDTH * WIDTH;
    private static final int[] NEIGHBORS = {1,-1,WIDTH,-WIDTH};
    private static final int COAL = -1, COAL_ALT = -2;
    private static final byte[] GROUND = loadGround();

    private static byte[] loadGround() {
        try (var in = Objects.requireNonNull(VolcanoMinerals.class.getResourceAsStream(
                "/data/stardewcraft/ginger_island/volcano_mineral_ground.bin"))) {
            var mask = in.readAllBytes();
            if (mask.length != 58 * AREA / 8) throw new IOException("Invalid volcano ground mask length");
            return mask;
        } catch (IOException e) {
            throw new IllegalStateException("Reading volcano mineral ground",e);
        }
    }

    private final int[] nodes = new int[AREA];
    private final CompoundTag[] cells = new CompoundTag[AREA];
    private final BitSet objects = new BitSet(AREA);
    private final Roll roll;
    private final StardewDeterministicRandom random;
    private final double levelFactor;
    private final StardewDeterministicRandom worldRandom;

    VolcanoMinerals(VolcanoLayouts.Plan plan, Roll roll) {
        this(plan, roll, StardewDeterministicRandom.create(roll.seed,roll.floor,roll.day,843,1));
    }

    VolcanoMinerals(VolcanoLayouts.Plan plan, Roll roll, StardewDeterministicRandom worldRandom) {
        this.worldRandom = worldRandom;
        this.roll = roll;
        random = roll.orderedPopulation ? VolcanoDailyPieces.beforeEntities(plan.name())
                : StardewDeterministicRandom.create(roll.seed,roll.floor,roll.day,plan.index(),843);
        levelFactor = roll.orderedPopulation ? (double)(1f + roll.floor / 7f) * (double).8f : (1 + roll.floor / 7.0) * .8;
    }

    static void populate(CompoundTag root, VolcanoLayouts.Plan plan, Roll roll) {
        if (roll == null) return; // Older saves retain their original template until the next renewal.
        var field = new VolcanoMinerals(plan,roll);
        var palette = root.getList("palette",Tag.TAG_COMPOUND);
        boolean mushroom = plan.index() >= 32 && plan.index() <= 34;
        boolean minerals = !mushroom && (plan.index() < 35 || plan.index() > 37);
        field.findSites(root,plan,palette,minerals,mushroom);
        if (roll.orderedPopulation) {
            field.write(palette);
            return;
        }
        if (mushroom) {
            // GenerateEntities raises the item roll from .001 to .035 and suppresses stones.
            for (int site = 0; site < AREA; site++) {
                if (field.cells[site] != null && field.random.nextDouble() < .035) field.nodes[site] = 851;
            }
        } else if (minerals) {
            field.scatter();
        }
        if (mushroom || minerals) field.write(palette);
    }

    private void findSites(CompoundTag root, VolcanoLayouts.Plan plan, ListTag palette, boolean minerals, boolean mushroom) {
        var names = new String[palette.size()];
        for (int i = 0; i < names.length; i++) names[i] = palette.getCompound(i).getString("Name");
        int air = Arrays.asList(names).indexOf("minecraft:air");
        if (air < 0) throw new IllegalStateException("Missing volcano air palette");
        var ground = new boolean[AREA];
        var surface = new CompoundTag[AREA];
        var deck = new BitSet(AREA);
        var lava = new BitSet(AREA);
        var upperAir = new CompoundTag[AREA];
        for (var tag : root.getList("blocks",Tag.TAG_COMPOUND)) {
            var cell = (CompoundTag) tag;
            var pos = cell.getList("pos",Tag.TAG_INT);
            int x = pos.getInt(0), z = pos.getInt(2), site = x + WIDTH * z;
            String name = names[cell.getInt("state")];
            if (pos.getInt(1) == 4) {
                if (name.equals("stardewcraft:ginger_volcano_bridge_deck")) deck.set(site);
                if (name.equals("minecraft:lava")) lava.set(site);
                ground[site] = name.equals("stardewcraft:ginger_volcano_floor");
                if (ground[site] || name.equals("stardewcraft:mine_lava_soil")) surface[site] = cell;
            } else if (pos.getInt(1) == 5) {
                if ((minerals && name.startsWith("stardewcraft:mine_stone_"))
                        || (mushroom && name.equals("stardewcraft:forage_magma_cap"))) cell.putInt("state",air);
                if (cell.getInt("state") == air) cells[site] = cell;
                else if (name.equals("stardewcraft:volcano_treasure") || name.equals("stardewcraft:ginger_volcano_canister_174"))
                    objects.set(site);
            } else if (pos.getInt(1) == 6 && cell.getInt("state") == air) {
                upperAir[site] = cell;
            }
        }
        if (roll.dailyDirt) shapeDirt(plan,surface,ground,palette);
        populateMarkedObjects(plan,upperAir,palette);
        if (roll.orderedPopulation) {
            populateInSourceOrder(root, plan, palette, surface, upperAir, deck, lava, minerals, mushroom);
            return;
        }
        var spawnCells = roll.planMonsters ? cells.clone() : null;
        for (int site = 0; site < AREA; site++) {
            int x = site % WIDTH, z = site / WIDTH;
            if (!ground[site] || (!plain(plan,site) && !plan.canisterGround().get(site)) || x == 0 || x == 63 || z == 0 || z == 63
                    || nearStair(x,z,plan.start(),2) || nearStair(x,z,plan.end(),2)) cells[site] = null;
        }
        // Old and interrupted installations must reconstruct their exact previous
        // template when checking which blocks the dungeon owns on renewal.
        if (mushroom ? roll.caveFungi : roll.dailyCanisters) {
            var features = rollEdgeObjects(plan,mushroom, site -> cells[site] != null && upperAir[site] != null);
            for (var feature : features) installFeature(feature,upperAir,palette);
        }
        if (spawnCells != null) {
            var births = new java.util.ArrayList<Integer>();
            double chance = .0008 + random.nextInt(70) / 10000.0;
            if (mushroom) chance = .025;
            else if (plan.index() >= 35 && plan.index() <= 37) chance *= 2;
            if (roll.musk) chance *= 2;
            for (int x = 0; x < WIDTH; x++) for (int z = 0; z < WIDTH; z++) {
                int site = x + z * WIDTH;
                if (surface[site] == null || spawnCells[site] == null || upperAir[site] == null
                        || spawnCells[site].getInt("state") != air || upperAir[site].getInt("state") != air) continue;
                boolean soil = !ground[site];
                VolcanoEncounters.Birth species;
                if (soil && plain(plan, site) && !nearStair(x,z,plan.start(),2) && !nearStair(x,z,plan.end(),2)
                        && random.nextDouble() < .015) species = VolcanoEncounters.Birth.DUGGY;
                else {
                    if (nearStair(x,z,plan.start(),5) || nearStair(x,z,plan.end(),5) || random.nextDouble() >= chance) continue;
                    if (soil && mushroom) continue;
                    species = soil ? VolcanoEncounters.Birth.DUGGY : mushroom ? VolcanoEncounters.Birth.CAP
                            : roll.floor > 5 && random.nextDouble() < .5 ? VolcanoEncounters.Birth.SPARKER : VolcanoEncounters.Birth.SPRITE;
                }
                births.add(species.encode(site));
                cells[site] = null;
            }
            root.putIntArray("VolcanoPopulation", births);
        }
        for (int site = 0; site < AREA; site++) {
            int x = site % WIDTH, z = site / WIDTH;
            if (!plain(plan,site) || nearStair(x,z,plan.start(),5) || nearStair(x,z,plan.end(),5))
                cells[site] = null;
        }
    }

    /** GenerateDirtTiles supplies the first Duggies. GenerateEntities then visits each column,
     * resolving the monster and object branches together before moving to the next cell. */
    private void populateInSourceOrder(CompoundTag root, VolcanoLayouts.Plan plan, ListTag palette,
            CompoundTag[] surface, CompoundTag[] upperAir, BitSet deck, BitSet lava, boolean minerals, boolean mushroom) {
        var population = generate(plan, minerals, mushroom);
        var terrain = VolcanoDailyPieces.entityTerrain(plan.name());
        var dry = new BitSet(AREA);
        var headroom = new BitSet(AREA);
        var pools = new BitSet(AREA);
        var reserved = new BitSet(AREA);
        for (int site=0; site<AREA; site++) {
            if (cells[site] != null && (surface[site] != null || deck.get(site))) dry.set(site);
            if (upperAir[site] != null) headroom.set(site);
            if (cells[site] != null && headroom.get(site) && surroundedByLava(lava,site)) pools.set(site);
            if (nodes[site] != 0) reserved.set(site);
        }
        for (var birth : population.births()) reserved.set(birth % AREA);
        for (var feature : population.features()) reserved.set(feature.site());
        var standing = (BitSet)dry.clone();
        standing.and(headroom);
        for (var feature : population.features()) {
            int target = fit(feature.site(),standing,reserved, i -> terrain.mineObject(i,false));
            if (target >= 0) {
                installFeature(new Feature(target,feature.variant(),feature.facing(),feature.fungus()),upperAir,palette);
                dry.clear(target);
                standing.clear(target);
            }
        }

        // A three-dimensional rib can project into a neighboring passable source tile.
        // Reserve all original placements first, then use the nearest clear tile for an obstructed one.
        for (int i=0; i<AREA; i++) {
            if (nodes[i] == 0 || dry.get(i)) continue;
            int target = fit(i,dry,reserved, site -> terrain.mineObject(site,true));
            if (target >= 0) nodes[target] = nodes[i];
            nodes[i] = 0;
        }
        for (int i=0; i<AREA; i++) if (nodes[i] != 0) standing.clear(i);
        var applied = new java.util.ArrayList<Integer>();
        for (int birth : population.births()) {
            int site = birth % AREA;
            var species = VolcanoEncounters.Birth.values()[birth / AREA];
            boolean lurk = species == VolcanoEncounters.Birth.LURK;
            int target = fit(site,lurk ? pools : standing,reserved,
                    i -> lurk || (species == VolcanoEncounters.Birth.DUGGY ? terrain.duggySoil(i) : terrain.item(i)));
            if (target >= 0) {
                applied.add(species.encode(target));
                (lurk ? pools : standing).clear(target);
            }
        }
        root.putBoolean("VolcanoSourceMarks", true);
        root.putIntArray("VolcanoPopulation", applied);
    }

    private static boolean surroundedByLava(BitSet lava,int site) {
        int x = site % WIDTH, z = site / WIDTH;
        if (x==0 || x==WIDTH-1 || z==0 || z==WIDTH-1) return false;
        for (int dx=-1; dx<=1; dx++) for (int dz=-1; dz<=1; dz++)
            if (!lava.get(site + dx + dz*WIDTH)) return false;
        return true;
    }

    private static int fit(int site, BitSet physical, BitSet reserved, java.util.function.IntPredicate suitable) {
        if (physical.get(site)) return site;
        int best = -1, bestDistance = 26;
        int x = site % WIDTH, z = site / WIDTH;
        for (int dz=-5; dz<=5; dz++) for (int dx=-5; dx<=5; dx++) {
            int distance = dx*dx + dz*dz;
            int nx = x+dx, nz = z+dz;
            if (distance >= bestDistance || nx<0 || nx>=WIDTH || nz<0 || nz>=WIDTH) continue;
            int candidate = nx + WIDTH*nz;
            if (physical.get(candidate) && !reserved.get(candidate) && suitable.test(candidate)) {
                best = candidate;
                bestDistance = distance;
            }
        }
        if (best >= 0) reserved.set(best);
        return best;
    }

    record Feature(int site, int variant, int facing, boolean fungus) {}
    record Population(int[] nodes, java.util.List<Feature> features, java.util.List<Integer> births) {}

    Population generate(VolcanoLayouts.Plan plan, boolean minerals, boolean mushroom) {
        var terrain = VolcanoDailyPieces.entityTerrain(plan.name());
        var occupants = new BitSet(AREA);
        var births = new java.util.ArrayList<Integer>();
        objects.clear();
        for (var chest : VolcanoDailyPieces.chests(plan.name())) objects.set(site(chest));
        for (var tooth : plan.looseTeeth()) objects.set(site(tooth));
        for (var can : plan.markedCanisters()) objects.set(site(can));
        occupants.or(objects);
        for (int site : VolcanoDailyPieces.burrows(plan.name())) {
            births.add(VolcanoEncounters.Birth.DUGGY.encode(site));
        }

        double stoneChance = (11 + random.nextInt(7)) / 150.0;
        double monsterChance = .0008 + random.nextInt(70) / 10000.0;
        if (mushroom) monsterChance = .025;
        else if (!minerals) monsterChance *= 2;
        if (roll.musk) monsterChance *= 2;
        var features = rollEdgeObjects(plan,mushroom, site -> !occupants.get(site) && terrain.mineObject(site,false));
        var plants = new BitSet(AREA);
        for (var feature : features) {
            if (mushroom) {
                // CosmeticPlant.loadSprite, flipped, then OnAddedToLocation loads the sprite again.
                consumeWorldDraws(5);
                plants.set(feature.site());
            } else {
                consumeWorldDraws(1); // BreakableContainer.GetBarrelForVolcanoDungeon
                occupants.set(feature.site());
                objects.set(feature.site());
            }
        }
        for (int x = 0; x < WIDTH; x++) for (int z = 0; z < WIDTH; z++) {
            int site = x + WIDTH*z;
            if (nearStair(x,z,plan.start(),5) || nearStair(x,z,plan.end(),5) || occupants.get(site)) continue;
            if (terrain.item(site) && random.nextDouble() < monsterChance) {
                boolean soil = terrain.duggySoil(site);
                if (soil && mushroom) continue;
                var species = soil ? VolcanoEncounters.Birth.DUGGY : mushroom ? VolcanoEncounters.Birth.CAP
                        : roll.floor > 5 && random.nextDouble() < .5 ? VolcanoEncounters.Birth.SPARKER
                        : VolcanoEncounters.Birth.SPRITE;
                births.add(species.encode(site));
                if (!soil) occupants.set(site); // A submerged Duggy is invisible to the tile collision query.
                // Data/Monsters base drops and constructor draws of Duggy, RockCrab, or Bat.
                consumeWorldDraws(soil ? 5 : mushroom ? 4 : 10);
            } else if (!plants.get(site) && terrain.mineObject(site,true)) {
                placeStoneOrForage(site, minerals ? stoneChance : 0, mushroom ? .035 : minerals ? .001 : 0);
                if (nodes[site] != 0) occupants.set(site);
            }
        }
        if (minerals) scatterClumps(terrain, occupants);
        selectMarked(plan, terrain, occupants, births);
        return new Population(nodes,features,births);
    }

    private void consumeWorldDraws(int count) {
        for (int i=0; i<count; i++) worldRandom.nextInt();
    }

    private static int site(BlockPos pos) { return pos.getX()+WIDTH*pos.getZ(); }

    private void selectMarked(VolcanoLayouts.Plan plan, VolcanoEntityTerrain terrain, BitSet occupants,
            java.util.List<Integer> births) {
        var points = new java.util.ArrayList<>(plan.cyan());
        points.sort(java.util.Comparator.<BlockPos>comparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ));
        for (int pick=0; pick<7 && !points.isEmpty(); pick++) {
            var point = points.remove(random.nextInt(points.size()));
            int site = site(point);
            if (!terrain.item(site) || occupants.get(site)) continue;
            VolcanoEncounters.Birth species = null;
            if (random.nextDouble() <= .25) {
                for (int trial=0; trial<20; trial++) {
                    int x = point.getX()+random.nextInt(21)-10, z = point.getZ()+random.nextInt(21)-10;
                    if (x<=0 || x>=WIDTH-1 || z<=0 || z>=WIDTH-1) continue;
                    boolean pool = true;
                    for (int dx=-1; dx<=1; dx++) for (int dz=-1; dz<=1; dz++)
                        pool &= terrain.lava(x+dx+WIDTH*(z+dz));
                    if (pool) {
                        site = x+WIDTH*z;
                        species = VolcanoEncounters.Birth.LURK;
                        break;
                    }
                }
            }
            if (species == null) species = random.nextDouble() <= (double).2f
                    ? VolcanoEncounters.Birth.HEAD : VolcanoEncounters.Birth.TIGER;
            occupants.set(site);
            births.add(species.encode(site));
        }
    }

    static boolean plain(VolcanoLayouts.Plan plan, int site) {
        int layout = plan.index();
        if (VolcanoDailyPieces.mirrored(plan.name())) site ^= 63;
        return (GROUND[(layout*AREA+site)/8] & (1 << (site%8))) != 0;
    }

    private void shapeDirt(VolcanoLayouts.Plan plan, CompoundTag[] surface, boolean[] ground, ListTag palette) {
        if (roll.orderedPopulation) {
            var terrain = VolcanoDailyPieces.entityTerrain(plan.name());
            var soil = surfaceState("mine_lava_soil");
            var stone = surfaceState("ginger_volcano_floor");
            for (int i = 0; i < AREA; i++) {
                if (surface[i] == null) continue;
                boolean rock = !terrain.duggySoil(i);
                if (ground[i] != rock) setMaterial(surface[i],palette,rock ? stone : soil);
                ground[i] = rock;
            }
            return;
        }
        var white = new BitSet(AREA);
        var clear = new BitSet(AREA);
        for (int site = 0; site < AREA; site++) {
            if (!plain(plan,site)) continue;
            white.set(site);
            int x = site % WIDTH, z = site / WIDTH;
            if (surface[site] != null && cells[site] != null && !nearStair(x,z,plan.start(),2)
                    && !nearStair(x,z,plan.end(),2)) clear.set(site);
        }
        var dirt = VolcanoDirt.generate(white,clear,
                StardewDeterministicRandom.create(roll.seed,roll.floor,roll.day,plan.index(),25));
        var soil = surfaceState("mine_lava_soil");
        var stone = surfaceState("ginger_volcano_floor");
        for (int site = clear.nextSetBit(0); site >= 0; site = clear.nextSetBit(site+1)) {
            boolean rock = !dirt.get(site);
            if (rock != ground[site]) setMaterial(surface[site],palette,rock ? stone : soil);
            ground[site] = rock;
        }
    }

    private static CompoundTag surfaceState(String block) {
        var state = new CompoundTag();
        state.putString("Name","stardewcraft:"+block);
        var properties = new CompoundTag();
        properties.putString("variant","0");
        state.put("Properties",properties);
        return state;
    }

    private void populateMarkedObjects(VolcanoLayouts.Plan plan, CompoundTag[] upperAir, ListTag palette) {
        if (plan.looseTeeth().isEmpty() && plan.markedCanisters().isEmpty()) return;
        var rng = StardewDeterministicRandom.create(roll.seed,roll.floor,roll.day,plan.index(),335);
        boolean rolled = !VolcanoDailyPieces.baseName(plan.name()).equals(plan.name());
        for (var pos : plan.looseTeeth()) {
            int site = pos.getX() + WIDTH*pos.getZ();
            if ((rolled || rng.nextDouble() < .5) && cells[site] != null) {
                var tooth = new CompoundTag();
                tooth.putString("Name","stardewcraft:loose_dragon_tooth");
                setMaterial(cells[site],palette,tooth);
                objects.set(site);
                cells[site] = null;
            }
        }
        for (var pos : plan.markedCanisters()) {
            int site = pos.getX() + WIDTH*pos.getZ();
            if ((rolled || rng.nextDouble() < .5) && cells[site] != null && upperAir[site] != null) {
                int variant = rng.nextInt(2);
                objects.set(site);
                setMaterial(cells[site],palette,canister("main",variant));
                setMaterial(upperAir[site],palette,canister("extension",variant));
                cells[site] = null;
            }
        }
    }

    private static boolean nearStair(int x, int z, BlockPos stair, int radius) {
        return Math.abs(x-stair.getX()) <= radius && Math.abs(z-stair.getZ()) <= radius;
    }

    private java.util.List<Feature> rollEdgeObjects(VolcanoLayouts.Plan plan, boolean mushroom,
            java.util.function.IntPredicate eligible) {
        var rng = roll.orderedPopulation ? random
                : StardewDeterministicRandom.create(roll.seed,roll.floor,roll.day,plan.index(),174);
        if (rng.nextDouble() >= .5 && !mushroom) return java.util.List.of();
        int attempts = rng.nextInt(5) + (int)(roll.dailyLuck * 20) + (mushroom ? 50 : 0);
        var appearance = StardewDeterministicRandom.create(roll.seed,roll.floor,roll.day,plan.index(),175);
        var chosen = new BitSet(AREA);
        var features = new java.util.ArrayList<Feature>();
        for (int i = 0; i < attempts; i++) {
            boolean fromNorth = rng.nextDouble() < .33;
            boolean fromWest = !fromNorth && rng.nextDouble() < .5;
            int offset = rng.nextInt(WIDTH);
            for (int step = 1; step < WIDTH; step++) {
                int x = fromNorth ? offset : fromWest ? step : WIDTH-1-step;
                int z = fromNorth ? step : offset;
                int site = x + WIDTH*z;
                if (chosen.get(site) || !eligible.test(site)) continue;
                int variant = mushroom ? rng.nextInt(3) : appearance.nextInt(2);
                features.add(new Feature(site,variant,mushroom ? appearance.nextInt(4) : 0,mushroom));
                chosen.set(site);
                break;
            }
        }
        return features;
    }

    private void installFeature(Feature feature, CompoundTag[] upperAir, ListTag palette) {
        int site = feature.site();
        if (cells[site] == null || upperAir[site] == null) return;
        if (feature.fungus()) {
            var fungus = new CompoundTag();
            fungus.putString("Name","stardewcraft:volcano_cave_fungus");
            var properties = new CompoundTag();
            properties.putString("variant",Integer.toString(feature.variant()));
            properties.putString("facing",net.minecraft.core.Direction.from2DDataValue(feature.facing()).getName());
            fungus.put("Properties",properties);
            setMaterial(cells[site],palette,fungus);
        } else {
            setMaterial(cells[site],palette,canister("main",feature.variant()));
            setMaterial(upperAir[site],palette,canister("extension",feature.variant()));
        }
        cells[site] = null;
    }

    private static CompoundTag canister(String part, int variant) {
        var state = new CompoundTag();
        state.putString("Name","stardewcraft:ginger_volcano_canister_174");
        var properties = new CompoundTag();
        properties.putString("part",part);
        properties.putString("variant",Integer.toString(variant));
        properties.putString("facing","north");
        properties.putString("natural","true");
        properties.putString("damage","0");
        state.put("Properties",properties);
        return state;
    }

    private void scatter() {
        double baseChance = (11 + random.nextInt(7)) / 150.0;
        for (int x = 1; x < WIDTH-1; x++) for (int z = 1; z < WIDTH-1; z++) {
            int site = x + WIDTH*z;
            if (cells[site] == null) continue;
            placeStoneOrForage(site, baseChance, .001);
        }
        scatterClumps(null,null);
    }

    private void placeStoneOrForage(int site, double baseChance, double itemChance) {
        double chance = baseChance;
        if (baseChance > 0) {
            for (int offset : NEIGHBORS) if (validNeighbor(site,offset) && (nodes[site+offset] != 0 || roll.orderedPopulation && objects.get(site+offset))) chance += .1;
        }
        int test = chooseStone(site);
        // createStone rolls its own type after the rarity check.
        if (chance > 0 && (test < 845 || test > 847 || random.nextDouble() < chance)) {
            nodes[site] = chooseStone(site);
            if (roll.orderedPopulation && nodes[site] == COAL && worldRandom.nextDouble() >= .5)
                nodes[site] = COAL_ALT;
        } else if (random.nextDouble() < itemChance) nodes[site] = 851;
        if (roll.orderedPopulation && nodes[site] != 0) worldRandom.nextDouble(); // Object constructor flip
    }

    private void scatterClumps(VolcanoEntityTerrain terrain, BitSet occupants) {
        // getRandomTile and recursiveObjectPlacement use Game1.random independently of the floor RNG.
        var worldRandom = roll.orderedPopulation ? this.worldRandom : random;
        while (random.nextDouble() < .2) {
            if (random.nextDouble() >= .55 + roll.dailyLuck) continue;
            int site = worldRandom.nextInt(WIDTH) + WIDTH*worldRandom.nextInt(WIDTH);
            do {
                boolean place = terrain == null ? cells[site] != null && nodes[site] == 0
                        : terrain.clumpCenter(site) && !occupants.get(site);
                if (place) {
                    int ore = 843 + random.nextInt(2);
                    if (terrain != null) worldRandom.nextDouble(); // prototype Object
                    grow(site,ore,roll.orderedPopulation ? (double).95f : .95,worldRandom,terrain,occupants);
                }
                if (terrain != null) site = worldRandom.nextInt(WIDTH) + WIDTH*worldRandom.nextInt(WIDTH);
                if (random.nextDouble() >= .25 + roll.dailyLuck) break;
                if (terrain == null) site = random.nextInt(WIDTH) + WIDTH*random.nextInt(WIDTH);
            } while (true);
        }
    }

    private void grow(int site, int ore, double growth, StardewDeterministicRandom worldRandom,
            VolcanoEntityTerrain terrain, BitSet occupants) {
        if (terrain == null ? cells[site] == null || nodes[site] != 0
                : !terrain.clumpSpread(site) || occupants.get(site)) return;
        if (worldRandom.nextDouble() >= (roll.orderedPopulation ? 2 * (double).05f : .1)) {
            nodes[site] = ore;
            if (terrain != null) {
                occupants.set(site);
                worldRandom.nextInt(1);
                worldRandom.nextDouble(); // cloned Object
            }
        }
        double next = growth - (roll.orderedPopulation ? (double).3f : .3);
        for (int offset : NEIGHBORS) if (worldRandom.nextDouble() < next && validNeighbor(site,offset))
            grow(site+offset,ore,next,worldRandom,terrain,occupants);
    }

    private static boolean validNeighbor(int site,int offset) {
        int neighbor = site+offset;
        return neighbor>=0 && neighbor<AREA && (Math.abs(offset)==WIDTH || neighbor/WIDTH==site/WIDTH);
    }

    private int chooseStone(int site) {
        int normal = 845 + random.nextInt(3);
        int ore;
        if (vein(site,843,844,.008 * roll.luckMultiplier,.15)) ore = 843 + random.nextInt(2);
        else if (vein(site,765,765,.0025 * roll.luckMultiplier,.1)) ore = 765;
        else if (vein(site,764,764,.01,.2)) ore = 764;
        else if (vein(site,COAL_ALT,COAL,.012,.2)) ore = COAL;
        else if (vein(site,850,850,.015,.25)) ore = 850;
        else if (vein(site,849,849,.018,.25)) ore = 849;
        else ore = normal;
        if (random.nextDouble() < .0005) ore = 819;
        if (random.nextDouble() < .0007) ore = 44;
        if (roll.floor > 2 && random.nextDouble() < .0002) ore = 46;
        return ore;
    }

    private boolean vein(int site, int low, int high, double baseChance, double neighborBonus) {
        double chance = baseChance * levelFactor;
        for (int offset : NEIGHBORS) {
            if (!validNeighbor(site,offset)) continue;
            int ore = nodes[site+offset];
            if (ore >= low && ore <= high) chance += neighborBonus;
        }
        return random.nextDouble() < chance;
    }

    private void write(ListTag palette) {
        String[] facings = {"north","east","south","west"};
        for (int site = 0; site < AREA; site++) {
            int ore = nodes[site];
            if (ore == 0) continue;
            var state = new CompoundTag();
            if (ore == 851) {
                state.putString("Name","stardewcraft:forage_magma_cap");
                setMaterial(cells[site],palette,state);
                continue;
            }
            String id = switch (ore) {
                case COAL -> "volcano_coal_node"+(roll.orderedPopulation ? 0 : random.nextInt(2));
                case COAL_ALT -> "volcano_coal_node1";
                case 764 -> "volcano_gold_node";
                default -> Integer.toString(ore);
            };
            int health = switch (ore) {
                case 843,844 -> 12;
                case 845,846,847 -> 6;
                case 765 -> 16;
                case COAL,COAL_ALT -> 10;
                case 764,819 -> 8;
                default -> 1;
            };
            state.putString("Name","stardewcraft:mine_stone_"+id);
            var properties = new CompoundTag();
            properties.putString("stone_health",Integer.toString(health));
            properties.putString("facing",facings[random.nextInt(4)]);
            state.put("Properties",properties);
            setMaterial(cells[site],palette,state);
        }
    }

    private static void setMaterial(CompoundTag cell, ListTag palette, CompoundTag state) {
        int slot = palette.indexOf(state);
        if (slot < 0) {
            slot = palette.size();
            palette.add(state);
        }
        cell.putInt("state",slot);
    }
}
