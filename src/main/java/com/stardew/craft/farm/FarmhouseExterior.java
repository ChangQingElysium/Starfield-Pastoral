package com.stardew.craft.farm;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.building.runtime.BuildingProtection;
import com.stardew.craft.templates.TemplateBlockEntity;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** The farmhouse front door anchors its three exterior forms in all built-in layouts. */
public final class FarmhouseExterior {
    private static final int WRITE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final Map<String, Map<BlockPos, Finish[]>> plans = new HashMap<>();
    private static ResourceManager loadedFrom;

    private FarmhouseExterior() {}

    private record Finish(BlockState state, BlockState material, BlockState fill) {
        boolean matches(ServerLevel level, BlockPos pos) {
            BlockState actual = level.getBlockState(pos);
            if (actual.getBlock() != state.getBlock()) return false;
            // Auto-joined trim and glass can change their connection mask on chunk load.
            for (var property : state.getProperties()) {
                if (switch (property.getName()) {
                    case "connections", "east", "west", "north", "south", "solid", "propagates_skylight" -> false;
                    default -> true;
                } && !actual.getValue(property).equals(state.getValue(property))) return false;
            }
            if (level.getBlockEntity(pos) instanceof TemplateBlockEntity template)
                return template.material() == material && template.fillMaterial() == fill;
            return material == null && fill == null && level.getBlockEntity(pos) == null;
        }

        boolean place(ServerLevel level, BlockPos pos) {
            if (level.getBlockState(pos) != state && !level.setBlock(pos, state, WRITE_FLAGS)) return false;
            if (level.getBlockEntity(pos) instanceof TemplateBlockEntity template) {
                template.setMaterial(material);
                template.setFillMaterial(fill);
            }
            return matches(level, pos);
        }
    }

    private static Map<BlockPos, Finish[]> plan(ServerLevel level, FarmInstance farm) {
        var manager = level.getServer().getResourceManager();
        if (manager != loadedFrom) {
            plans.clear();
            loadedFrom = manager;
        }
        return plans.computeIfAbsent((farm.westFacingHouse() ? "legacy_" : "")+farm.getFarmLayoutId().getPath(), layout -> {
            var path = new ResourceLocation(StardewCraft.MODID, "farmhouse/" + layout + "/exterior.nbt");
            var registry = level.holderLookup(Registries.BLOCK);
            try (var stream = manager.open(path)) {
                var root = com.stardew.craft.port.PortNbtIo.readCompressed(stream, new NbtAccounter(4L << 20));
                var palette = new ArrayList<Finish>();
                var entries = root.getList("palette", Tag.TAG_COMPOUND);
                for (int i = 0; i < entries.size(); i++) {
                    var tag = entries.getCompound(i);
                    palette.add(new Finish(NbtUtils.readBlockState(registry, tag.getCompound("state")),
                            tag.contains("material") ? NbtUtils.readBlockState(registry, tag.getCompound("material")) : null,
                            tag.contains("fill") ? NbtUtils.readBlockState(registry, tag.getCompound("fill")) : null));
                }
                var cells = root.getIntArray("cells");
                var result = new HashMap<BlockPos, Finish[]>();
                for (int i = 0; i < cells.length; i += 6) {
                    result.put(new BlockPos(cells[i], cells[i+1], cells[i+2]),
                            new Finish[]{palette.get(cells[i+3]), palette.get(cells[i+4]), palette.get(cells[i+5])});
                }
                return result;
            } catch (IOException | RuntimeException e) {
                StardewCraft.LOGGER.error("Could not load farmhouse exterior {}", path, e);
                return Map.of();
            }
        });
    }

    /** Called by the building protection system only in the farm dimension. */
    public static boolean protects(ServerLevel level, BlockPos pos) {
        if (!FarmInstanceAllocator.isInFarmInstanceRegion(pos)) return false;
        var farms = FarmInstanceRegistry.get(level.getServer());
        var owner = farms.getOwnerAt(pos);
        var farm = owner == null ? null : farms.getFarm(owner);
        if (farm == null || !farm.isInitialized() || !FarmhousePlans.supported(farm)) return false;
        var door = FarmhousePlans.frontDoor(farm);
        int x = pos.getX() - door.getX(), y = pos.getY() - door.getY(), z = pos.getZ() - door.getZ();
        if (x < -13 || x > 11 || y < -1 || y > 14 || z < -11 || z > 7) return false;
        var finishes = plan(level, farm).get(new BlockPos(x, y, z));
        if (finishes == null) return false;
        var expected = finishes[FarmhouseUpgrades.get(level.getServer()).exteriorTier(farm.getInstanceId())];
        // Historical player substitutions can still be removed. Doors retain hinge/open state.
        return !expected.state().isAir() && level.getBlockState(pos).is(expected.state().getBlock());
    }

    private record Change(BlockPos pos, Finish finish) {}

    static java.util.List<net.minecraft.world.level.ChunkPos> siteChunks(FarmInstance farm) {
        var door=FarmhousePlans.frontDoor(farm);
        int minX=(door.getX()-13)>>4, maxX=(door.getX()+(farm.westFacingHouse()?11:7))>>4;
        int minZ=(door.getZ()-11)>>4, maxZ=(door.getZ()+(farm.westFacingHouse()?7:3))>>4;
        return net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(minX,minZ),
                new net.minecraft.world.level.ChunkPos(maxX,maxZ)).toList();
    }

    static void loadSite(ServerLevel level, FarmInstance farm) {
        for (var chunk : siteChunks(farm)) level.getChunk(chunk.x,chunk.z);
    }

    static boolean update(ServerLevel level, FarmInstance farm, int from, int target, boolean write) {
        int to = Math.min(target, 2);
        if (from == to) return true;
        var plan = plan(level, farm);
        if (plan.isEmpty()) return false;
        var door = FarmhousePlans.frontDoor(farm);
        List<Change> changes = new ArrayList<>();
        for (var cell : plan.entrySet()) {
            var before = cell.getValue()[from];
            var after = cell.getValue()[to];
            if (before == after) continue;
            var pos = door.offset(cell.getKey());
            if (!level.hasChunkAt(pos) || write && !FarmhouseFloorPlan.entitiesReady(level,pos)) return false;
            if (after.matches(level, pos)) continue;
            if (!before.matches(level, pos)) return false;
            if (!after.state().isAir() && !level.getEntities((Entity)null, new AABB(pos),
                    entity -> !entity.isSpectator()).isEmpty()) return false;
            changes.add(new Change(pos, after));
        }
        if (!write) return true;
        boolean[] completed = {true};
        BuildingProtection.internal(() -> {
            for (var change : changes) {
                if (!change.finish().place(level, change.pos())) {
                    completed[0] = false;
                    break;
                }
            }
        });
        return completed[0];
    }
}
