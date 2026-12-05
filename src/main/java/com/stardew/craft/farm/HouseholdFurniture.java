package com.stardew.craft.farm;

import com.stardew.craft.port.PortItemData;
import com.stardew.craft.block.decor.BedDecorBlock;
import com.stardew.craft.block.decor.CarpetDecorBlock;
import com.stardew.craft.block.decor.DaylightWindowBlock;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.decor.MapDecorWallStaticBlock;
import com.stardew.craft.core.ModTags;
import com.stardew.craft.entity.decor.CarpetEntity;
import com.stardew.craft.util.StardewDeterministicRandom;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import com.stardew.craft.shop.RobinFurnitureStock;
import com.stardew.craft.port.net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import com.stardew.craft.port.net.minecraft.world.item.component.BlockItemStateProperties;
import java.util.LinkedHashMap;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** NPC.marriageDuties draws one furnishing, including ones beside which the spouse cannot stand. */
public final class HouseholdFurniture {
    private HouseholdFurniture() {}

    private static boolean root(BlockState state) {
        return state.is(ModTags.Blocks.FURNITURE) && (!state.hasProperty(MapDecorStaticBlock.PART)
                || state.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.MAIN);
    }

    private static AABB bounds(ServerLevel level, SpouseResidence home) {
        var homes = FarmhouseUpgrades.get(level.getServer());
        var cabin = home.cabin();
        var local = CabinRoom.bounds(BlockPos.ZERO, cabin == null ? homes.layout(home.id()) : cabin.tier(),
                cabin == null ? homes.renovations(home.id()) : cabin.flags(), !home.installed(level).isEmpty());
        return AABB.of(net.minecraft.world.level.levelgen.structure.BoundingBox.fromCorners(home.position(local.min()), home.position(local.maxInclusive())));
    }

    private static ArrayList<BlockPos> pieces(ServerLevel level, AABB bounds) {
        var pieces = new ArrayList<BlockPos>();
        var first = new ChunkPos(BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ));
        var last = new ChunkPos(BlockPos.containing(bounds.maxX - 1, bounds.maxY - 1, bounds.maxZ - 1));
        ChunkPos.rangeClosed(first, last).forEach(chunk -> level.getChunk(chunk.x, chunk.z).findBlocks(
                HouseholdFurniture::root, (pos, state) -> {
                    if (bounds.contains(pos.getCenter()) && !FarmhouseInterior.protects(level, pos)) pieces.add(pos.immutable());
                }));
        return pieces;
    }

    public static BlockPos pickStandingSpot(ServerLevel level, SpouseResidence home, StardewDeterministicRandom random) {
        var bounds = bounds(level, home);
        var pieces = pieces(level, bounds);
        int count = pieces.size() + level.getEntitiesOfClass(CarpetEntity.class, bounds).size();
        if (count == 0) return null;
        int chosen = random.nextInt(count);
        if (chosen >= pieces.size()) return null;
        var root = pieces.get(chosen);
        var state = level.getBlockState(root);
        if (state.getBlock() instanceof BedDecorBlock || state.getBlock() instanceof CarpetDecorBlock
                || state.is(ModTags.Blocks.WALL_DECOR) || state.getBlock() instanceof MapDecorWallStaticBlock) return null;
        var feet = root.relative(home.interiorFacing(Direction.WEST));
        return canStand(level, home, feet) ? home.localPosition(feet) : null;
    }

    private static final class WindowOrder extends SavedData {
        // The source uses the furniture list's insertion order, including after removal and replacement.
        final LinkedHashMap<Long, Long> ranks = new LinkedHashMap<>();
        long next;

        static WindowOrder get(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(com.stardew.craft.port.PortSavedData.loader(new com.stardew.craft.port.PortSavedData.Factory<>(WindowOrder::new, WindowOrder::load)), com.stardew.craft.port.PortSavedData.constructor(new com.stardew.craft.port.PortSavedData.Factory<>(WindowOrder::new, WindowOrder::load)), "stardew_window_order");
        }

        static WindowOrder load(CompoundTag tag, HolderLookup.Provider registries) {
            var order = new WindowOrder();
            for (long pos : tag.getLongArray("Windows")) order.ranks.put(pos, order.next++);
            return order;
        }

        @Override public CompoundTag save(CompoundTag tag) { net.minecraft.core.HolderLookup.Provider registries = com.stardew.craft.port.PortRegistries.lookup();
            tag.putLongArray("Windows", ranks.keySet().stream().mapToLong(Long::longValue).toArray());
            return tag;
        }
    }

    public static void windowPlaced(ServerLevel level, BlockPos pos) {
        var order = WindowOrder.get(level);
        if (!order.ranks.containsKey(pos.asLong())) {
            order.ranks.put(pos.asLong(), order.next++);
            order.setDirty();
        }
    }

    public static void windowRemoved(ServerLevel level, BlockPos pos) {
        var order = WindowOrder.get(level);
        if (order.ranks.remove(pos.asLong()) != null) order.setDirty();
    }

    public record WindowSpot(BlockPos local, Direction localFacing) {}

    public static WindowSpot rainWindow(ServerLevel level, SpouseResidence home) {
        var windows = pieces(level, bounds(level, home));
        windows.removeIf(pos -> {
            var state = level.getBlockState(pos);
            return !(state.getBlock() instanceof DaylightWindowBlock)
                    && !state.is(com.stardew.craft.gingerisland.GingerIslandBlocks.get("ginger_basic_window"));
        });
        var order = WindowOrder.get(level);
        // Earlier saves lack placement dates. Existing windows precede newly placed windows.
        windows.sort(Comparator.comparingLong(pos -> order.ranks.getOrDefault(pos.asLong(), -1L)));
        for (var pos : windows) {
            var state = level.getBlockState(pos);
            var front = state.getValue(MapDecorStaticBlock.FACING);
            var feet = pos.relative(front);
            // A porthole can hang above eye level. Stop at the floor of this storey.
            for (int down = 0; down < 3 && !home.hasChildFloor(level, feet); down++) feet = feet.below();
            if (!canStand(level, home, feet)) continue;
            var local = home.localPosition(feet);
            var towardWindow = home.localPosition(feet.relative(front.getOpposite())).subtract(local);
            return new WindowSpot(local, Direction.fromDelta(towardWindow.getX(), 0, towardWindow.getZ()));
        }
        return null;
    }

    public record Decoration(BlockPos localSpot, int line) {}

    /** FarmHouse.getRandomOpenPointInHouse makes at most thirty map-wide draws. */
    private static BlockPos openPoint(ServerLevel level, SpouseResidence home, StardewDeterministicRandom random, int buffer) {
        var bounds = bounds(level, home);
        var columns = new HashMap<Long, List<BlockPos>>();
        FarmhouseInterior.floorLocations(level, home).sorted().forEach(feet ->
                columns.computeIfAbsent(ChunkPos.asLong(feet.getX(), feet.getZ()), ignored -> new ArrayList<>()).add(feet));
        for (int attempt = 0; attempt < 30; attempt++) {
            int x = (int)bounds.minX + random.nextInt((int)bounds.getXsize());
            int z = (int)bounds.minZ + random.nextInt((int)bounds.getZsize());
            var floors = columns.get(ChunkPos.asLong(x, z));
            if (floors == null) continue;
            var feet = floors.get(floors.size() == 1 ? 0 : random.nextInt(floors.size()));
            boolean clear = true;
            for (var tile : BlockPos.betweenClosed(feet.offset(-buffer,0,-buffer), feet.offset(buffer,0,buffer))) {
                if (!level.isEmptyBlock(tile) || !canStand(level, home, tile)) {
                    clear = false;
                    break;
                }
            }
            if (clear) return feet;
        }
        return null;
    }

    public static Decoration redecorate(ServerLevel level, SpouseResidence home, StardewDeterministicRandom random) {
        if (random.nextDouble() < .75) {
            var root = openPoint(level, home, random, 1);
            int source = switch (random.nextInt(3)) {
                case 0 -> 3 * random.nextInt(10);
                case 1 -> 1376 + random.nextInt(15);
                default -> 1391 + 2 * random.nextInt(6);
            };
            var item = RobinFurnitureStock.furnitureItem(source);
            if (root != null && item.getItem() instanceof BlockItem blockItem) {
                var facing = home.interiorFacing(Direction.SOUTH);
                var state = blockItem.getBlock().defaultBlockState();
                if (state.hasProperty(MapDecorStaticBlock.FACING)) state = state.setValue(MapDecorStaticBlock.FACING, facing);
                state = PortItemData.getOrDefault(item, DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).apply(state);
                var cells = state.getBlock() instanceof MapDecorStaticBlock decor ? decor.placementPositions(root,facing) : List.of(root);
                var footprint = new HashSet<BlockPos>();
                for (var cell : cells) footprint.add(new BlockPos(cell.getX(),root.getY(),cell.getZ()));
                var piece = new PennyBedroomLayout.Piece(root,state,cells);
                if (piece.fits(level,Set.of(),Set.of(),footprint,root.getY())) {
                    try {
                        piece.install(level);
                    } catch (IllegalStateException ex) {
                        // All cells were empty before this synchronous placement.
                        for (var cell : cells) {
                            if (level.getBlockState(cell).is(state.getBlock()))
                                MapDecorStaticBlock.replaceStructureCell(level, cell, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                                        net.minecraft.world.level.block.Block.UPDATE_ALL);
                        }
                        com.stardew.craft.StardewCraft.LOGGER.warn("Could not place spouse furniture {} at {}", source, root, ex);
                        return new Decoration(null, 4490);
                    }
                    return new Decoration(home.localPosition(root.relative(home.interiorFacing(Direction.WEST))), 4486);
                }
            }
            return new Decoration(null, 4490);
        }
        var point = openPoint(level, home, random, 0);
        if (point == null) return new Decoration(null, 0);
        var local = home.localPosition(point);
        // FarmHouse excludes isTileOnWall when choosing the point. GetWallpaperID on that
        // same tile therefore returns null; it does not fall back to the nearest wall.
        if (random.nextDouble() < .5) return new Decoration(local, 0);
        var changed = FarmhouseWalls.finishFloorAt(level, home, local, Integer.toString(random.nextInt(40)));
        return new Decoration(local, changed ? 4497 : 0);
    }

    private static boolean canStand(ServerLevel level, SpouseResidence home, BlockPos feet) {
        if (!home.hasChildFloor(level, feet) || !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP)
                || !level.getFluidState(feet).isEmpty()) return false;
        var body = new AABB(feet.getX() + .2, feet.getY() + .126, feet.getZ() + .2,
                feet.getX() + .8, feet.getY() + 1.8, feet.getZ() + .8);
        return !level.getBlockCollisions(null, body).iterator().hasNext()
                && level.getEntitiesOfClass(LivingEntity.class, body, entity -> !entity.isSpectator()).isEmpty();
    }
}
