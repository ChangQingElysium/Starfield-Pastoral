package com.stardew.craft.farm;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.building.runtime.BuildingProtection;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.blockentity.DecorBlockEntity;
import com.stardew.craft.blockentity.NewTreePartBlockEntity;
import com.stardew.craft.blockentity.TableDisplayBlockEntity;
import com.stardew.craft.templates.TemplateBlockEntity;
import com.stardew.craft.world.StructureLighting;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** The farmhouse front door anchors its three exterior forms in all built-in layouts. */
public final class FarmhouseExterior {
    private static final int WRITE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final Map<String, Plan> plans = new HashMap<>();
    private static ResourceManager loadedFrom;

    private FarmhouseExterior() {}

    private record Finish(BlockState state, BlockState material, BlockState fill, String style) {
        boolean matches(ServerLevel level, BlockPos pos) {
            BlockState actual = level.getBlockState(pos);
            if (actual.getBlock() != state.getBlock()) return false;
            // Facing, connection masks and active states can change after placement.
            // The shell owns the block at this coordinate, but never a player's stored items.
            var entity = level.getBlockEntity(pos);
            if (entity instanceof TemplateBlockEntity template)
                return template.material() == material && template.fillMaterial() == fill;
            if (entity instanceof DecorBlockEntity floor)
                return style.equals(floor.getStyleId()) && floor.getSegmentOverride() == -1;
            if (entity instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity storage
                    && storage.saveWithoutMetadata().contains("LootTable") /* PORT(1.20.1): lootTable has no getter */) return false;
            if (entity instanceof net.minecraft.world.Container storage) return storage.isEmpty();
            if (entity instanceof TableDisplayBlockEntity table) return !table.hasDisplayItem();
            if (entity instanceof net.minecraft.world.level.block.entity.LecternBlockEntity lectern) return !lectern.hasBook();
            if (entity instanceof net.minecraft.world.level.block.entity.BeehiveBlockEntity hive) return hive.isEmpty();
            if (entity instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign)
                return java.util.stream.Stream.of(sign.getFrontText(), sign.getBackText())
                        .flatMap(text -> java.util.Arrays.stream(text.getMessages(false))).allMatch(line -> line.getString().isBlank());
            if (entity instanceof net.minecraft.world.level.block.entity.BellBlockEntity
                    || entity instanceof com.stardew.craft.blockentity.CookingPlacedFoodBlockEntity
                    || entity instanceof com.stardew.craft.blockentity.LargeFireplaceBlockEntity) return true;
            if (entity instanceof CampfireBlockEntity chimney)
                return chimney.getItems().stream().allMatch(net.minecraft.world.item.ItemStack::isEmpty);
            return material == null && fill == null && (entity == null
                    || entity instanceof NewTreePartBlockEntity tree && !tree.hasGeneratedTreeMarker());
        }

        boolean place(ServerLevel level, BlockPos pos) {
            if (level.getBlockState(pos) != state) MapDecorStaticBlock.replaceStructureCell(level, pos, state, WRITE_FLAGS);
            if (level.getBlockEntity(pos) instanceof TemplateBlockEntity template) {
                template.setMaterial(material);
                template.setFillMaterial(fill);
            }
            if (level.getBlockEntity(pos) instanceof DecorBlockEntity floor && !style.isEmpty())
                floor.setStyleId(style);
            return matches(level, pos);
        }
    }

    private record Plan(Map<BlockPos, Finish[]> cells, Map<BlockPos, Finish[]> previous) {}

    private static Plan plan(ServerLevel level, FarmInstance farm) {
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
                            tag.contains("fill") ? NbtUtils.readBlockState(registry, tag.getCompound("fill")) : null, tag.getString("style")));
                }
                var cells = root.getIntArray("cells");
                var result = new HashMap<BlockPos, Finish[]>();
                for (int i = 0; i < cells.length; i += 6) {
                    result.put(new BlockPos(cells[i], cells[i+1], cells[i+2]),
                            new Finish[]{palette.get(cells[i+3]), palette.get(cells[i+4]), palette.get(cells[i+5])});
                }
                var previous = new HashMap<BlockPos, Finish[]>();
                var oldCells = root.getIntArray("previous");
                for (int i = 0; i < oldCells.length; i += 5) {
                    var pos = new BlockPos(oldCells[i], oldCells[i+1], oldCells[i+2]);
                    previous.put(pos, new Finish[]{result.get(pos)[0], palette.get(oldCells[i+3]), palette.get(oldCells[i+4])});
                }
                return new Plan(result, previous);
            } catch (IOException | RuntimeException e) {
                StardewCraft.LOGGER.error("Could not load farmhouse exterior {}", path, e);
                return new Plan(Map.of(), Map.of());
            }
        });
    }

    private record Site(Finish[] finishes, int tier) {
        Finish current() { return finishes[tier]; }

        boolean reserved() {
            for (int i = tier; i < finishes.length; i++)
                if (!finishes[i].state().isAir()) return true;
            return false;
        }
    }

    private static Site site(ServerLevel level, BlockPos pos) {
        if (!FarmInstanceAllocator.isInFarmInstanceRegion(pos)) return null;
        var farms = FarmInstanceRegistry.get(level.getServer());
        var owner = farms.getOwnerAt(pos);
        var farm = owner == null ? null : farms.getFarm(owner);
        if (farm == null || !farm.isInitialized() || !FarmhousePlans.supported(farm)) return null;
        var door = FarmhousePlans.frontDoor(farm);
        int x = pos.getX() - door.getX(), y = pos.getY() - door.getY(), z = pos.getZ() - door.getZ();
        if (x < -14 || x > 11 || y < -1 || y > 14 || z < -12 || z > 7) return null;
        var finishes = plan(level, farm).cells().get(new BlockPos(x, y, z));
        if (finishes == null) return null;
        return new Site(finishes, FarmhouseUpgrades.get(level.getServer()).exteriorTier(farm.getInstanceId()));
    }

    public static boolean protects(ServerLevel level, BlockPos pos, @javax.annotation.Nullable BlockState replacement) {
        var site = site(level, pos);
        if (site == null || !site.reserved()) return false;
        var actual = level.getBlockState(pos);
        // An older save may have a chest in a future eave. Its owner can take it out;
        // new blocks cannot be placed in the reserved cell, even while it is empty.
        if (actual.isAir() || actual.is(site.current().state().getBlock())) return true;
        return replacement != null && !replacement.isAir() && replacement != actual.getFluidState().createLegacyBlock();
    }

    public static void restoreClearedShell(ServerLevel level, BlockPos pos) {
        var site = site(level, pos);
        if (site != null && !site.current().state().isAir() && (level.isEmptyBlock(pos) || level.getBlockState(pos).getBlock() instanceof net.minecraft.world.level.block.LiquidBlock))
            BuildingProtection.internal(() -> site.current().place(level, pos));
    }

    private record Change(BlockPos pos, BlockState oldState, CompoundTag oldData, Finish finish) {
        void restore(ServerLevel level) {
            MapDecorStaticBlock.replaceStructureCell(level, pos, oldState, WRITE_FLAGS);
            var entity = level.getBlockEntity(pos);
            if (oldData != null && entity != null) {
                entity.load(oldData);
                entity.setChanged();
                level.sendBlockUpdated(pos, oldState, oldState, Block.UPDATE_CLIENTS);
            }
        }
    }

    static java.util.List<net.minecraft.world.level.ChunkPos> siteChunks(FarmInstance farm) {
        var door=FarmhousePlans.frontDoor(farm);
        int minX=(door.getX()-14)>>4, maxX=(door.getX()+(farm.westFacingHouse()?11:8))>>4;
        int minZ=(door.getZ()-12)>>4, maxZ=(door.getZ()+(farm.westFacingHouse()?7:3))>>4;
        return net.minecraft.world.level.ChunkPos.rangeClosed(new net.minecraft.world.level.ChunkPos(minX,minZ),
                new net.minecraft.world.level.ChunkPos(maxX,maxZ)).toList();
    }

    static boolean update(ServerLevel level, FarmInstance farm, int from, int target, boolean write) {
        return update(level, farm, from, target, write, false);
    }

    static boolean restoreAuthoredExterior(ServerLevel level, FarmInstance farm, int from, int target) {
        return update(level, farm, from, target, true, true);
    }

    private static boolean update(ServerLevel level, FarmInstance farm, int from, int target, boolean write, boolean restore) {
        int to = Math.min(target, 2);
        if (from == to && !restore) return true;
        var plan = plan(level, farm);
        if (plan.cells().isEmpty()) return false;
        var door = FarmhousePlans.frontDoor(farm);
        List<Change> changes = new ArrayList<>();
        for (var cell : plan.cells().entrySet()) {
            var before = cell.getValue()[from];
            var after = cell.getValue()[to];
            var previous = restore ? plan.previous().get(cell.getKey()) : null;
            if (before.state().isAir() && after.state().isAir() && !restore) continue;
            var pos = door.offset(cell.getKey());
            if (!level.hasChunkAt(pos) || write && !FarmhouseFloorPlan.entitiesReady(level,pos)) return false;
            var actual = level.getBlockState(pos);
            if (actual.isAir() && after.state().isAir()) continue;
            boolean owned = actual.isAir() || before.matches(level, pos)
                    || before.state().isAir() && actual.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock;
            if (restore) {
                // Older partial upgrades can contain a mix of all earlier templates.
                for (int stage = 0; !owned && stage <= to; stage++)
                    owned = cell.getValue()[stage].matches(level, pos)
                            || previous != null && previous[stage].matches(level, pos);
            }
            if (!owned) {
                // Leave foreign objects alone. A paid expansion must wait for a required cell.
                if (!restore && !after.state().isAir() && !actual.is(after.state().getBlock())) return false;
                continue;
            }
            // A drop can stay trapped between two roof slopes until construction frees it.
            if (!after.state().isAir() && !level.getEntities((Entity)null, new AABB(pos),
                    entity -> !entity.isSpectator() && !(entity instanceof ItemEntity)).isEmpty()) return false;
            if (write) {
                var oldEntity = level.getBlockEntity(pos);
                changes.add(new Change(pos, level.getBlockState(pos),
                        oldEntity == null ? null : oldEntity.saveWithoutMetadata(), after));
            }
        }
        if (!write) return true;
        boolean[] completed = {false};
        BuildingProtection.transfer(() -> MapDecorStaticBlock.runWithDropsSuppressed(() -> completed[0] = replace(level, changes)));
        StructureLighting.afterPlacement(level, changes.stream().map(change -> new ChunkPos(change.pos())));
        return completed[0];
    }

    private static boolean replace(ServerLevel level, List<Change> changes) {
        // The new template uses the same door anchor. Clear all affected old cells before
        // placing the new shell so an old wall, fixture or template entity cannot intersect it.
        int started = 0;
        for (var change : changes) {
            started++;
            if (change.oldData() != null) level.removeBlockEntity(change.pos());
            MapDecorStaticBlock.replaceStructureCell(level, change.pos(), Blocks.AIR.defaultBlockState(), WRITE_FLAGS);
            if (!level.isEmptyBlock(change.pos())) {
                StardewCraft.LOGGER.warn("Could not clear old farmhouse exterior cell {}", change.pos());
                for (int i = 0; i < started; i++) changes.get(i).restore(level);
                return false;
            }
        }
        // Lower supports precede mounted and multi-block fixtures.
        changes.sort(java.util.Comparator.comparingInt(change -> change.pos().getY()));
        for (var change : changes) {
            if (!change.finish().place(level, change.pos())) {
                StardewCraft.LOGGER.warn("Could not place farmhouse exterior cell {}: expected {}, found {}",
                        change.pos(), change.finish(), level.getBlockState(change.pos()));
                for (var original : changes) original.restore(level);
                return false;
            }
        }
        return true;
    }
}
