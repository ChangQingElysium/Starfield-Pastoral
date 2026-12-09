package com.stardew.craft.entity.npc;

import com.stardew.craft.port.PortLevels;
import com.stardew.craft.desert.DesertConstants;
import com.stardew.craft.festival.FestivalMapOverlayManager;
import com.stardew.craft.festival.desert.DesertFestivalService;
import com.stardew.craft.gingerisland.GingerIslandBlocks;
import com.stardew.craft.templates.MaterialTemplateBlock;
import com.stardew.craft.templates.TemplateShape;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Set;

/**
 * Custom WalkNodeEvaluator that assigns higher traversal cost to "off-road"
 * blocks, making NPCs strongly prefer roads, paths, planks and other
 * constructed surfaces — just like Stardew Valley originals.
 *
 * <p>Yellow dirt is the preferred Stardew road surface, other road/paved blocks
 * are still cheap, and ordinary terrain is expensive.
 * This causes the A* inside vanilla PathFinder to strongly prefer road nodes
 * when a road path exists, while still allowing off-road navigation when
 * no road is available.</p>
 */
public class NpcNodeEvaluator extends WalkNodeEvaluator {
    private static final double TRAFFIC_SCAN_RADIUS = 12.0D;
    private static final double TRAFFIC_PERSONAL_SPACE = 0.35D;
    private static final float TRAFFIC_COST_PER_ACTOR = 8.0F;
    private static final float MAX_TRAFFIC_COST = 32.0F;
    com.stardew.craft.npc.runtime.NpcSquareArea squareArea;
    private record Failure(float cost, long expiresAt) {}
    private final java.util.LinkedHashMap<BlockPos, Failure> failures = new java.util.LinkedHashMap<>();
    private boolean desertMarketGround;
    private List<AABB> trafficBodies = List.of();

    /*
     * One A* search runs synchronously on the server thread against a fixed region, so a cell's
     * floor height and body clearance cannot change mid-search. A cell is offered as the neighbour
     * of up to eight parents and each edge check reads both ends, so remember them per search.
     */
    private final SearchCellPages searchFloors = new SearchCellPages();
    private final SearchCellPages searchClearance = new SearchCellPages();
    private boolean searching;
    /**
     * Collision cells read by this search. Within one synchronous search the world and the NPC are fixed, so a
     * cell's collision state and shape for this NPC cannot change; the swept and standing boxes of neighbouring
     * edges and nodes overlap, and each box query used to re-read every cell around it.
     */
    private final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<CollisionCell[]> searchCells = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();
    /** The 8x8x8 page of {@link #searchCells} read last: a box query reads adjacent cells, mostly in one page. */
    private long lastCellPageKey;
    private CollisionCell[] lastCellPage;
    private net.minecraft.world.phys.shapes.CollisionContext searchCollisionContext;
    private final SearchCellPages searchPathTypes = new SearchCellPages();
    private final SearchCellPages searchNeighbourVerdicts = new SearchCellPages();
    private final SearchCellPages searchPassableProps = new SearchCellPages();
    /**
     * Extra cost per node whose body passes through a prop the NPC's own collision ignores (Joja shelves, rural
     * fences, map counters). Schedule maps block NPCs at shelves and fences; the prop stays passable only so an
     * authored point behind a counter remains reachable when no aisle leads there.
     */
    private static final float PROP_PASS_COST = 8.0F;
    private static final Object NO_VERDICT = new Object();
    private final BlockPos.MutableBlockPos neighbourPos = new BlockPos.MutableBlockPos();
    private static final CollisionCell NO_CHUNK = new CollisionCell(null);
    public static final boolean VERIFY_COLLISION_MEMO = System.getenv("STARDEWCRAFT_VERIFY_NPC_COLLISION_MEMO") != null;
    public static final java.util.concurrent.atomic.AtomicLong COLLISION_MEMO_CHECKS = new java.util.concurrent.atomic.AtomicLong();
    public static final java.util.concurrent.atomic.AtomicLong COLLISION_MEMO_MISMATCHES = new java.util.concurrent.atomic.AtomicLong();

    private static final class CollisionCell {
        final BlockState state;
        net.minecraft.world.phys.shapes.VoxelShape shape;

        CollisionCell(BlockState state) {
            this.state = state;
        }
    }

    @Override
    public void prepare(PathNavigationRegion region, Mob mob) {
        super.prepare(region, mob);
        searchFloors.clear();
        searchClearance.clear();
        searchCells.clear();
        lastCellPage = null;
        searchPathTypes.clear();
        searchNeighbourVerdicts.clear();
        searchPassableProps.clear();
        searchCollisionContext = null;
        searching = true;
        // At the desert market the sand itself is the pedestrian surface.
        // Pricing it as off-road makes the wooden stall counters attractive shortcuts.
        desertMarketGround = DesertConstants.isInDesertRegion(mob.blockPosition())
                && mob.level() instanceof ServerLevel server
                && FestivalMapOverlayManager.isApplied(server, DesertFestivalService.FESTIVAL_ID);
        // Snapshot nearby actors once per A* search. NPCs are dynamic soft obstacles:
        // prefer an open aisle when one exists, but never declare a one-tile doorway
        // permanently unreachable just because another NPC is passing through it.
        trafficBodies = mob.level().getEntitiesOfClass(
                StardewNpcEntity.class,
                mob.getBoundingBox().inflate(TRAFFIC_SCAN_RADIUS, 2.0D, TRAFFIC_SCAN_RADIUS),
                other -> other != mob && other.isAlive() && other.isPushable())
            .stream()
            .map(other -> other.getBoundingBox().inflate(TRAFFIC_PERSONAL_SPACE, 0.0D, TRAFFIC_PERSONAL_SPACE))
            .toList();
    }

    @Override
    public void done() {
        searching = false;
        searchFloors.clear();
        searchClearance.clear();
        searchCells.clear();
        lastCellPage = null;
        searchPathTypes.clear();
        searchNeighbourVerdicts.clear();
        searchPassableProps.clear();
        searchCollisionContext = null;
        trafficBodies = List.of();
        super.done();
    }

    void penalize(BlockPos pos, long now) {
        failures.entrySet().removeIf(entry -> entry.getValue().expiresAt <= now);
        Failure previous = failures.get(pos);
        failures.put(pos.immutable(), new Failure(Math.min(48, previous == null ? 12 : previous.cost + 12), now + 200));
        if (failures.size() > 32) failures.remove(failures.keySet().iterator().next());
    }

    // PORT(1.20.1): 1.21 getPathType(PathfindingContext, x, y, z) is 1.20.1 getBlockPathType(BlockGetter, x, y, z).
    @Override
    public BlockPathTypes getBlockPathType(BlockGetter context, int x, int y, int z) {
        // A cell is classified for every node whose body covers it and again by getPathTypeOfMob's
        // open-cell check; each classification reads up to 24 neighbours. Fixed within one search.
        if (!searching || context != this.level) return computePathType(context, x, y, z);
        BlockPathTypes type = (BlockPathTypes) searchPathTypes.get(x, y, z);
        if (type == null) {
            type = computePathType(context, x, y, z);
            searchPathTypes.put(x, y, z, type);
            if (VERIFY_COLLISION_MEMO) {
                COLLISION_MEMO_CHECKS.incrementAndGet();
                BlockPathTypes plain = adjustPathType(context, x, y, z, super.getBlockPathType(context, x, y, z));
                if (plain != type && COLLISION_MEMO_MISMATCHES.incrementAndGet() <= 20) {
                    org.slf4j.LoggerFactory.getLogger(NpcNodeEvaluator.class).error("NPC neighbour memo mismatch at {} {} {} for {}", x, y, z, this.mob);
                }
            }
        } else if (VERIFY_COLLISION_MEMO) {
            COLLISION_MEMO_CHECKS.incrementAndGet();
            if (type != computePathType(context, x, y, z) && COLLISION_MEMO_MISMATCHES.incrementAndGet() <= 20) {
                org.slf4j.LoggerFactory.getLogger(NpcNodeEvaluator.class).error("NPC path type memo mismatch at {} {} {} for {}", x, y, z, this.mob);
            }
        }
        return type;
    }

    // PORT(1.20.1): no PathfindingContext type cache, so the 1.21 neighbour-verdict memo is not ported; each cell's
    // final type is still remembered for the search in getBlockPathType.
    private BlockPathTypes computePathType(BlockGetter context, int x, int y, int z) {
        BlockPathTypes type = super.getBlockPathType(context, x, y, z);
        return adjustPathType(context, x, y, z, type);
    }

    private BlockPathTypes adjustPathType(BlockGetter context, int x, int y, int z, BlockPathTypes type) {
        BlockGetter level = context;
        if (isNpcOnlyPassable(level, x, y, z)) {
            // The NPC's body passes through this prop, so its cell is space above whatever lies below it.
            // Classifying it as solid made A* stand the NPC on the prop's top, a floor its physics never meets.
            if (isNpcOnlyPassable(level, x, y - 1, z)) return BlockPathTypes.OPEN;
            return switch (getBlockPathTypeRaw(context, new BlockPos(x, y - 1, z))) {
                case OPEN, WATER, LAVA, WALKABLE -> BlockPathTypes.OPEN;
                default -> BlockPathTypes.WALKABLE;
            };
        }
        if (type == BlockPathTypes.WALKABLE && isNpcOnlyPassable(level, x, y - 1, z)) return BlockPathTypes.OPEN;
        if (type == BlockPathTypes.BLOCKED && Double.isFinite(floorCoverSurface(context, new BlockPos(x, y, z)))) {
            return BlockPathTypes.WALKABLE;
        }
        if (type == BlockPathTypes.FENCE && level.getBlockState(new BlockPos(x,y,z)).getBlock()
                instanceof net.minecraft.world.level.block.FenceGateBlock) {
            // The route executor can operate gates just like wooden doors. Do not
            // classify their closed 1.5-block collision as an impassable fence.
            return BlockPathTypes.DOOR_WOOD_CLOSED;
        }
        return type;
    }

    @Override
    protected double getFloorLevel(BlockPos pos) {
        if (!searching) return computeFloorLevel(pos);
        Object memo = searchFloors.get(pos.getX(), pos.getY(), pos.getZ());
        if (memo != null) return (Double) memo;
        double floor = computeFloorLevel(pos);
        searchFloors.put(pos.getX(), pos.getY(), pos.getZ(), floor);
        return floor;
    }

    private double computeFloorLevel(BlockPos pos) {
        // Nothing to stand on at the top of a prop this NPC walks through: the floor is the one beneath it.
        for (int depth = 0; depth < 4 && isNpcOnlyPassable(this.level, pos.getX(), pos.getY() - 1, pos.getZ()); depth++) {
            pos = pos.below();
        }
        double mat = floorCoverSurface(this.level, pos);
        return Double.isNaN(mat) ? super.getFloorLevel(pos) : mat;
    }

    static double floorCoverSurface(BlockGetter level, BlockPos pos) {
        var state = level.getBlockState(pos);
        boolean lowerTemplateSlab = state.getBlock() instanceof MaterialTemplateBlock template
                && template.templateShape() == TemplateShape.SLAB
                && !state.getValue(MaterialTemplateBlock.FLIPPED)
                && state.getFluidState().isEmpty();
        if ((state.is(net.minecraft.tags.BlockTags.WOOL_CARPETS) || lowerTemplateSlab)
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP)) {
            return pos.getY() + state.getCollisionShape(level, pos).max(net.minecraft.core.Direction.Axis.Y);
        }
        return GingerIslandBlocks.matSurface(level, pos);
    }

    private static final float YELLOW_DIRT_COST = 0.0F;
    private static final float ROAD_COST = 1.0F;
    private static final float OFF_ROAD_COST = 6.0F;

    /**
     * Set of vanilla blocks considered "road" or "paved" surfaces.
     * NPCs will strongly prefer walking on these.
     */
    private static final Set<Block> ROAD_BLOCKS = Set.of(
        // Vanilla paths
        Blocks.DIRT_PATH,
        // Coarse dirt
        Blocks.COARSE_DIRT,
        // Cobblestone roads
        Blocks.COBBLESTONE, Blocks.COBBLESTONE_SLAB, Blocks.COBBLESTONE_STAIRS,
        Blocks.MOSSY_COBBLESTONE, Blocks.MOSSY_COBBLESTONE_SLAB, Blocks.MOSSY_COBBLESTONE_STAIRS,
        // Stone roads
        Blocks.STONE, Blocks.STONE_SLAB, Blocks.STONE_STAIRS,
        Blocks.SMOOTH_STONE, Blocks.SMOOTH_STONE_SLAB,
        Blocks.STONE_BRICKS, Blocks.STONE_BRICK_SLAB, Blocks.STONE_BRICK_STAIRS,
        Blocks.MOSSY_STONE_BRICKS, Blocks.MOSSY_STONE_BRICK_SLAB, Blocks.MOSSY_STONE_BRICK_STAIRS,
        // Wooden bridges/walkways
        Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.BIRCH_PLANKS,
        Blocks.JUNGLE_PLANKS, Blocks.ACACIA_PLANKS, Blocks.DARK_OAK_PLANKS,
        Blocks.MANGROVE_PLANKS, Blocks.CHERRY_PLANKS, Blocks.BAMBOO_PLANKS,
        Blocks.OAK_SLAB, Blocks.SPRUCE_SLAB, Blocks.BIRCH_SLAB,
        Blocks.JUNGLE_SLAB, Blocks.JUNGLE_STAIRS,
        Blocks.DARK_OAK_SLAB, Blocks.DARK_OAK_STAIRS,
        Blocks.OAK_STAIRS, Blocks.SPRUCE_STAIRS, Blocks.BIRCH_STAIRS,
        // Bricks
        Blocks.BRICKS, Blocks.BRICK_SLAB, Blocks.BRICK_STAIRS,
        // Gravel paths
        Blocks.GRAVEL,
        // Sandstone
        Blocks.SANDSTONE, Blocks.SANDSTONE_SLAB, Blocks.SANDSTONE_STAIRS,
        Blocks.SMOOTH_SANDSTONE, Blocks.SMOOTH_SANDSTONE_SLAB, Blocks.SMOOTH_SANDSTONE_STAIRS,
        // Deepslate
        Blocks.DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICK_SLAB, Blocks.DEEPSLATE_BRICK_STAIRS,
        Blocks.DEEPSLATE_TILES, Blocks.DEEPSLATE_TILE_SLAB, Blocks.DEEPSLATE_TILE_STAIRS,
        // Polished variants
        Blocks.POLISHED_ANDESITE, Blocks.POLISHED_ANDESITE_SLAB, Blocks.POLISHED_ANDESITE_STAIRS,
        Blocks.POLISHED_DIORITE, Blocks.POLISHED_DIORITE_SLAB, Blocks.POLISHED_DIORITE_STAIRS,
        Blocks.POLISHED_GRANITE, Blocks.POLISHED_GRANITE_SLAB, Blocks.POLISHED_GRANITE_STAIRS,
        // Misc
        Blocks.SMOOTH_QUARTZ, Blocks.SMOOTH_QUARTZ_SLAB, Blocks.SMOOTH_QUARTZ_STAIRS
    );

    @Override
    public int getNeighbors(@javax.annotation.Nonnull Node[] buffer, @javax.annotation.Nonnull Node node) {
        int count = super.getNeighbors(buffer, node);
        if (this.level == null) return count; // PORT(1.20.1): 1.21 this.level is NodeEvaluator#level

        BlockGetter level = this.level;
        int accepted = 0;
        // The NPC does not move during a search: its fixed interior is read once per expansion, on first need.
        String mobInterior = null;
        for (int i = 0; i < count; i++) {
            Node neighbor = buffer[i];
            if(squareArea!=null){
                if(!squareArea.contains(new net.minecraft.world.phys.Vec3(neighbor.x+.5,
                        getFloorLevel(new BlockPos(neighbor.x,neighbor.y,neighbor.z)),neighbor.z+.5),this.mob.getBbWidth()/2.))continue;
                if(mobInterior==null)mobInterior=com.stardew.craft.interior.InteriorRegionRegistry.fixedInteriorIdAt(this.mob.blockPosition());
                if(!mobInterior.equals(com.stardew.craft.interior.InteriorRegionRegistry.fixedInteriorIdAt(new BlockPos(neighbor.x,neighbor.y,neighbor.z))))continue;
            }
            // WalkNodeEvaluator may offer a diagonal between two individually valid
            // cells even though the NPC's body clips the inside corner between them.
            // That produced valid-looking saloon paths which the move controller could
            // never physically follow. Reject only the clipped edge so A* can choose
            // the adjacent cardinal cell and round the corner normally.
            if (!hasClearHorizontalEdge(node, neighbor)) continue;
            // Vanilla accepts a one-block jump even with a 0.6 step height. Reject
            // that edge, not the cached node: the same node may have a level approach.
            if (!canStepBetween(node, neighbor)) continue;
            if (neighbor.type == BlockPathTypes.WATER || neighbor.type == BlockPathTypes.LAVA
                    || neighbor.type == BlockPathTypes.WATER_BORDER && !hasDryBankSupport(level, neighbor)) {
                neighbor.costMalus = -1.0F;
                continue;
            }
            if (neighbor.type != BlockPathTypes.DOOR_WOOD_CLOSED && neighbor.type != BlockPathTypes.WALKABLE_DOOR
                    && !hasNpcClearance(neighbor)) {
                neighbor.costMalus = -1.0F;
                continue;
            }
            if (neighbor.type != BlockPathTypes.WALKABLE
                && neighbor.type != BlockPathTypes.WALKABLE_DOOR
                && neighbor.type != BlockPathTypes.DOOR_OPEN
                && neighbor.type != BlockPathTypes.DOOR_WOOD_CLOSED) {
                buffer[accepted++] = neighbor;
                continue;
            }

            // The surface block is the one directly below the node's feet
            BlockPos surfacePos = new BlockPos(neighbor.x, neighbor.y - 1, neighbor.z);
            BlockState surface = level.getBlockState(surfacePos);
            Block surfaceBlock = surface.getBlock();

            // SET costMalus (idempotent), NOT +=.
            // Nodes are cached by position in PathFinder — the same Node object
            // is returned as a neighbor of multiple parent nodes. Using += would
            // accumulate the penalty each time, inflating cost to infinity and
            // making the pathfinder give up.
            // Stardew's schedule A* ranks stone paths ahead of dirt and grass. The town's
            // laid stone (town_paving, its stairs, plaza bricks, pale paving) is that stone.
            if (isYellowDirt(surfaceBlock) || isTownPaving(surfaceBlock)) {
                neighbor.costMalus = YELLOW_DIRT_COST;
            } else if (isRoadBlock(surfaceBlock) || desertMarketGround && surfaceBlock == Blocks.SAND) {
                neighbor.costMalus = ROAD_COST;
            } else {
                neighbor.costMalus = OFF_ROAD_COST;
            }
            Failure failure = failures.get(new BlockPos(neighbor.x, neighbor.y, neighbor.z));
            if (failure != null && failure.expiresAt > this.mob.level().getGameTime()) {
                // Finite cost: still usable when this is the only exit. Never accumulate
                // on cached Nodes across visits, and never change another NPC's costs.
                neighbor.costMalus += failure.cost;
            }
            if (isNpcOnlyPassable(level, neighbor.x, neighbor.y, neighbor.z)
                    || isNpcOnlyPassable(level, neighbor.x, neighbor.y + 1, neighbor.z)) {
                neighbor.costMalus += PROP_PASS_COST;
            }
            neighbor.costMalus += trafficCost(neighbor);
            buffer[accepted++] = neighbor;
        }
        return accepted;
    }

    private static boolean hasDryBankSupport(BlockGetter level, Node node) {
        var feet = new BlockPos(node.x, node.y, node.z);
        var floor = feet.below();
        // WATER_BORDER includes dry ground when the water is even a block lower.
        // Use it only on a complete dry surface, with the usual body clearance.
        return level.getFluidState(feet).isEmpty() && level.getFluidState(floor).isEmpty()
                && level.getBlockState(floor).isCollisionShapeFullBlock(level, floor);
    }

    /**
     * A prop which plain collision (what WalkNodeEvaluator reads) treats as solid but which this NPC's own
     * collision ignores. Doors and gates keep their door path types; rugs and other floor covers stay floors.
     */
    private boolean isNpcOnlyPassable(BlockGetter level, int x, int y, int z) {
        if (this.mob == null) return false;
        if (!searching) return computeNpcOnlyPassable(level, new BlockPos(x, y, z));
        Object memo = searchPassableProps.get(x, y, z);
        if (memo != null) return (Boolean) memo;
        boolean passable = computeNpcOnlyPassable(level, new BlockPos(x, y, z));
        searchPassableProps.put(x, y, z, passable);
        return passable;
    }

    private boolean computeNpcOnlyPassable(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) return false;
        Block block = state.getBlock();
        if (block instanceof net.minecraft.world.level.block.DoorBlock
                || block instanceof net.minecraft.world.level.block.FenceGateBlock
                || block instanceof net.minecraft.world.level.block.TrapDoorBlock) return false;
        var plain = state.getCollisionShape(level, pos);
        if (plain.isEmpty() || plain.max(net.minecraft.core.Direction.Axis.Y) <= 0.1875D) return false;
        var context = searchCollisionContext != null ? searchCollisionContext
                : net.minecraft.world.phys.shapes.CollisionContext.of(this.mob);
        if (searching) searchCollisionContext = context;
        return state.getCollisionShape(level, pos, context).isEmpty();
    }

    private boolean hasNpcClearance(Node node) {
        if (this.mob == null) return true;
        if (!searching) return computeNpcClearance(node);
        Object memo = searchClearance.get(node.x, node.y, node.z);
        if (memo != null) return (Boolean) memo;
        boolean clear = computeNpcClearance(node);
        searchClearance.put(node.x, node.y, node.z, clear);
        return clear;
    }

    private boolean computeNpcClearance(Node node) {
        double halfWidth = this.mob.getBbWidth() * 0.5D;
        double x = node.x + 0.5D;
        double z = node.z + 0.5D;
        double feetY = getFloorLevel(new BlockPos(node.x, node.y, node.z));
        AABB box = new AABB(
            x - halfWidth,
            feetY,
            z - halfWidth,
            x + halfWidth,
            feetY + this.mob.getBbHeight(),
            z + halfWidth
        ).deflate(1.0E-7D);
        // Entity occupancy is transient and must not erase the only route through
        // a doorway. Physical NPC collision and the finite traffic cost below own
        // crowd handling; this check is strictly architectural clearance.
        return noBlockCollision(box);
    }

    private float trafficCost(Node node) {
        if (trafficBodies.isEmpty() || this.mob == null) return 0.0F;
        double halfWidth = this.mob.getBbWidth() * 0.5D;
        double x = node.x + 0.5D;
        double z = node.z + 0.5D;
        double feetY = getFloorLevel(new BlockPos(node.x, node.y, node.z));
        AABB body = new AABB(
            x - halfWidth,
            feetY,
            z - halfWidth,
            x + halfWidth,
            feetY + this.mob.getBbHeight(),
            z + halfWidth
        ).deflate(1.0E-7D);
        float cost = 0.0F;
        for (AABB occupied : trafficBodies) {
            if (body.intersects(occupied)) {
                cost = Math.min(MAX_TRAFFIC_COST, cost + TRAFFIC_COST_PER_ACTOR);
            }
        }
        return cost;
    }

    private boolean hasClearHorizontalEdge(Node from, Node to) {
        if (this.mob == null || from.x == to.x || from.z == to.z) return true;
        double fromFloor = getFloorLevel(new BlockPos(from.x, from.y, from.z));
        double toFloor = getFloorLevel(new BlockPos(to.x, to.y, to.z));
        // A diagonal rise can clip both a stair/furniture edge and its neighbour.
        // Use the cardinal riser nodes so physical stepping follows the same edges.
        if (Math.abs(fromFloor - toFloor) > 0.05D) return false;

        double halfWidth = this.mob.getBbWidth() * 0.5D;
        AABB body = new AABB(
            from.x + 0.5D - halfWidth,
            fromFloor,
            from.z + 0.5D - halfWidth,
            from.x + 0.5D + halfWidth,
            fromFloor + this.mob.getBbHeight(),
            from.z + 0.5D + halfWidth
        ).deflate(1.0E-7D);
        return noBlockCollision(body.expandTowards(to.x - from.x, 0.0D, to.z - from.z));
    }

    /** Level#noBlockCollision for this NPC, reading each cell's collision once per search. */
    private boolean noBlockCollision(AABB box) {
        var level = this.mob.level();
        if (!searching) return PortLevels.noBlockCollision(level, this.mob, box);
        boolean clear = memoNoBlockCollision(level, box);
        if (VERIFY_COLLISION_MEMO) {
            COLLISION_MEMO_CHECKS.incrementAndGet();
            if (clear != PortLevels.noBlockCollision(level, this.mob, box) && COLLISION_MEMO_MISMATCHES.incrementAndGet() <= 20) {
                org.slf4j.LoggerFactory.getLogger(NpcNodeEvaluator.class).error("NPC collision memo mismatch at {} for {}", box, this.mob);
            }
        }
        return clear;
    }

    // Same cells, edge rules and shape tests as BlockCollisions#computeNext, which Level#noBlockCollision
    // walks until it meets a non-empty shape.
    private boolean memoNoBlockCollision(net.minecraft.world.level.Level level, AABB box) {
        if (searchCollisionContext == null) searchCollisionContext = net.minecraft.world.phys.shapes.CollisionContext.of(this.mob);
        int minX = net.minecraft.util.Mth.floor(box.minX - 1.0E-7D) - 1;
        int maxX = net.minecraft.util.Mth.floor(box.maxX + 1.0E-7D) + 1;
        int minY = net.minecraft.util.Mth.floor(box.minY - 1.0E-7D) - 1;
        int maxY = net.minecraft.util.Mth.floor(box.maxY + 1.0E-7D) + 1;
        int minZ = net.minecraft.util.Mth.floor(box.minZ - 1.0E-7D) - 1;
        int maxZ = net.minecraft.util.Mth.floor(box.maxZ + 1.0E-7D) + 1;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        net.minecraft.world.phys.shapes.VoxelShape bodyShape = null;
        for (int z = minZ; z <= maxZ; z++) {
            for (int y = minY; y <= maxY; y++) {
                for (int x = minX; x <= maxX; x++) {
                    int edges = (x == minX || x == maxX ? 1 : 0) + (y == minY || y == maxY ? 1 : 0) + (z == minZ || z == maxZ ? 1 : 0);
                    if (edges == 3) continue;
                    pos.set(x, y, z);
                    CollisionCell cell = collisionCell(level, pos);
                    if (cell == NO_CHUNK) continue;
                    BlockState state = cell.state;
                    if (edges == 1 && !state.hasLargeCollisionShape()) continue;
                    if (edges == 2 && !state.is(Blocks.MOVING_PISTON)) continue;
                    var shape = cell.shape;
                    if (shape == null) shape = cell.shape = state.getCollisionShape(level, pos, searchCollisionContext);
                    if (shape == net.minecraft.world.phys.shapes.Shapes.block()) {
                        if (box.intersects(x, y, z, x + 1.0D, y + 1.0D, z + 1.0D)) return false;
                    } else {
                        var moved = shape.move(x, y, z);
                        if (moved.isEmpty()) continue;
                        if (bodyShape == null) bodyShape = net.minecraft.world.phys.shapes.Shapes.create(box);
                        if (net.minecraft.world.phys.shapes.Shapes.joinIsNotEmpty(moved, bodyShape,
                                net.minecraft.world.phys.shapes.BooleanOp.AND)) return false;
                    }
                }
            }
        }
        return true;
    }

    private CollisionCell collisionCell(net.minecraft.world.level.Level level, BlockPos.MutableBlockPos pos) {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ();
        long pageKey = BlockPos.asLong(x >> 3, y >> 3, z >> 3);
        CollisionCell[] page = lastCellPage;
        if (page == null || pageKey != lastCellPageKey) {
            page = searchCells.get(pageKey);
            if (page == null) {
                page = new CollisionCell[512];
                searchCells.put(pageKey, page);
            }
            lastCellPage = page;
            lastCellPageKey = pageKey;
        }
        int index = ((x & 7) << 6) | ((y & 7) << 3) | (z & 7);
        CollisionCell cell = page[index];
        if (cell != null) return cell;
        BlockGetter chunk = level.getChunkForCollisions(x >> 4, z >> 4);
        cell = chunk == null ? NO_CHUNK : new CollisionCell(com.stardew.craft.world.CollisionStateOverrides.apply(
                chunk.getBlockState(pos), pos, searchCollisionContext));
        page[index] = cell;
        return cell;
    }

    private boolean canStepBetween(Node from, Node to) {
        if (this.mob == null) return true;
        double rise = getFloorLevel(new BlockPos(to.x, to.y, to.z))
            - getFloorLevel(new BlockPos(from.x, from.y, from.z));
        if (rise <= this.mob.maxUpStep() + 1.0E-7D) return true;
        // The node is at the stair's top, but entering from its low side crosses
        // two half-block risers. A full block or the stair's high side needs a jump.
        var surface = this.level.getBlockState(new BlockPos(to.x, to.y - 1, to.z));
        if (!(surface.getBlock() instanceof StairBlock) || surface.getValue(StairBlock.HALF) != Half.BOTTOM
                || this.mob.maxUpStep() < 0.5F || rise > 1.0D + 1.0E-7D) return false;
        var uphill = surface.getValue(StairBlock.FACING);
        return to.x - from.x == uphill.getStepX() && to.z - from.z == uphill.getStepZ();
    }

    /**
     * Check if a block is considered a "road" surface.
     * Road blocks get no extra malus; off-road blocks get penalized.
     */
    private static boolean isRoadBlock(Block block) {
        if (ROAD_BLOCKS.contains(block) || block instanceof com.stardew.craft.block.terrain.AsphaltRoadBlock) return true;
        // Mod blocks (resolved at runtime to avoid class-load ordering issues)
        if (isYellowDirt(block)) return true;
        return false;
    }

    private static boolean isTownPaving(Block block) {
        return block instanceof com.stardew.craft.block.terrain.TownPavingBlock
                || block instanceof com.stardew.craft.block.terrain.PalePavingBlock
                || block == com.stardew.craft.block.ModBlocks.TOWN_PAVING_STAIRS.get();
    }

    private static boolean isYellowDirt(Block block) {
        return (block == com.stardew.craft.block.ModBlocks.YELLOW_DIRT.get() || block == com.stardew.craft.block.ModBlocks.DIRT.get());
    }
}
