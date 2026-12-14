package com.stardew.craft.gingerisland;

import com.google.gson.Gson;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.*;

/** New room names store the orientation and each draw. Old names continue to load the baked room. */
final class VolcanoDailyPieces {
    private record Material(String name, Map<String,String> props, String entity) {}
    private record Branch(int[] door, int[][] buttons, double chance) {}
    private record Piece(int[][] cells, int[][] cyan, int[][] exits, int[][] traps, Branch[] branches,
                         int[][] rolls, int[][] legacyCells) {}
    private record Kind(int cols, int rows, Piece[] pieces) {}
    private record Outline(int[][][] sockets, int[][] cyan, int[][] exits, int[][] traps, int[][] spill) {}
    private record Catalog(Map<Integer,Kind> kinds, Material[] palette, Outline[] rooms) {}
    private record Placement(BlockPos at, Piece piece) {}
    private record Assembly(VolcanoLayouts.Plan plan, List<Placement> parts, Map<BlockPos,Integer> chestSeeds,
                            StardewDeterministicRandom beforeDirt, BitSet dirt, List<Integer> burrows,
                            List<BlockPos> switches, StardewDeterministicRandom beforeEntities, VolcanoEntityTerrain entityTerrain) {}
    private static final String FORMAT = "_daily";
    private static final Catalog DATA = load();
    private static final Map<String,Assembly> CACHE = new LinkedHashMap<>(64,.75f,true);

    private static Catalog load() {
        try (var reader = new InputStreamReader(Objects.requireNonNull(VolcanoDailyPieces.class.getResourceAsStream(
                "/data/stardewcraft/ginger_island/volcano_daily_pieces.json")), StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader,Catalog.class);
        } catch (Exception e) { throw new IllegalStateException("Reading volcano pieces",e); }
    }

    static String draw(VolcanoLayouts.Plan base, long seed, int floor, int day) {
        int generation = StardewDeterministicRandom.createSeedFromDoubles((long) day*(floor+1), floor*5152L, seed/2,0,0);
        var rng = StardewDeterministicRandom.createFromDoubles(generation,0,0,0,0);
        rng.nextInt();
        boolean flip = rng.nextInt(2) == 1;
        return base.name() + FORMAT + "3" + (flip ? "m" : "n") + Integer.toUnsignedString(generation,16);
    }

    static String baseName(String name) {
        int separator = name.indexOf(FORMAT);
        return separator < 0 ? name : name.substring(0,separator);
    }
    static boolean sourceOrder(String name) {
        return name.contains("_daily2") || name.contains("_daily3");
    }

    static boolean mirrored(String name) {
        int i = name.indexOf(FORMAT);
        return i >= 0 && name.charAt(i+FORMAT.length()+1) == 'm';
    }
    static BlockPos orient(BlockPos pos, boolean flip) {
        return flip ? new BlockPos(63-pos.getX(),pos.getY(),pos.getZ()) : pos;
    }
    static VolcanoLayouts.Plan plan(String name) {
        var legacy = VolcanoLayouts.BY_NAME.get(name);
        return legacy == null ? assembly(name).plan : legacy;
    }
    private static synchronized Assembly assembly(String name) {
        var found = CACHE.get(name);
        if (found != null) return found;
        String baseName = baseName(name);
        var base = Objects.requireNonNull(VolcanoLayouts.BY_NAME.get(baseName),name);
        boolean flip = mirrored(name);
        var source = DATA.rooms[base.index()];
        var sockets = source.sockets[flip ? 1 : 0];
        int first = baseName.length()+FORMAT.length()+2;
        int generation = Integer.parseUnsignedInt(name.substring(first),16);
        var rng = StardewDeterministicRandom.createFromDoubles(generation,0,0,0,0);
        rng.nextInt(Integer.MAX_VALUE);
        if ((rng.nextInt(2)==1) != flip) throw new IllegalArgumentException("Invalid volcano orientation "+name);
        // PlaceGroundTile runs on the entire 64x64 outline before ApplySetPieces.
        for (int cell=0;cell<4096;cell++) {
            if (rng.nextDouble() < .30000001192092896) { rng.nextInt(3); rng.nextInt(2); }
        }
        var chestSeeds = new HashMap<BlockPos,Integer>();
        var cyan = new ArrayList<BlockPos>();
        var exits = new ArrayList<BlockPos>();
        var traps = new ArrayList<VolcanoLayouts.Trap>();
        var branches = new ArrayList<VolcanoLayouts.Branch>();
        var teeth = new ArrayList<BlockPos>();
        var cans = new ArrayList<BlockPos>();
        var ground = new BitSet(4096);
        var parts = new ArrayList<Placement>();
        var pieceIds = new ArrayList<int[]>();
        for (var p : source.cyan) cyan.add(orient(site(p),flip));
        for (var p : source.exits) exits.add(orient(site(p),flip));
        for (var p : source.traps) traps.add(new VolcanoLayouts.Trap(orient(site(p),flip),Direction.EAST));
        for (int i=0;i<sockets.length;i++) {
            var s = sockets[i];
            var at = new BlockPos(s[0],0,s[1]);
            var kind = DATA.kinds.get(s[2]);
            int col = rng.nextInt(kind.cols);
            int row = rng.nextInt(kind.rows);
            var piece = kind.pieces[row*kind.cols+col];
            pieceIds.add(new int[]{s[0],s[1],s[2],col,row});
            parts.add(new Placement(at,piece));
            for (var p : piece.cyan) cyan.add(at.offset(site(p)));
            for (var p : piece.exits) exits.add(at.offset(site(p)));
            for (var p : piece.traps) traps.add(new VolcanoLayouts.Trap(at.offset(site(p)),Direction.from2DDataValue((p[2]+2)%4)));
            for (var marker : piece.rolls) {
                var pos = at.offset(site(marker));
                switch (marker[2]) {
                    case 332 -> chestSeeds.put(pos, sourceOrder(name) ? rng.nextInt() : rng.nextInt(Integer.MAX_VALUE));
                    case 334 -> { if (rng.nextDouble()<.5) cans.add(pos); }
                    case 335 -> { if (rng.nextDouble()<.5) teeth.add(pos); }
                    default -> {
                        double chance = rng.nextDouble();
                        for (var b : piece.branches) {
                            if (b.door[0]==marker[0] && b.door[1]==marker[1]+1 && chance<b.chance)
                                branches.add(new VolcanoLayouts.Branch(at.offset(site(b.door)),
                                        Arrays.stream(b.buttons).map(p -> at.offset(site(p))).toList(),1));
                        }
                    }
                }
            }
        }
        var start = orient(base.start(), flip);
        var end = orient(base.end(), flip);
        var terrain = new VolcanoEntityTerrain(base.index(), flip, pieceIds, start, end, rng, ground);
        var beforeDirt = rng.copy();
        var plan = new VolcanoLayouts.Plan(base.index(),name,start,end,
                cyan.stream().distinct().toList(),base.switches().stream().map(p -> orient(p,flip)).toList(),
                List.copyOf(exits),List.copyOf(traps),List.copyOf(branches),ground,List.copyOf(teeth),List.copyOf(cans));
        var order = new ArrayList<Integer>();
        var dirt = terrain.generateDirt(sockets, rng, order);
        var burrows = order.stream().filter(dirt::get).filter(site -> rng.nextDouble() < .015).toList();
        var switches = drawGates(plan, rng);
        var gates = new ArrayList<int[]>();
        for (var branch : plan.branches()) {
            if (branch.buttons().stream().anyMatch(switches::contains))
                gates.add(new int[]{branch.door().getX(),branch.door().getZ()-1,1});
        }
        var activeSwitches = new ArrayList<>(switches);
        if (plan.index() == 30) activeSwitches.add(plan.end().above(5).south(3));
        int exitCount = (int)activeSwitches.stream().filter(plan.switchCandidates()::contains).count();
        if (exitCount > 0) gates.add(new int[]{plan.end().getX(),plan.end().getZ(),exitCount});
        terrain.applyDirtAndGates(dirt, gates, activeSwitches);
        found = new Assembly(plan, List.copyOf(parts), Map.copyOf(chestSeeds), beforeDirt, dirt,
                burrows, switches, rng, terrain);
        CACHE.put(name,found);
        if (CACHE.size()>128) CACHE.remove(CACHE.keySet().iterator().next());
        return found;
    }
    static StardewDeterministicRandom beforeDirt(String name) {
        return assembly(name).beforeDirt.copy();
    }

    static BitSet dirt(String name) { return (BitSet)assembly(name).dirt.clone(); }
    static List<Integer> burrows(String name) { return assembly(name).burrows; }
    static List<BlockPos> switches(String name) { return assembly(name).switches; }
    static StardewDeterministicRandom beforeEntities(String name) { return assembly(name).beforeEntities.copy(); }

    static VolcanoEntityTerrain entityTerrain(String name) { return assembly(name).entityTerrain; }
    static Set<BlockPos> chests(String name) { return assembly(name).chestSeeds.keySet(); }

    private static List<BlockPos> drawGates(VolcanoLayouts.Plan plan, StardewDeterministicRandom random) {
        boolean monsterRoom = plan.index() >= 35 && plan.index() <= 37;
        boolean exitGate = plan.index() == 30 || random.nextDouble() < (monsterRoom ? 1 : .2);
        var switches = new ArrayList<BlockPos>();
        // Source gate groups are inserted in Paths scan order. The end gate is added last.
        for (var branch : plan.branches())
            switches.addAll(drawButtons(branch.buttons(), true, monsterRoom, random));
        if (exitGate && !plan.switchCandidates().isEmpty()) {
            var exit = drawButtons(plan.switchCandidates(), false, monsterRoom, random);
            if (plan.index() != 30) switches.addAll(exit); // The ninth-floor panel owns its fixed plate.
        }
        return List.copyOf(switches);
    }

    private static List<BlockPos> drawButtons(List<BlockPos> candidates, boolean branch, boolean monsterRoom,
            StardewDeterministicRandom random) {
        random.nextInt(1); // ChooseFrom(possibleGatePositions). Each shipped group has one door.
        var gateRandom = StardewDeterministicRandom.createFromDoubles(random.nextInt(),0,0,0,0);
        var points = new ArrayList<>(candidates);
        points.sort(Comparator.<BlockPos>comparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ));
        for (int n = points.size(); n > 1; n--) Collections.swap(points, n-1, gateRandom.nextInt(n));
        int max = branch ? 1 : Math.min(3, points.size());
        int count = 1 + gateRandom.nextInt(Math.max(1,max-1));
        return points.subList(0, monsterRoom ? max : count);
    }

    private static BlockPos site(int[] xz) { return new BlockPos(xz[0],5,xz[1]); }

    private static int state(ListTag palette, String name, Map<String,String> props) {
        var state = new CompoundTag();
        state.putString("Name",name);
        if (!props.isEmpty()) {
            var properties = new CompoundTag();
            props.forEach(properties::putString);
            state.put("Properties",properties);
        }
        int id = palette.indexOf(state);
        if (id>=0) return id;
        palette.add(state);
        return palette.size()-1;
    }

    static void compose(CompoundTag root, String name) {
        String original = baseName(name);
        if (original.equals(name)) return;
        var base = VolcanoLayouts.BY_NAME.get(original);
        var shape = DATA.rooms[base.index()];
        boolean flip = mirrored(name);
        var palette = root.getList("palette",Tag.TAG_COMPOUND);
        var blocks = root.getList("blocks",Tag.TAG_COMPOUND);
        int air = state(palette,"minecraft:air",Map.of());
        int wall = state(palette,"stardewcraft:ginger_volcano_wall",Map.of());
        int floor = state(palette,"stardewcraft:ginger_volcano_floor",Map.of("variant","0"));
        var inside = new BitSet(4096);
        for (var s : shape.sockets[0]) for (int z=s[1];z<s[1]+s[2];z++)
            inside.set(z*64+s[0],z*64+s[0]+s[2]);
        var spill = new HashSet<BlockPos>();
        for (var p : shape.spill) spill.add(new BlockPos(p[0],p[1],p[2]));
        // Mirror the outline first. An authored door and its left control stay a single assembly.
        var mirroredStates = new int[palette.size()];
        for (int i=0;i<mirroredStates.length;i++) {
            var entry = palette.getCompound(i).copy();
            var props = entry.getCompound("Properties");
            var facing = props.getString("facing");
            if (flip && (facing.equals("east") || facing.equals("west"))) {
                props.putString("facing",facing.equals("east") ? "west" : "east");
                int j=palette.indexOf(entry);
                if (j<0) { j=palette.size(); palette.add(entry); }
                mirroredStates[i]=j;
            } else mirroredStates[i]=i;
        }
        var byPos = new CompoundTag[65536];
        for (var raw : blocks) {
            var cell = (CompoundTag)raw;
            var pos = cell.getList("pos",Tag.TAG_INT);
            int x=pos.getInt(0), y=pos.getInt(1), z=pos.getInt(2);
            int material=cell.getInt("state");
            String block=palette.getCompound(material).getString("Name");
            if (inside.get(z*64+x) || spill.contains(new BlockPos(x,y,z))) {
                if (y==3) material=wall;
                if (y==4) material=floor;
                if (y>=5 && !block.equals("stardewcraft:ginger_volcano_wall") && !block.equals("stardewcraft:mine_lamp"))
                    material=air;
                if (material!=cell.getInt("state")) cell.remove("nbt");
            }
            if (flip) {
                int exit=base.end().getX();
                boolean gate=Math.abs(x-exit)<=2 && Math.abs(z-base.end().getZ())<=2;
                x=gate ? 63-exit+(x-exit) : 63-x;
                pos.set(0,IntTag.valueOf(x));
                if (!gate) material=mirroredStates[material];
            }
            cell.putInt("state",material);
            byPos[x+64*(z+64*y)]=cell;
        }
        int[] ids=new int[DATA.palette.length];
        for (int i=0;i<ids.length;i++) ids[i]=state(palette,DATA.palette[i].name,DATA.palette[i].props);
        for (var placement : assembly(name).parts) {
            var piece = placement.piece;
            var cells = piece.legacyCells != null && !name.contains("_daily3") ? piece.legacyCells : piece.cells;
            for (var part : cells) {
                var p=placement.at.offset(part[0],part[1],part[2]);
                if (p.getX()<0 || p.getX()>=64 || p.getZ()<0 || p.getZ()>=64) continue;
                int key=p.getX()+64*(p.getZ()+64*p.getY());
                var cell=byPos[key];
                if (cell==null) {
                    cell=new CompoundTag();
                    var xyz=new ListTag();
                    xyz.add(IntTag.valueOf(p.getX())); xyz.add(IntTag.valueOf(p.getY())); xyz.add(IntTag.valueOf(p.getZ()));
                    cell.put("pos",xyz); blocks.add(cell); byPos[key]=cell;
                }
                cell.putInt("state",ids[part[3]]);
                cell.remove("nbt");
                String entity=DATA.palette[part[3]].entity;
                if (entity!=null) {
                    var tag=new CompoundTag();
                    tag.putString("id",entity);
                    var chestSeed=assembly(name).chestSeeds.get(p);
                    if (chestSeed!=null) tag.putInt("VolcanoChestSeed",chestSeed);
                    cell.put("nbt",tag);
                }
            }
        }
    }
    private VolcanoDailyPieces() {}
}
