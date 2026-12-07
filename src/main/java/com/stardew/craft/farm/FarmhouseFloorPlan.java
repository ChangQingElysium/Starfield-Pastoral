package com.stardew.craft.farm;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.internal.farm.StardewFarmLayoutRegistry;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.BedDecorBlock;
import com.stardew.craft.block.decor.DaylightWindow;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.utility.WallpaperBlock;
import com.stardew.craft.building.runtime.BuildingProtection;
import com.stardew.craft.building.runtime.PrefabDefinitions;
import com.stardew.craft.world.StructureLighting;
import java.io.IOException;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Four furnished layouts in one coordinate system. Cells common to two layouts stay in the world. */
final class FarmhouseFloorPlan {
    private record Cell(BlockState state, CompoundTag data) {}
    private record Edit(BlockPos pos, Cell target) {}
    private static final Cell AIR = new Cell(Blocks.AIR.defaultBlockState(), new CompoundTag());
    private static final List<Map<BlockPos,Cell>> layouts = new ArrayList<>();
    private static final Map<FarmhouseRenovation, Map<BlockPos, Cell>> additions = new EnumMap<>(FarmhouseRenovation.class);
    private static final Map<Integer, Map<BlockPos, Cell>> variants = new LinkedHashMap<>(16, .75f, true);
    private static final List<BlockPos> NURSERY_BEDS = List.of(new BlockPos(34,4,-8), new BlockPos(37,4,-8));
    static final BlockPos CRIB_MAIN = new BlockPos(29,4,-9);
    private static final Map<BlockPos,Cell> legacyCrib = new LinkedHashMap<>();
    private static final Map<BlockPos,Cell> crib = new LinkedHashMap<>();
    private static Map<BlockPos, Cell> southernLanding = Map.of();
    private static final Map<String,Map<BlockPos,Cell>> spouseRooms = new HashMap<>();
    private static ResourceManager source;

    private static boolean read(ServerLevel level) {
        var resources = level.getServer().getResourceManager();
        if (source == resources) return !layouts.isEmpty();
        source = resources;
        layouts.clear();
        variants.clear();
        additions.clear();
        legacyCrib.clear();
        crib.clear();
        try {
            layouts.add(template(level, "level_zero", new BlockPos(6,0,0)));
            var main = template(level, "level_one", BlockPos.ZERO);
            layouts.add(main);
            var family = new LinkedHashMap<>(main);
            family.putAll(template(level, "upper_rooms", new BlockPos(16,0,-10)));
            for (var foot : NURSERY_BEDS) {
                for (var pos : List.of(foot, foot.north())) {
                    var cell = family.get(pos);
                    if (cell == null || !cell.state().is(com.stardew.craft.block.ModBlocks.BED_1.get()))
                        throw new IOException("Missing nursery bed at " + pos);
                    family.put(pos, new Cell(com.stardew.craft.block.ModBlocks.CHILD_BED.get().withPropertiesOf(cell.state()), cell.data()));
                }
            }
            for (var pos : BlockPos.betweenClosed(CRIB_MAIN.west(),CRIB_MAIN.offset(1,1,1))) {
                var cell = pos.immutable();
                var old = family.get(cell);
                if (old == null) throw new IOException("Missing original crib cell " + cell);
                legacyCrib.put(cell,old);
                var furniture = com.stardew.craft.block.ModBlocks.FARMHOUSE_CRIB.get().defaultBlockState()
                        .setValue(MapDecorStaticBlock.PART, cell.equals(CRIB_MAIN)
                                ? MapDecorStaticBlock.Part.MAIN : MapDecorStaticBlock.Part.EXTENSION);
                crib.put(cell,new Cell(furniture,new CompoundTag()));
            }
            family.putAll(crib);
            spouseRooms.clear();
            for (String spouse : FarmhouseInterior.FURNISHED_SPOUSES)
                spouseRooms.put(spouse, template(level,spouse+"_room",new BlockPos(29,0,0)));
            spouseRooms.put("sebastian_frog",template(level,"sebastian_frog_room",new BlockPos(29,0,0)));
            openWall(family,24,25,0);
            layouts.add(family);
            var cellar = new LinkedHashMap<>(family);
            cellar.putAll(template(level, "cellar", new BlockPos(0,-9,9)));
            openWall(cellar,2,5,8);
            layouts.add(cellar);
            wing(level, FarmhouseRenovation.DINING, "dining", -15, 0, 1);
            wing(level, FarmhouseRenovation.SOUTHERN, "southern", 18, -3, 9);
            southernLanding = template(level, "renovation_southern_landing", new BlockPos(22,-1,8));
            wing(level, FarmhouseRenovation.ATTIC, "attic", 17, 3, -20);
            wing(level, FarmhouseRenovation.CORNER, "corner", 39, 3, -10);
            wing(level, FarmhouseRenovation.EXTENDED, "extended", 49, 3, -19);
            wing(level, FarmhouseRenovation.CUBBY, "cubby", 11, 0, 9);
            return true;
        } catch (RuntimeException | IOException e) {
            StardewCraft.LOGGER.error("Cannot read farmhouse floor plans",e);
            layouts.clear();
            return false;
        }
    }

    private static void wing(ServerLevel level, FarmhouseRenovation kind, String name, int x, int y, int z) throws IOException {
        additions.put(kind, template(level, "renovation_" + name, new BlockPos(x, y, z)));
    }

    private static void clear(Map<BlockPos, Cell> plan, BlockPos a, BlockPos b) {
        for (var pos : BlockPos.betweenClosed(a,b)) plan.put(pos.immutable(), AIR);
    }

    private static Map<BlockPos, Cell> plan(int tier, int flags) {
        if (tier < 2 || flags == 0) return layouts.get(tier);
        int key = (flags << 2) | tier;
        var existing = variants.get(key);
        if (existing != null) return existing;
        var plan = new LinkedHashMap<>(layouts.get(tier));
        for (var kind : FarmhouseRenovation.values()) {
            if (!kind.installed(flags)) continue;
            var wing = additions.get(kind);
            if (wing != null) plan.putAll(wing);
            switch (kind) {
                case CRIB -> clear(plan, new BlockPos(28,4,-9), new BlockPos(30,5,-8));
                case BEDROOM -> clear(plan, new BlockPos(17,1,1), new BlockPos(18,4,7));
                case SOUTHERN -> {
                    clear(plan, new BlockPos(23,1,8), new BlockPos(24,3,8));
                    plan.putAll(southernLanding);
                }
                case CUBBY -> clear(plan, new BlockPos(12,1,8), new BlockPos(16,4,9));
                case ATTIC -> { /* The staircase includes its opening in the nursery wall. */ }
                case CORNER -> {
                    clear(plan, new BlockPos(38,4,-7), new BlockPos(39,6,-6));
                    // The sample also has a second staircase into the bedroom. This house uses the nursery entrance.
                    for (int y = 4; y <= 7; y++) for (int x = 43; x <= 44; x++)
                        plan.put(new BlockPos(x,y,-4), plan.get(new BlockPos(45,y,-4)));
                }
                case EXTENDED -> clear(plan, new BlockPos(49,4,-7), new BlockPos(49,6,-6));
                case DINING -> {
                    clear(plan,new BlockPos(-1,1,6),new BlockPos(0,3,7));
                    // The window stands one block in front of the wall and occupies two cells.
                    plan.remove(new BlockPos(1,2,6));
                    plan.remove(new BlockPos(1,3,6));
                }
                case DINING_WALL -> {
                    clear(plan,new BlockPos(-1,1,2),new BlockPos(0,4,7));
                    for (int z=2; z<=5; z++) plan.remove(new BlockPos(1,2,z));
                }
            }
        }
        if (variants.size() >= 24) variants.remove(variants.keySet().iterator().next());
        variants.put(key, plan);
        return plan;
    }

    private static void openWall(Map<BlockPos,Cell> layout, int left, int right, int z) {
        for (int x=left; x<=right; x++) for (int y=1; y<=4; y++) layout.remove(new BlockPos(x,y,z));
    }

    private static Map<BlockPos,Cell> template(ServerLevel level, String name, BlockPos offset) throws IOException {
        var path = new ResourceLocation("stardewcraft","structures/farmhouse/"+name+".nbt");
        try (var stream=level.getServer().getResourceManager().open(path)) {
            var root=com.stardew.craft.port.PortNbtIo.readCompressed(stream,new NbtAccounter(4L << 20));
            var palette=new ArrayList<BlockState>();
            for (var tag:root.getList("palette",Tag.TAG_COMPOUND))
                palette.add(NbtUtils.readBlockState(level.holderLookup(Registries.BLOCK),(CompoundTag)tag));
            var result=new LinkedHashMap<BlockPos,Cell>();
            for (var tag:root.getList("blocks",Tag.TAG_COMPOUND)) {
                var block=(CompoundTag)tag;
                var pos=block.getList("pos",Tag.TAG_INT);
                result.put(offset.offset(pos.getInt(0),pos.getInt(1),pos.getInt(2)),
                        new Cell(palette.get(block.getInt("state")),block.getCompound("nbt")));
            }
            if (result.isEmpty()) throw new IOException("Empty farmhouse structure "+path);
            return result;
        }
    }

    private static boolean structural(Cell cell) {
        var state=cell.state();
        return state.getBlock() instanceof com.stardew.craft.block.decor.SpouseRoomFloorBlock
                || state.getBlock() instanceof WallpaperBlock || state.getBlock() instanceof DoorBlock
                || state.is(Blocks.OAK_STAIRS) || state.is(Blocks.STRIPPED_OAK_WOOD)
                || state.is(Blocks.STRIPPED_SPRUCE_WOOD) || state.is(Blocks.STRIPPED_OAK_LOG) || state.is(Blocks.LIGHT)
                || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL)
                || state.getBlock() instanceof com.stardew.craft.templates.MaterialTemplateBlock template
                    && (template.templateShape() == com.stardew.craft.templates.TemplateShape.COLUMN
                        || template.templateShape() == com.stardew.craft.templates.TemplateShape.SNOW_LAYER)
                || state.is(com.stardew.craft.block.ModBlocks.FLOORING_BLOCK.get());
    }

    static byte[] preview(ServerLevel level, int tier, int flags, FarmhouseRenovation change) {
        if (tier < 2 || !read(level)) return new byte[0];
        var before = plan(tier,flags);
        var after = plan(tier,flags ^ change.bit());
        var cells = new LinkedHashSet<>(before.keySet());
        cells.addAll(after.keySet());
        var pixels = new byte[FarmhouseRenovation.PLAN_WIDTH * FarmhouseRenovation.PLAN_HEIGHT];
        for (var pos : cells) {
            int x = pos.getX() + 15, z = pos.getZ() + 20;
            if (x < 0 || x >= FarmhouseRenovation.PLAN_WIDTH || z < 0 || z >= FarmhouseRenovation.PLAN_HEIGHT) continue;
            var old = before.getOrDefault(pos,AIR);
            var next = after.getOrDefault(pos,AIR);
            int index = z * FarmhouseRenovation.PLAN_WIDTH + x;
            if (!old.equals(next)) pixels[index] = 3;
            else if (!next.state().isAir() && pos.getY() >= -3 && pixels[index] < 3) {
                if (next.state().getBlock() instanceof WallpaperBlock) pixels[index] = 2;
                else if (pixels[index] == 0) pixels[index] = 1;
            }
        }
        return pixels;
    }

    /** Air beside the surfaces this edit actually added or removed, in the house's orientation. */
    static List<BlockPos> renovationEffectSites(ServerLevel level, FarmInstance farm, int tier, int flags, FarmhouseRenovation change, CabinRoom cabin) {
        var before = plan(tier, flags);
        var after = plan(tier, flags ^ change.bit());
        var cells = new HashSet<>(before.keySet());
        cells.addAll(after.keySet());
        var sites = new HashSet<BlockPos>();
        for (var local : cells) {
            if (before.getOrDefault(local, AIR).equals(after.getOrDefault(local, AIR))) continue;
            var world = cabin == null ? FarmhouseInterior.position(farm,local) : cabin.origin().offset(local);
            if (level.isEmptyBlock(world)) {
                sites.add(world);
            } else {
                for (var direction : net.minecraft.core.Direction.values()) {
                    var side = world.relative(direction);
                    if (level.hasChunkAt(side) && level.isEmptyBlock(side)) sites.add(side);
                }
            }
        }
        return List.copyOf(sites);
    }

    static Set<ChunkPos> renovationChunks(ServerLevel level, FarmInstance farm, int tier, int flags, FarmhouseRenovation change, CabinRoom cabin) {
        if (tier < 2 || !read(level)) return Set.of();
        var before = plan(tier,flags);
        var after = plan(tier,flags ^ change.bit());
        return changedChunks(farm,cabin,before,after);
    }

    static Set<ChunkPos> upgradeChunks(ServerLevel level, FarmInstance farm, int from, int to, int flags) {
        if (!read(level)) return Set.of();
        var before = from < 0 ? Map.<BlockPos,Cell>of() : plan(from,flags);
        var chunks = changedChunks(farm,null,before,plan(to,flags));
        if (from != 0 || to != 1) return chunks;
        var withStarterRoom = new HashSet<>(chunks);
        for (var local : before.keySet()) withStarterRoom.add(new ChunkPos(FarmhouseInterior.position(farm,local)));
        return withStarterRoom;
    }

    private static Set<ChunkPos> changedChunks(FarmInstance farm, CabinRoom cabin, Map<BlockPos,Cell> before, Map<BlockPos,Cell> after) {
        var cells = new HashSet<>(before.keySet());
        cells.addAll(after.keySet());
        var chunks = new HashSet<ChunkPos>();
        for (var local : cells) {
            if (!Objects.equals(before.get(local),after.get(local)))
                chunks.add(new ChunkPos(cabin == null ? FarmhouseInterior.position(farm,local) : cabin.origin().offset(local)));
        }
        return Set.copyOf(chunks);
    }

    static boolean entitiesReady(ServerLevel level, BlockPos pos) {
        return level.isPositionEntityTicking(pos) && level.areEntitiesLoaded(ChunkPos.asLong(pos));
    }

    static boolean spouseRoomLoaded(ServerLevel level, FarmInstance farm) {
        return spouseRoomLoaded(level,SpouseResidence.main(farm));
    }

    static boolean spouseRoomLoaded(ServerLevel level, SpouseResidence home) {
        var start = new ChunkPos(home.position(28,1,0));
        var end = new ChunkPos(home.position(35,4,8));
        return ChunkPos.rangeClosed(start,end).allMatch(chunk -> entitiesReady(level,chunk.getMiddleBlockPosition(0)));
    }

    static Set<BlockPos> surfaces(ServerLevel level, int tier, int flags) {
        return tier >= 0 && read(level) ? plan(tier, flags).keySet() : Set.of();
    }

    static boolean authoredSurface(ServerLevel level, BlockPos pos, int tier, int flags, boolean floor) {
        if (tier < 0 || !read(level)) return false;
        Cell cell = plan(tier, flags).get(pos);
        if (cell == null) return false;
        if (!floor) return cell.state().getBlock() instanceof WallpaperBlock;
        int y = pos.getY();
        return (y == 0 || y == 3 || y == 6 || y == -3 || y == -9)
                && cell.state().is(com.stardew.craft.block.ModBlocks.FLOORING_BLOCK.get());
    }

    static boolean protects(ServerLevel level, FarmInstance farm, BlockPos local, int tier, int flags, BlockState actual) {
        if (tier<0 || !read(level)) return false;
        var cell=plan(tier, flags).get(local);
        boolean cribFixture = tier >= 2 && !FarmhouseRenovation.CRIB.installed(flags) && crib.containsKey(local);
        if (cribFixture && !actual.is(crib.get(local).state().getBlock())) {
            if (farm != null && FarmhouseUpgrades.get(level.getServer()).usesLegacyCrib(farm.getInstanceId())) cell = legacyCrib.get(local);
        }
        return cell!=null && !cell.state().isAir() && (structural(cell) || cribFixture) && (actual.is(cell.state().getBlock())
                || cell.state().getBlock() instanceof WallpaperBlock && actual.getBlock() instanceof WallpaperBlock);
    }

    static boolean protectsWing(ServerLevel level,BlockPos pos,BlockPos local,String installed) {
        if (local.getX()<29 || local.getX()>35 || local.getZ()<0 || local.getZ()>8 || local.getY()<0 || local.getY()>5
                || !read(level)) return false;
        var template = spouseRooms.get(installed);
        if (template == null) return false;
        var cell = template.get(local);
        if (cell == null || cell.state().isAir()) return false;
        var actual = level.getBlockState(pos);
        boolean perimeter = local.getX()==35 || local.getZ()==0 || local.getZ()==8;
        if (perimeter && (actual.getBlock() instanceof WallpaperBlock || actual.is(Blocks.STRIPPED_OAK_WOOD))) return true;
        return actual.is(cell.state().getBlock()) && (local.getY()==0 || local.getY()==5 || perimeter || actual.is(Blocks.LIGHT));
    }

    static boolean spouseRoomClear(ServerLevel level, FarmInstance farm) {
        return spouseRoomClear(level,SpouseResidence.main(farm));
    }

    static boolean spouseRoomClear(ServerLevel level, SpouseResidence home) {
        if (!read(level)) return false;
        var room = spouseRooms.get(home.installed(level));
        if (room == null) return false;
        var bounds = new AABB(home.position(28,1,0)).minmax(
                new AABB(home.position(35,4,8)));
        if (!level.getEntities((Entity)null,bounds,e -> e.isAlive() && !e.isSpectator()).isEmpty()) return false;
        for (var local : BlockPos.betweenClosed(new BlockPos(29,1,0),new BlockPos(35,4,8))) {
            var cell = room.getOrDefault(local,AIR);
            var pos = home.position(local);
            var actual = level.getBlockState(pos);
            if (com.stardew.craft.floor.SurfaceFloorData.get(level).at(pos) != null) return false;
            if (actual.isAir()) continue;
            // The early room used wood/wallpaper here; the installed sports wall is a system finish.
            if (cell.state().is(com.stardew.craft.block.ModBlocks.FARMHOUSE_GRIDBALL_WALL.get())
                    && (actual.is(cell.state().getBlock()) || actual.is(Blocks.STRIPPED_OAK_WOOD)
                            || actual.getBlock() instanceof WallpaperBlock)) continue;
            if (!mayReplace(level,pos,new Cell(cell.state().rotate(home.rotation()),cell.data()))) return false;
        }
        return true;
    }

    static boolean installSpouseRoom(ServerLevel level, FarmInstance farm, String spouse) {
        return installSpouseRoom(level,SpouseResidence.main(farm),spouse);
    }

    static boolean installSpouseRoom(ServerLevel level, SpouseResidence home, String spouse) {
        if (!read(level)) return false;
        var room = spouseRooms.get(spouse);
        if (room == null) return false;
        var near = home.position(29,0,0);
        var far = home.position(35,5,8);
        if (!BlockPos.betweenClosedStream(near,far).allMatch(level::isEmptyBlock)) return false;
        // Template placement can notify one half of a cabinet while its other half is still air.
        return applyCells(level,home.farm(),-1,0,Map.of(),1,0,room,true,false,false,home.cabin());
    }

    static boolean changeSpouseRoom(ServerLevel level, FarmInstance farm, String nextSpouse) {
        return changeSpouseRoom(level,SpouseResidence.main(farm),nextSpouse);
    }

    static boolean changeSpouseRoom(ServerLevel level, SpouseResidence home, String nextSpouse) {
        if (!spouseRoomLoaded(level,home) || !read(level)) return false;
        var oldSpouse = home.installed(level);
        String sibling = switch (oldSpouse) {
            case "sebastian" -> "sebastian_frog";
            case "sebastian_frog" -> "sebastian";
            default -> null;
        };
        if (!nextSpouse.equals(sibling) && !spouseRoomClear(level,home)) return false;
        var previous = spouseRooms.get(oldSpouse);
        var next = new LinkedHashMap<>(spouseRooms.get(nextSpouse));
        // Remember removed stock per resident. A later remarriage must not mint another piece.
        long[] removed = previous.entrySet().stream()
                .filter(entry -> entry.getKey().getY() > 0 && entry.getKey().getY() < 5
                        && !structural(entry.getValue()) && !entry.getValue().state().isAir()
                        && level.getBlockState(home.position(entry.getKey())).isAir())
                .mapToLong(entry -> entry.getKey().asLong()).toArray();
        for (long key : home.taken(level,nextSpouse)) next.put(BlockPos.of(key),AIR);
        // Both layouts contain the very same sofa, computer and pictures.
        long[] siblingMissing = null;
        if (sibling != null) {
            var other = spouseRooms.get(sibling);
            var shared = java.util.Arrays.stream(removed).filter(key -> {
                var local = BlockPos.of(key);
                return previous.get(local).equals(other.get(local));
            });
            siblingMissing = java.util.stream.LongStream.concat(
                    java.util.Arrays.stream(home.taken(level,sibling)),shared).distinct().toArray();
            if (sibling.equals(nextSpouse))
                for (long key : siblingMissing) next.put(BlockPos.of(key),AIR);
        }
        if (!applyCells(level,home.farm(),-1,0,previous,1,0,next,true,false,false,home.cabin())) return false;
        if (siblingMissing != null) home.rememberTaken(level,sibling,siblingMissing);
        home.rememberTaken(level,oldSpouse,removed);
        home.installed(level,nextSpouse);
        return true;
    }

    static boolean overFloor(ServerLevel level, BlockPos local, int tier, int flags) {
        if (tier < 0 || !read(level)) return false;
        for (int offset=0; offset<=3; offset++) {
            var cell=plan(tier, flags).get(local.below(offset));
            if (cell!=null && (authoredSurface(level,local.below(offset),tier,flags,true)
                    || cell.state().is(Blocks.OAK_STAIRS))) return true;
        }
        return false;
    }

    private static boolean mayReplace(ServerLevel level, BlockPos pos, Cell old) {
        var actual = level.getBlockState(pos);
        if (actual.isAir()) return true;
        if (actual.getBlock() instanceof WallpaperBlock && old.state().getBlock() instanceof WallpaperBlock) return true;
        if (!actual.is(old.state().getBlock())) return false;
        var expectedState = old.state();
        if (actual.getBlock() instanceof com.stardew.craft.templates.BalconyRailingTemplateBlock) {
            var profile = com.stardew.craft.templates.BalconyRailingTemplateBlock.PROFILE;
            expectedState = expectedState.setValue(profile, actual.getValue(profile));
        }
        if (actual.getBlock() instanceof com.stardew.craft.templates.MaterialTemplateBlock) {
            var solid = com.stardew.craft.templates.MaterialTemplateBlock.SOLID;
            var skylight = com.stardew.craft.templates.MaterialTemplateBlock.PROPAGATES_SKYLIGHT;
            expectedState = expectedState.setValue(solid, actual.getValue(solid)).setValue(skylight, actual.getValue(skylight));
        }
        var frogs = com.stardew.craft.block.decor.FrogTerrariumBlock.DISPLAY;
        if (expectedState.hasProperty(frogs)) expectedState = expectedState.setValue(frogs,actual.getValue(frogs));
        var night = com.stardew.craft.block.decor.DaylightWindow.NIGHT;
        if (expectedState.hasProperty(night)) expectedState = expectedState.setValue(night,actual.getValue(night));
        if (actual.getBlock() instanceof com.stardew.craft.block.utility.OakTableBlock
                || actual.getBlock() instanceof com.stardew.craft.block.utility.SofaBlock) {
            // Joined edges change whenever a neighbouring table moves. The cloth and display belong to the player.
            for (var property : actual.getProperties())
                if (property instanceof net.minecraft.world.level.block.state.properties.BooleanProperty edge
                        && edge.getName().endsWith("_connected")) expectedState = expectedState.setValue(edge,actual.getValue(edge));
        }
        if (!structural(old) && actual != expectedState) return false;
        var live = level.getBlockEntity(pos);
        if (live == null || live instanceof com.stardew.craft.blockentity.DecorBlockEntity
                && structural(old)) return true;
        if (!(old.state().getBlock() instanceof EntityBlock factory)) return false;
        var expected=factory.newBlockEntity(pos,old.state());
        if (expected==null) return false;
        expected.load(old.data().copy());
        return expected.saveWithoutMetadata().equals(live.saveWithoutMetadata());
    }

    private static Block windowFinish(FarmInstance farm, Direction facing) {
        var layout = farm.getFarmLayoutId();
        if (layout.equals(StardewFarmLayoutRegistry.builtinId(FarmType.FOREST))) return ModBlocks.CARVED_WINDOW.get();
        if (layout.equals(StardewFarmLayoutRegistry.builtinId(FarmType.HILLTOP))) return ModBlocks.METAL_WINDOW.get();
        if (layout.equals(StardewFarmLayoutRegistry.builtinId(FarmType.RIVERLAND))) return ModBlocks.PORTHOLE.get();
        if (layout.equals(StardewFarmLayoutRegistry.builtinId(FarmType.WILDERNESS)))
            return facing == Direction.EAST ? ModBlocks.BOARDED_WINDOW.get() : ModBlocks.ORNATE_WINDOW.get();
        return ModBlocks.SHOP_WINDOW_1.get();
    }

    /** Refinish the stock four-sided window layout in place, leaving moved or removed furniture alone. */
    static boolean finishStockWindows(ServerLevel level, FarmInstance farm, int tier, int flags) {
        if (!read(level)) return false;
        var stock = ModBlocks.SHOP_WINDOW_1.get();
        if (windowFinish(farm, Direction.SOUTH) == stock) return true;
        var layout = plan(tier, flags);
        var edits = new ArrayList<Edit>();
        for (var entry : layout.entrySet()) {
            var original = entry.getValue().state();
            var root = entry.getKey();
            if (!original.is(stock) || original.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN) continue;
            var upper = layout.get(root.above());
            if (upper == null || !upper.state().is(stock)) continue;
            var at = FarmhouseInterior.position(farm, root);
            if (!level.hasChunkAt(at)) return false;
            var rotation = FarmhouseInterior.rotation(farm);
            var worldState = original.rotate(rotation);
            if (!isStockWindow(level.getBlockState(at), worldState)
                    || !isStockWindow(level.getBlockState(at.above()), upper.state().rotate(rotation))) continue;
            var facing = original.getValue(MapDecorStaticBlock.FACING);
            var window = (MapDecorStaticBlock) windowFinish(farm, facing);
            var state = window.defaultBlockState().setValue(MapDecorStaticBlock.FACING, rotation.rotate(facing));
            if (state.hasProperty(DaylightWindow.NIGHT))
                state = state.setValue(DaylightWindow.NIGHT, level.getBlockState(at).getValue(DaylightWindow.NIGHT));
            edits.add(new Edit(at, new Cell(state, new CompoundTag())));
            boolean tall = window.placementPositions(at, rotation.rotate(facing)).contains(at.above());
            edits.add(new Edit(at.above(), tall
                    ? new Cell(window.displayStateAt(state, BlockPos.ZERO.above()), new CompoundTag()) : AIR));
        }
        BuildingProtection.internal(() -> edits.forEach(edit -> placeCell(level, edit)));
        if (!edits.isEmpty()) StructureLighting.afterPlacement(level, edits.stream().map(edit -> new ChunkPos(edit.pos())));
        return true;
    }

    private static boolean isStockWindow(BlockState actual, BlockState expected) {
        return actual.is(expected.getBlock()) && actual.setValue(DaylightWindow.NIGHT, false) == expected;
    }

    private static boolean matchesWindowFinish(ServerLevel level, FarmInstance farm, BlockPos pos, Cell original) {
        if (!original.state().is(ModBlocks.SHOP_WINDOW_1.get())) return false;
        var facing = original.state().getValue(MapDecorStaticBlock.FACING);
        var localFacing = farm.westFacingHouse() ? facing.getCounterClockWise() : facing;
        var block = (MapDecorStaticBlock) windowFinish(farm, localFacing);
        var state = block.defaultBlockState().setValue(MapDecorStaticBlock.FACING, facing);
        if (original.state().getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.EXTENSION) {
            if (!block.placementPositions(pos.below(), facing).contains(pos)) return false;
            state = block.displayStateAt(state, BlockPos.ZERO.above());
        }
        return mayReplace(level, pos, new Cell(state, new CompoundTag()));
    }

    static boolean apply(ServerLevel level, FarmInstance farm, int from, int to, boolean write) {
        int flags = FarmhouseUpgrades.get(level.getServer()).renovations(farm.getInstanceId());
        return apply(level, farm, from, flags, to, flags, write);
    }

    static boolean apply(ServerLevel level, FarmInstance farm, int from, int oldFlags, int to, int newFlags, boolean write) {
        if (from == to && oldFlags == newFlags) return true;
        if (!read(level)) return false;
        var previous=from<0 ? Map.<BlockPos,Cell>of() : plan(from, oldFlags);
        var next=plan(to, newFlags);
        if (from < 0 && to == 0) next = withStarterFurniture(level, farm, next);
        var homes = FarmhouseUpgrades.get(level.getServer());
        boolean legacy = homes.usesLegacyCrib(farm.getInstanceId());
        return applyCells(level, farm, from, oldFlags, previous, to, newFlags, next, write, legacy, false);
    }

    private static Map<BlockPos, Cell> withStarterFurniture(ServerLevel level, FarmInstance farm, Map<BlockPos, Cell> layout) {
        var farmType = farm.getFarmLayoutId();
        if (farmType.equals(StardewFarmLayoutRegistry.builtinId(FarmType.FOREST))) {
            var decorated = new LinkedHashMap<>(layout);
            // Source (3,1), west of the string lights on the north wall.
            addStarterDecoration(level, farm, decorated, new BlockPos(9, 2, 1), ModBlocks.CARVED_WINDOW.get(), true);
            // (6,1) in the source house. The south-facing garland spans the wall over the table.
            addStarterWallDecoration(level, farm, decorated, new BlockPos(12, 3, 1), ModBlocks.LARGE_LIGHT_STRING.get());
            return decorated;
        }
        if (farmType.equals(StardewFarmLayoutRegistry.builtinId(FarmType.HILLTOP))) {
            // Source (5,10), on the south side of the starter living room, east of the entry.
            var decorated = new LinkedHashMap<>(layout);
            addStarterDecoration(level,farm,decorated,new BlockPos(11,1,7),ModBlocks.CANDLE_LAMP.get(),true);
            // Hill-top north wall, original furniture 1749 at (3,1).
            addStarterDecoration(level, farm, decorated, new BlockPos(9, 2, 1), ModBlocks.METAL_WINDOW.get(), true);
            // The two-wide crest at source (5,1) hangs east of the steel sash.
            addStarterWallDecoration(level, farm, decorated, new BlockPos(12, 2, 1), ModBlocks.MINERS_CREST.get());
            return decorated;
        }
        if (farmType.equals(StardewFarmLayoutRegistry.builtinId(FarmType.RIVERLAND))) {
            var decorated = new LinkedHashMap<>(layout);
            // Riverland starts with two portholes, a chart and an anchor on the north wall.
            addStarterDecoration(level, farm, decorated, new BlockPos(7, 2, 1), ModBlocks.PORTHOLE.get(), false);
            var window = new BlockPos(9, 2, 1);
            if (level.isEmptyBlock(FarmhouseInterior.position(farm, window))
                    && level.isEmptyBlock(FarmhouseInterior.position(farm, window.above()))) {
                decorated.put(window.above(), AIR);
                addStarterDecoration(level, farm, decorated, window, ModBlocks.PORTHOLE.get(), false);
            }
            addStarterWallDecoration(level, farm, decorated, new BlockPos(12, 3, 1), ModBlocks.WORLD_MAP.get());
            addStarterDecoration(level, farm, decorated, new BlockPos(16, 2, 1), ModBlocks.CC_SHIP_ANCHOR.get(), true);
            return decorated;
        }
        boolean wilderness = farmType.equals(StardewFarmLayoutRegistry.builtinId(FarmType.WILDERNESS));
        if (!wilderness && !farmType.equals(StardewFarmLayoutRegistry.builtinId(FarmType.FOUR_CORNERS))) return layout;
        var decorated = new LinkedHashMap<>(layout);
        // Both starter plants occupy source tile (10,4).
        addStarterDecoration(level,farm,decorated,new BlockPos(16,1,2),
                wilderness ? ModBlocks.BLUE_GLAZE_CACTUS.get() : ModBlocks.RED_BOWL_HOUSE_PLANT.get(),wilderness);
        // Wilderness tile (1,10), just north of the template's southwest bonsai.
        if (wilderness) {
            addStarterDecoration(level,farm,decorated,new BlockPos(7,1,6),ModBlocks.ORNATE_LAMP.get(),true);
            // Source (1,1), above the dresser on the north wall of the starter house.
            addStarterDecoration(level,farm,decorated,new BlockPos(7,2,1),ModBlocks.BOARDED_WINDOW.get(),true);
            // Source (10,1), on the other side of the north wall.
            addStarterDecoration(level, farm, decorated, new BlockPos(16, 2, 1), ModBlocks.ORNATE_WINDOW.get(), true);
            // Wilderness starter wall shield at source (6,1), between the windows.
            addStarterWallDecoration(level, farm, decorated, new BlockPos(12, 3, 1), ModBlocks.HANGING_SHIELD.get());
            addStarterWallDecoration(level, farm, decorated, new BlockPos(10, 3, 1), ModBlocks.MONSTER_DANGLERS.get());
        } else {
            addStarterDecoration(level,farm,decorated,new BlockPos(7,1,5),ModBlocks.OCHRE_POTTED_TREE.get(),true); // Four Corners (1,9).
        }
        return decorated;
    }

    private static void addStarterWallDecoration(ServerLevel level, FarmInstance farm, Map<BlockPos, Cell> layout,
                                                 BlockPos root, net.minecraft.world.level.block.Block block) {
        var hanging = (MapDecorStaticBlock) block;
        var state = hanging.defaultBlockState().setValue(MapDecorStaticBlock.FACING, Direction.SOUTH);
        var cells = hanging.placementPositions(root, Direction.SOUTH);
        if (cells.stream().anyMatch(cell -> !level.isEmptyBlock(FarmhouseInterior.position(farm, cell)))) return;
        for (var cell : cells) layout.put(cell, new Cell(hanging.displayStateAt(state, cell.subtract(root)), new CompoundTag()));
    }

    private static void addStarterDecoration(ServerLevel level, FarmInstance farm, Map<BlockPos,Cell> layout,
                                             BlockPos local, net.minecraft.world.level.block.Block block, boolean tall) {
        var root = FarmhouseInterior.position(farm,local);
        if (!level.isEmptyBlock(root) || (tall && !level.isEmptyBlock(root.above()))) return;
        var state = block.defaultBlockState().setValue(MapDecorStaticBlock.FACING,Direction.SOUTH);
        layout.put(local,new Cell(state,new CompoundTag()));
        if (tall) {
            var upper = ((MapDecorStaticBlock) block).displayStateAt(state, BlockPos.ZERO.above());
            layout.put(local.above(),new Cell(upper,new CompoundTag()));
        }
    }

    static void updateLegacyCrib(ServerLevel level, FarmInstance farm, int tier) {
        var homes = FarmhouseUpgrades.get(level.getServer());
        var id = farm.getInstanceId();
        if (!homes.usesLegacyCrib(id) || !read(level)) return;
        int flags = homes.renovations(id);
        if (FarmhouseRenovation.CRIB.installed(flags)
                || applyCells(level,farm,tier,flags,legacyCrib,tier,flags,crib,true,false,true))
            homes.markCribUpdated(id);
    }

    /** Only intact original pairs can be identified in old saves. Never fill a cleared nursery slot. */
    static boolean repairNurseryBeds(ServerLevel level, SpouseResidence home) {
        if (NURSERY_BEDS.stream().anyMatch(pos -> !level.hasChunkAt(home.position(pos))
                || !level.hasChunkAt(home.position(pos.north())))) return false;
        var facing = home.rotation().rotate(net.minecraft.core.Direction.SOUTH);
        for (var pos : NURSERY_BEDS) {
            var foot = home.position(pos);
            var head = home.position(pos.north());
            var main = level.getBlockState(foot);
            var extension = level.getBlockState(head);
            if (!main.is(com.stardew.craft.block.ModBlocks.BED_1.get()) || !extension.is(main.getBlock())
                    || main.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN
                    || extension.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.EXTENSION
                    || main.getValue(MapDecorStaticBlock.FACING) != facing
                    || extension.getValue(MapDecorStaticBlock.FACING) != facing) continue;
            var bed = com.stardew.craft.block.ModBlocks.CHILD_BED.get();
            int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
            MapDecorStaticBlock.replaceStructureCell(level, foot, bed.withPropertiesOf(main), flags);
            MapDecorStaticBlock.replaceStructureCell(level, head, bed.withPropertiesOf(extension), flags);
        }
        return true;
    }

    static boolean repairDiningFixtures(ServerLevel level, FarmInstance farm, CabinRoom cabin, int tier, int flags) {
        if (!FarmhouseRenovation.DINING.installed(flags)) return true;
        if (!read(level)) return false;
        var before = new LinkedHashMap<BlockPos,Cell>();
        var after = plan(tier,flags);
        // Only reconcile the original attached fixtures. Leave the counters and player replacements in place.
        for (var spot : BlockPos.betweenClosed(new BlockPos(1,2,2),new BlockPos(1,3,6))) {
            if (after.containsKey(spot)) continue;
            var pos = cabin == null ? FarmhouseInterior.position(farm,spot) : cabin.origin().offset(spot);
            if (!entitiesReady(level,pos)) return false;
            var old = layouts.get(1).get(spot);
            if (old != null && level.getBlockState(pos).is(old.state().getBlock())) before.put(spot.immutable(),old);
        }
        return applyCells(level,farm,tier,flags,before,tier,flags,Map.of(),true,false,false,cabin);
    }

    static boolean repairSouthernLanding(ServerLevel level, FarmInstance farm, int tier, int flags) {
        if (!read(level)) return false;
        var oldLanding = new LinkedHashMap<BlockPos, Cell>();
        // The old stair crop left the bedroom's original floor and wall in these cells.
        // Only reconcile the seam. Keep the rest of an inhabited room as saved.
        var base = plan(tier, flags & ~FarmhouseRenovation.SOUTHERN.bit());
        for (var local : southernLanding.keySet()) {
            var pos = FarmhouseInterior.position(farm, local);
            if (!entitiesReady(level, pos)) return false;
            oldLanding.put(local, base.getOrDefault(local, AIR));
        }
        return applyCells(level, farm, tier, flags, oldLanding, tier, flags, southernLanding, true, false, false);
    }

    static boolean repairStairOpenings(ServerLevel level, FarmInstance farm, int tier, int flags) {
        if (!read(level)) return false;
        var old = new LinkedHashMap<BlockPos, Cell>();
        var bedroom = layouts.get(1);
        for (int z : tier >= 3 ? new int[]{0, 8} : new int[]{0}) {
            int left = z == 0 ? 23 : 2;
            for (int x = left; x < left + 4; x++) for (int y = 1; y <= 4; y++) {
                // The original openings were two blocks wide and three high.
                if (y < 4 && x > left && x < left + 3) continue;
                var pos = new BlockPos(x,y,z);
                old.put(pos, bedroom.getOrDefault(pos, AIR));
            }
        }
        if (FarmhouseRenovation.ATTIC.installed(flags)) {
            old.put(new BlockPos(24,11,-12), AIR);
            old.put(new BlockPos(25,11,-12), AIR);
        }
        var corrected = new LinkedHashMap<BlockPos, Cell>();
        var current = plan(tier, flags);
        for (var pos : old.keySet()) {
            if (!entitiesReady(level, FarmhouseInterior.position(farm,pos))) return false;
            corrected.put(pos, current.getOrDefault(pos, AIR));
        }
        return applyCells(level,farm,tier,flags,old,tier,flags,corrected,true,false,false);
    }

    private static boolean applyCells(ServerLevel level, FarmInstance farm, int from, int oldFlags,
            Map<BlockPos,Cell> previous, int to, int newFlags, Map<BlockPos,Cell> next,
            boolean write, boolean legacy, boolean migrating) {
        return applyCells(level, farm, from, oldFlags, previous, to, newFlags, next, write, legacy, migrating, null);
    }

    static boolean upgradeCabin(ServerLevel level, FarmInstance farm, java.util.UUID building, CabinRoom room, int tier, boolean write) {
        if (!read(level) || tier != room.tier() + 1) return false;
        return changeCabin(level,farm,building,room,room.withTier(tier),write);
    }

    static boolean changeCabin(ServerLevel level, FarmInstance farm, java.util.UUID building, CabinRoom room, CabinRoom next, boolean write) {
        if (!read(level)) return false;
        var bounds = next.bounds();
        var buildings = com.stardew.craft.building.runtime.BuildingWorldData.get(level.getServer());
        if (FarmInstanceAllocator.getSlotIndexAt(bounds.min()) != farm.getSlotIndex()
                || FarmInstanceAllocator.getSlotIndexAt(bounds.maxInclusive()) != farm.getSlotIndex()
                || buildings.conflictingCabinUpgrade(level.dimension().location(),bounds,building) != null) return false;
        if (next.tier() != room.tier()) {
            for (int x = bounds.min().getX() >> 4; x <= bounds.maxInclusive().getX() >> 4; x++)
                for (int z = bounds.min().getZ() >> 4; z <= bounds.maxInclusive().getZ() >> 4; z++) level.getChunk(x,z);
        }
        return applyCells(level, farm, room.tier(), room.flags(), plan(room.tier(),room.flags()),
                next.tier(), next.flags(), plan(next.tier(),next.flags()),
                write, false, false, room);
    }

    private static void transferStarterBed(ServerLevel level, FarmInstance farm, CabinRoom cabin,
            Map<BlockPos,Cell> before, Map<BlockPos,Cell> after) {
        // The old living area keeps its physical origin while the kitchen and bedroom are added.
        // Upgrade one single bed to the bedroom's double bed, including its player-applied dye.
        var rotation = cabin == null ? FarmhouseInterior.rotation(farm) : Rotation.NONE;
        var inverseRotation = PrefabDefinitions.inverse(rotation);
        var doubleCells = after.entrySet().stream().filter(e -> e.getValue().state().is(ModBlocks.BED_2.get()))
                .map(Map.Entry::getKey).toList();
        var oldBedCells = before.entrySet().stream().filter(e -> e.getValue().state().is(ModBlocks.BED_1.get()))
                .map(Map.Entry::getKey).toList();
        var candidates = new LinkedHashSet<>(oldBedCells);
        for (var entry : before.entrySet()) {
            if (entry.getKey().getY() == 0 && entry.getValue().state().is(ModBlocks.FLOORING_BLOCK.get()))
                candidates.add(entry.getKey().above());
        }

        // A retried delivery may find the converted bed already in the new room.
        boolean installed = doubleCells.stream().allMatch(local ->
                level.getBlockState(upgradePosition(farm,cabin,local)).is(ModBlocks.BED_2.get()));
        for (var local : oldBedCells) {
            if (!after.containsKey(local)) before.remove(local);
        }
        if (installed) {
            for (var local : doubleCells) {
                var actual = level.getBlockState(upgradePosition(farm,cabin,local));
                after.put(local,new Cell(actual.rotate(inverseRotation),new CompoundTag()));
            }
            return;
        }

        for (var local : candidates) {
            var anchor = upgradePosition(farm,cabin,local);
            var state = level.getBlockState(anchor);
            if (!(state.getBlock() instanceof BedDecorBlock bed) || !state.is(ModBlocks.BED_1.get())
                    || state.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN) continue;
            var parts = bed.placementPositions(anchor,state.getValue(MapDecorStaticBlock.FACING));
            if (!parts.stream().allMatch(pos -> {
                var part = level.getBlockState(pos);
                return part.is(bed) && anchor.equals(bed.findMainPos(level,pos,part));
            })) continue;
            for (var part : parts) {
                var source = cabin == null ? FarmhouseInterior.local(farm,part) : part.subtract(cabin.origin());
                before.put(source,new Cell(level.getBlockState(part).rotate(inverseRotation),new CompoundTag()));
                after.putIfAbsent(source,AIR);
            }
            for (var target : doubleCells) {
                var template = after.get(target);
                after.put(target,new Cell(template.state().setValue(BedDecorBlock.DYED,state.getValue(BedDecorBlock.DYED))
                        .setValue(BedDecorBlock.COLOR,state.getValue(BedDecorBlock.COLOR)),template.data()));
            }
            return;
        }
        // The owner removed the single bed. Leave the bedroom free for their own furniture.
        doubleCells.forEach(after::remove);
    }

    private static BlockPos upgradePosition(FarmInstance farm, CabinRoom cabin, BlockPos local) {
        return cabin == null ? FarmhouseInterior.position(farm,local) : cabin.origin().offset(local);
    }

    private static boolean applyCells(ServerLevel level, FarmInstance farm, int from, int oldFlags,
            Map<BlockPos,Cell> previous, int to, int newFlags, Map<BlockPos,Cell> next,
            boolean write, boolean legacy, boolean migrating, CabinRoom cabin) {
        if (from == 0 && to == 1 && !migrating) {
            var before = new LinkedHashMap<>(previous);
            var after = new LinkedHashMap<>(next);
            transferStarterBed(level,farm,cabin,before,after);
            previous = before;
            next = after;
        }
        var positions=new LinkedHashSet<BlockPos>();
        // Removing the old tables updates their neighbours. Extensions need a live anchor first.
        if (next.containsKey(CRIB_MAIN)) positions.add(CRIB_MAIN);
        positions.addAll(previous.keySet());
        positions.addAll(next.keySet());
        var edits=new ArrayList<Edit>();
        var buildings=com.stardew.craft.building.runtime.BuildingWorldData.get(level.getServer());
        var homes = FarmhouseUpgrades.get(level.getServer());
        var floors = com.stardew.craft.floor.SurfaceFloorData.get(level);
        var missing = new LinkedHashMap<Long,String>();
        for (var local:positions) {
            var before=previous.getOrDefault(local,AIR);
            var after=next.getOrDefault(local,AIR);
            if (legacy && crib.containsKey(local)) {
                if (from >= 2 && !FarmhouseRenovation.CRIB.installed(oldFlags)) before = legacyCrib.get(local);
                if (to >= 2 && !FarmhouseRenovation.CRIB.installed(newFlags)
                        && !FarmhouseRenovation.CRIB.installed(oldFlags)) after = legacyCrib.get(local);
            }
            boolean footprintChanged = previous.containsKey(local) != next.containsKey(local);
            if (before.equals(after) && !footprintChanged) continue;
            if (to==0 && after.state().getBlock() instanceof WallpaperBlock) {
                var wallpaper=com.stardew.craft.block.ModBlocks.getWallpaperStyleBlock(FarmhouseWalls.starter(farm.getFarmType())).get();
                int y=local.getY();
                after=new Cell(wallpaper.defaultBlockState().setValue(WallpaperBlock.SEGMENT,y==1 ? 0 : y==4 ? 2 : 1),after.data());
            }
            var pos=upgradePosition(farm,cabin,local);
            if ((oldFlags != newFlags || migrating) && !entitiesReady(level,pos)) return false;
            if (buildings.occupying(level.dimension().location(),pos)!=null) return false;
            if (cabin == null && farm.westFacingHouse()) {
                before=new Cell(before.state().rotate(FarmhouseInterior.rotation(farm)),before.data());
                after=new Cell(after.state().rotate(FarmhouseInterior.rotation(farm)),after.data());
            }
            var actual=level.getBlockState(pos);
            if (migrating && actual.isAir()) return false;
            boolean changingCrib = crib.containsKey(local) && ((oldFlags ^ newFlags) & FarmhouseRenovation.CRIB.bit()) != 0;
            if ((migrating || changingCrib) && !level.getEntities((Entity)null,new AABB(pos),
                    entity -> entity.isAlive() && !entity.isSpectator()).isEmpty()) return false;
            // A removed room's empty floor space may contain a player, a chest or a painting.
            if (oldFlags != newFlags && footprintChanged) {
                if (floors.at(pos) != null) return false;
                if (!level.getEntities((Entity)null, new AABB(pos), e -> e.isAlive() && !e.isSpectator()).isEmpty()) return false;
                if (before.state().isAir() && !actual.isAir()) return false;
                var registry = net.minecraft.core.registries.BuiltInRegistries.BLOCK;
                if (!next.containsKey(local) && actual.isAir() && !before.state().isAir() && !structural(before))
                    missing.put(local.asLong(),registry.getKey(before.state().getBlock()).toString());
                if (!previous.containsKey(local) && !after.state().isAir() && !structural(after)
                        && (cabin == null ? homes.fittingRemoved(farm.getInstanceId(),local,registry.getKey(after.state().getBlock()).toString())
                            : registry.getKey(after.state().getBlock()).toString().equals(buildings.cabinDecoration(cabin,Long.toString(local.asLong())))))
                    after = AIR;
            }
            if (actual==after.state()) continue;
            if (!mayReplace(level,pos,before) && (cabin != null || !matchesWindowFinish(level,farm,pos,before))) {
                // An expansion can retire a wall or fitting without removing the resident's
                // replacement. A required new fixture still needs its actual placement cell.
                if (from >= 0 && to > from && !migrating && after.state().isAir()) continue;
                StardewCraft.LOGGER.debug("Farmhouse change blocked at {} (local {}), expected {}, found {}", pos, local, before.state(), actual);
                return false;
            }
            if (!after.state().isAir() && !level.getEntities((Entity)null,new AABB(pos),
                    e -> e.isAlive() && !e.isSpectator() && e.blocksBuilding).isEmpty()) return false;
            edits.add(new Edit(pos,after));
        }
        if (!write) return true;
        // An adjoining table refreshes its neighbours on placement. Write furniture extensions
        // after their anchors even where the previous resident's furniture had a different footprint.
        edits.sort(Comparator.comparingInt(edit -> placementOrder(edit.target().state())));
        var undo = new ArrayList<Edit>(edits.size());
        boolean[] completed = {false};
        BuildingProtection.internal(() -> {
            try {
                for (var edit : edits) {
                    var original = level.getBlockEntity(edit.pos());
                    undo.add(new Edit(edit.pos(), new Cell(level.getBlockState(edit.pos()),
                            original == null ? new CompoundTag() : original.saveWithoutMetadata())));
                }
                for (var edit : edits) {
                    placeCell(level, edit);
                    if (from >= 0 && !edit.target().state().isAir())
                        FarmhouseWalls.restore(level,farm,cabin,edit.pos(),to,newFlags);
                }
                completed[0] = edits.stream().allMatch(e -> {
                    var actual = level.getBlockState(e.pos());
                    return actual.is(e.target().state().getBlock()) || actual.getBlock() instanceof WallpaperBlock
                            && e.target().state().getBlock() instanceof WallpaperBlock;
                });
            } finally {
                if (!completed[0]) for (var saved : com.stardew.craft.port.PortJava.reversed(undo)) placeCell(level,saved);
            }
        });
        StructureLighting.afterPlacement(level, edits.stream().map(edit -> new ChunkPos(edit.pos())));
        if (completed[0]) {
            if (cabin == null) homes.rememberRemovedFittings(farm.getInstanceId(),missing);
            else missing.forEach((pos,block) -> buildings.rememberCabinDecoration(cabin,Long.toString(pos),block));
        }
        return completed[0];
    }

    static boolean installCabin(ServerLevel level, FarmInstance farm, CabinRoom room) {
        if (!read(level)) throw new IllegalStateException("Cabin needs the furnished starter farmhouse");
        var edits = new ArrayList<Edit>();
        for (var entry : layouts.get(0).entrySet()) {
            var local = entry.getKey();
            var pos = room.origin().offset(local);
            var cell = entry.getValue();
            if (cell.state().getBlock() instanceof WallpaperBlock) {
                var wall = com.stardew.craft.block.ModBlocks.getWallpaperStyleBlock(FarmhouseWalls.starter(farm.getFarmType())).get();
                cell = new Cell(wall.defaultBlockState().setValue(WallpaperBlock.SEGMENT,
                        local.getY() == 1 ? 0 : local.getY() == 4 ? 2 : 1),cell.data());
            }
            var actual = level.getBlockState(pos);
            if (actual.is(cell.state().getBlock())) continue;
            if (!actual.isAir()) return false;
            edits.add(new Edit(pos,cell));
        }
        if (!level.getEntities((Entity)null, new AABB(room.bounds().min(), room.bounds().maxInclusive().offset(1, 1, 1)), Entity::isAlive).isEmpty()) return false;
        edits.sort(Comparator.comparingInt(edit -> placementOrder(edit.target().state())));
        BuildingProtection.internal(() -> {
            try {
                edits.forEach(edit -> placeCell(level,edit));
            } catch (RuntimeException ex) {
                edits.forEach(edit -> placeCell(level,new Edit(edit.pos(),AIR)));
                throw ex;
            }
        });
        StructureLighting.afterPlacement(level, edits.stream().map(edit -> new ChunkPos(edit.pos())));
        return true;
    }

    /** Refuse to clear changed furniture, stored items, floor attachments, or anyone still inside. */
    static List<BlockPos> cabinRemoval(ServerLevel level, CabinRoom room) {
        var bounds = room.bounds();
        if (!read(level)) return null;
        for (var pos : BlockPos.betweenClosed(bounds.min(), bounds.maxInclusive())) level.getChunkAt(pos);
        if (!level.getEntities((Entity)null, new AABB(bounds.min(), bounds.maxInclusive().offset(1, 1, 1)), Entity::isAlive).isEmpty()) return null;
        var floors = com.stardew.craft.floor.SurfaceFloorData.get(level);
        var cells = new ArrayList<BlockPos>();
        var stock = new HashMap<>(plan(room.tier(),room.flags()));
        if (!room.spouseRoom().isEmpty()) {
            var wing = spouseRooms.get(room.spouseRoom());
            if (wing == null) return null;
            stock.putAll(wing);
        }
        for (var pos : BlockPos.betweenClosed(bounds.min(), bounds.maxInclusive())) {
            var cell = stock.getOrDefault(pos.subtract(room.origin()), AIR);
            if (floors.at(pos) != null || !mayReplace(level, pos, cell)) return null;
            var be = level.getBlockEntity(pos);
            if (be != null && com.stardew.craft.building.runtime.BuildingRemovalChecks.containsItems(be.saveWithoutMetadata())) return null;
            if (!level.getBlockState(pos).isAir()) cells.add(pos.immutable());
        }
        return cells;
    }

    // PORT(1.20.1): a wall-mounted fitting placed before its wall is dropped by the shape update of a
    // neighbouring wall restored with UPDATE_CLIENTS. Place walls and floors, then wall fittings, then extensions.
    private static int placementOrder(BlockState state) {
        if (isExtension(state)) return 2;
        return state.getBlock() instanceof com.stardew.craft.block.decor.MapDecorWallStaticBlock ? 1 : 0;
    }

    private static boolean isExtension(BlockState state) {
        return state.getBlock() instanceof MapDecorStaticBlock && state.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.EXTENSION
                || state.getBlock() instanceof com.stardew.craft.block.utility.FurnitureStorageBlock
                && state.getValue(com.stardew.craft.block.utility.FurnitureStorageBlock.PART) == com.stardew.craft.block.utility.FurnitureStorageBlock.Part.EXTENSION;
    }

    private static void placeCell(ServerLevel level, Edit edit) {
        var target = edit.target();
        MapDecorStaticBlock.replaceStructureCell(level, edit.pos(), target.state(),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        var be = level.getBlockEntity(edit.pos());
        if (be != null && !target.data().isEmpty()) {
            be.load(target.data().copy());
            be.setChanged();
            level.sendBlockUpdated(edit.pos(),target.state(),target.state(),Block.UPDATE_CLIENTS);
        }
    }

    private FarmhouseFloorPlan() {}
}
