package com.stardew.craft.npc.runtime;

import com.stardew.craft.entity.npc.StardewNpcEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Reuses a standing NPC's last block collision result while nothing it depends on can have changed.
 *
 * <p>A standing NPC still runs vanilla {@code Entity#collide} every tick for its gravity step, and
 * {@code Entity#checkSupportingBlock} after it. Both read only the block collision shapes around the body
 * (plus entity colliders and the world border, which are re-read live). The cache is used only when every
 * cell those queries visit has a shape fixed by its block state: vanilla blocks without a dynamic shape and
 * mod blocks whose classes do not override the shape methods. Any write to a chunk section that holds those
 * cells, or two cells around them, discards the record. Off unless {@code STARDEWCRAFT_NPC_REST_COLLISION=true};
 * {@code STARDEWCRAFT_VERIFY_NPC_REST_COLLISION=true} computes the real result as well and counts differences.
 */
public final class NpcRestCollision {
    private NpcRestCollision() {}

    public static final boolean VERIFY = flag("stardewcraft.verifyNpcRestCollision", "STARDEWCRAFT_VERIFY_NPC_REST_COLLISION");
    public static final boolean ENABLED = VERIFY || flag("stardewcraft.npcRestCollision", "STARDEWCRAFT_NPC_REST_COLLISION");
    public static final AtomicLong HITS = new AtomicLong();
    public static final AtomicLong MISSES = new AtomicLong();
    public static final AtomicLong MISMATCHES = new AtomicLong();
    public static final AtomicLong SUPPORT_SKIPS = new AtomicLong();
    public static final AtomicLong SUPPORT_MISMATCHES = new AtomicLong();
    public static final Map<String, AtomicLong> MISS_REASONS = new ConcurrentHashMap<>();
    private static <T> T miss(String reason, T value) {
        if (VERIFY) MISS_REASONS.computeIfAbsent(reason, key -> new AtomicLong()).incrementAndGet();
        return value;
    }
    /** Cells watched around a map prop: wider than any multi-cell piece's reach to its main cell. */
    private static final int PIECE_MARGIN = 16;
    private static final Map<Class<?>, Boolean> STATIC_CLASSES = new ConcurrentHashMap<>();
    /** Cells whose personal collision view changes over time for non-player movers (CollisionStateOverrides). */
    private static final AABB LANDSLIDE = new AABB(83, 81, -146, 85, 84, -144);

    private static boolean flag(String property, String env) {
        return "true".equalsIgnoreCase(System.getProperty(property, System.getenv().getOrDefault(env, "false")));
    }

    /** Implemented on LevelChunkSection: bumped on every block write and when its chunk unloads. */
    public interface SectionWrites {
        int stardewcraft$writes();
        void stardewcraft$invalidate();
    }

    public static final class Record {
        final Level level;
        final AABB box;
        final Vec3 movement;
        final Vec3 result;
        final SectionWrites[] sections;
        final int[] writes;
        boolean supportKnown;
        Optional<BlockPos> support = Optional.empty();
        /** The candidate served (or, when verifying, offered) by this tick's collide. */
        Vec3 candidate;

        Record(Level level, AABB box, Vec3 movement, Vec3 result, SectionWrites[] sections, int[] writes) {
            this.level = level;
            this.box = box;
            this.movement = movement;
            this.result = result;
            this.sections = sections;
            this.writes = writes;
        }
    }

    /** Entity#collide HEAD: the cached result, or null to run vanilla collision. */
    public static Vec3 lookup(StardewNpcEntity npc, Vec3 movement) {
        Record record = npc.restCollision;
        if (record != null) record.candidate = null;
        if (movement.x != 0.0D || movement.z != 0.0D || !(movement.y < 0.0D)) return miss("moving", null);
        if (record == null) return miss("no_record", null);
        if (record.level != npc.level() || !record.movement.equals(movement)) return miss("movement_changed", null);
        if (!record.box.equals(npc.getBoundingBox())) return miss("box_changed", null);
        if (npc.isPassenger() || npc.isVehicle()) return miss("riding", null);
        for (int i = 0; i < record.sections.length; i++) {
            if (record.sections[i].stardewcraft$writes() != record.writes[i]) return miss("section_write", null);
        }
        AABB swept = record.box.expandTowards(movement);
        if (!npc.level().getEntityCollisions(npc, swept).isEmpty()
                || npc.level().getWorldBorder().isInsideCloseToBorder(npc, swept)) return null;
        record.candidate = record.result;
        return record.result;
    }

    /** Entity#collide RETURN after a vanilla computation. */
    public static void afterCollide(StardewNpcEntity npc, Vec3 movement, Vec3 result) {
        Record previous = npc.restCollision;
        if (previous != null && previous.candidate != null) {
            // Verification: the vanilla result was computed although a cached one was available.
            HITS.incrementAndGet();
            if (!previous.candidate.equals(result) && MISMATCHES.incrementAndGet() <= 20) {
                com.stardew.craft.StardewCraft.LOGGER.error("NPC rest collision mismatch for {} at {}: cached {} real {}",
                        npc.getNpcId(), npc.position(), previous.candidate, result);
            }
            if (previous.candidate.equals(result)) return;
        }
        MISSES.incrementAndGet();
        npc.restCollision = record(npc, movement, result);
    }

    public static void served(StardewNpcEntity npc) {
        HITS.incrementAndGet();
    }

    private static Record record(StardewNpcEntity npc, Vec3 movement, Vec3 result) {
        if (movement.x != 0.0D || movement.z != 0.0D || !(movement.y < 0.0D) || npc.isPassenger() || npc.isVehicle()) return null;
        Level level = npc.level();
        AABB box = npc.getBoundingBox();
        AABB swept = box.expandTowards(movement);
        if (!level.getEntityCollisions(npc, swept).isEmpty() || level.getWorldBorder().isInsideCloseToBorder(npc, swept)) return miss("record_entities", null);
        // BlockCollisions visits these cells (one beyond the box on every side, for tall shapes).
        int minX = net.minecraft.util.Mth.floor(swept.minX - 1.0E-7D) - 1;
        int maxX = net.minecraft.util.Mth.floor(swept.maxX + 1.0E-7D) + 1;
        int minY = net.minecraft.util.Mth.floor(swept.minY - 1.0E-7D) - 1;
        int maxY = net.minecraft.util.Mth.floor(swept.maxY + 1.0E-7D) + 1;
        int minZ = net.minecraft.util.Mth.floor(swept.minZ - 1.0E-7D) - 1;
        int maxZ = net.minecraft.util.Mth.floor(swept.maxZ + 1.0E-7D) + 1;
        if (LANDSLIDE.intersects(minX - PIECE_MARGIN, minY - PIECE_MARGIN, minZ - PIECE_MARGIN,
                maxX + PIECE_MARGIN + 1, maxY + PIECE_MARGIN + 1, maxZ + PIECE_MARGIN + 1)) return null;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int margin = 2;
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockState cell = level.getBlockState(pos.set(x, y, z));
                    if (!staticShape(cell)) return miss("record_dynamic:" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(cell.getBlock()), null);
                    // A map prop's cell reads the other cells of its piece to find its main cell.
                    if (cell.getBlock() instanceof com.stardew.craft.block.decor.MapDecorStaticBlock) margin = PIECE_MARGIN;
                }
            }
        }
        // Shapes may read neighbours (connections, planters below a plant): watch two more cells around.
        int sx0 = (minX - margin) >> 4, sx1 = (maxX + margin) >> 4, sz0 = (minZ - margin) >> 4, sz1 = (maxZ + margin) >> 4;
        int sy0 = (minY - margin) >> 4, sy1 = (maxY + margin) >> 4;
        int count = (sx1 - sx0 + 1) * (sz1 - sz0 + 1) * (sy1 - sy0 + 1);
        SectionWrites[] sections = new SectionWrites[count];
        int[] writes = new int[count];
        int i = 0;
        for (int cx = sx0; cx <= sx1; cx++) {
            for (int cz = sz0; cz <= sz1; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz); // PORT(1.20.1): getChunkNow already returns LevelChunk
                if (chunk == null) return null;
                for (int sy = sy0; sy <= sy1; sy++) {
                    int index = chunk.getSectionIndexFromSectionY(sy);
                    if (index < 0 || index >= chunk.getSectionsCount()) return null;
                    SectionWrites section = (SectionWrites) (Object) chunk.getSection(index);
                    sections[i] = section;
                    writes[i++] = section.stardewcraft$writes();
                }
            }
        }
        return new Record(level, box, movement, result, sections, writes);
    }

    /** Entity#checkSupportingBlock: true when the call would set the fields to the values they already hold. */
    public static boolean canSkipSupport(StardewNpcEntity npc, boolean onGround, Vec3 movement, boolean onGroundNoBlocks) {
        Record record = npc.restCollision;
        return record != null && record.candidate != null && onGround && record.supportKnown && !onGroundNoBlocks
                && record.support.isPresent() && movement != null && record.result.equals(movement)
                && record.box.equals(npc.getBoundingBox()) && npc.mainSupportingBlockPos.equals(record.support);
    }

    public static void afterSupport(StardewNpcEntity npc, boolean onGround, Vec3 movement, Optional<BlockPos> before, boolean couldSkip) {
        Record record = npc.restCollision;
        if (record == null || !onGround || movement == null || !record.result.equals(movement) || !record.box.equals(npc.getBoundingBox())) return;
        if (couldSkip) {
            SUPPORT_SKIPS.incrementAndGet();
            if (!npc.mainSupportingBlockPos.equals(before) && SUPPORT_MISMATCHES.incrementAndGet() <= 20) {
                com.stardew.craft.StardewCraft.LOGGER.error("NPC rest support mismatch for {} at {}: cached {} real {}",
                        npc.getNpcId(), npc.position(), before, npc.mainSupportingBlockPos);
            }
        }
        record.supportKnown = true;
        record.support = npc.mainSupportingBlockPos;
    }

    static boolean staticShape(BlockState state) {
        if (state.isAir()) return true;
        Block block = state.getBlock();
        if (block.hasDynamicShape() && !(block instanceof com.stardew.craft.block.decor.MapDecorStaticBlock)
                && !AUDITED.contains(block.getClass())) return false;
        return STATIC_CLASSES.computeIfAbsent(block.getClass(), NpcRestCollision::classHasStaticShape);
    }

    /**
     * LiquidBlock offers its stable top only to movers whose canStandOnFluid accepts the fluid. Stardew NPCs
     * inherit LivingEntity's, which always answers false, so a liquid never collides with them.
     */
    private static final boolean NPC_SINKS_IN_FLUIDS = inheritsLivingFluidRule();

    private static boolean inheritsLivingFluidRule() {
        try {
            return StardewNpcEntity.class.getMethod("canStandOnFluid", net.minecraft.world.level.material.FluidState.class)
                    .getDeclaringClass() == net.minecraft.world.entity.LivingEntity.class;
        } catch (NoSuchMethodException missing) {
            return false;
        }
    }

    /**
     * Exact classes whose shape overrides were read: rugs have no collision for any Stardew NPC; the others
     * map their block state to a shape from fixed model data (tables by connections, sofas by facing and
     * connections, cooking pots by part and facing, thin wall decor and switches by facing and switch state;
     * berry bushes and park benches add the main cell of their own piece).
     */
    private static final java.util.Set<Class<?>> AUDITED = java.util.Set.of(
            com.stardew.craft.block.decor.CarpetDecorBlock.class,
            com.stardew.craft.block.decor.PaintedCarpetBlock.class,
            com.stardew.craft.block.utility.OakTableBlock.class,
            com.stardew.craft.block.utility.SofaBlock.class,
            com.stardew.craft.block.utility.CookingPotBlock.class,
            com.stardew.craft.block.decor.MapDecorWallThinBlock.class,
            com.stardew.craft.block.decor.MapDecorWallSwitchBlock.class,
            // Constant shapes: pier rope outline, storage furniture's full cell.
            com.stardew.craft.block.decor.PierRopeBlock.class,
            com.stardew.craft.block.utility.FurnitureStorageBlock.class,
            com.stardew.craft.block.utility.WoodDresserBlock.class,
            // State and model data: wall cabinet by facing and style.
            com.stardew.craft.block.decor.KitchenWallCabinetBlock.class,
            // State and the piece's main cell, one cell away at most (inside the watched margin).
            com.stardew.craft.block.nature.BerryBushBlock.class,
            com.stardew.craft.block.decor.ParkBenchBlock.class);

    private static boolean classHasStaticShape(Class<?> type) {
        // Vanilla shapes that read the moving entity or the fluid it may stand on.
        if (net.minecraft.world.level.block.PowderSnowBlock.class.isAssignableFrom(type)
                || net.minecraft.world.level.block.ScaffoldingBlock.class.isAssignableFrom(type)
                || net.minecraft.world.level.block.LiquidBlock.class.isAssignableFrom(type) && !NPC_SINKS_IN_FLUIDS
                || net.minecraft.world.level.block.piston.MovingPistonBlock.class.isAssignableFrom(type)) return false;
        if (AUDITED.contains(type)) return true;
        if (com.stardew.craft.block.decor.MapDecorStaticBlock.class.isAssignableFrom(type)) {
            // MapDecorStaticBlock's own audit of subclasses whose shapes need only state, piece cells and model data.
            if (!com.stardew.craft.block.decor.MapDecorStaticBlock.hasStateAndPieceShape(type)) return false;
            return classHasStaticShapeAbove(com.stardew.craft.block.decor.MapDecorStaticBlock.class.getSuperclass());
        }
        return classHasStaticShapeAbove(type);
    }

    private static boolean classHasStaticShapeAbove(Class<?> type) {
        for (Class<?> k = type; k != null && k != Block.class; k = k.getSuperclass()) {
            if (k.getName().startsWith("net.minecraft.")) continue;
            for (var method : k.getDeclaredMethods()) {
                String name = method.getName();
                if ((name.equals("getCollisionShape") || name.equals("getShape") || name.equals("getBlockSupportShape")
                        || name.equals("getInteractionShape")) && method.getParameterCount() == 4) return false;
            }
        }
        return true;
    }
}
