package com.stardew.craft.gingerisland;

import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.utility.ShippingBinBlock;
import com.stardew.craft.blockentity.ShippingBinBlockEntity;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.farm.FarmPermissionManager;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Both builder variants put the main half at the east end of the two-cell bin. */
public final class IslandShippingBin {
    public static final BlockPos MAIN = new BlockPos(144, 60, 1879);
    private static final BlockPos OTHER = MAIN.west();
    private static final ResourceLocation SITE = ResourceLocation.fromNamespaceAndPath("stardewcraft", "island_shipping_bin");
    private static final ResourceLocation PENDING = ResourceLocation.fromNamespaceAndPath("stardewcraft", "island_shipping_pending");
    private static final String INSTANCES = "Instances";

    private IslandShippingBin() {}

    public static boolean at(Level level, BlockPos main) {
        return (level.dimension() == ModDimensions.STARDEW_VALLEY || level.dimension() == IslandInstanceSlots.DIMENSION)
                && MAIN.equals(main.subtract(IslandInstanceSlots.translation(level, main)));
    }

    /** In an island instance the depositing player locates the bin of the copy they stand on. */
    public static boolean canShip(ServerLevel level, UUID depositor) {
        if (level.dimension() != IslandInstanceSlots.DIMENSION) return canShip(level, MAIN, depositor);
        var player = depositor == null ? null : level.getPlayerByUUID(depositor);
        return player != null && canShip(level, MAIN.offset(IslandInstanceSlots.translation(level, player.blockPosition())), depositor);
    }

    public static boolean canShip(ServerLevel level, BlockPos main, UUID depositor) {
        var registry = FarmInstanceRegistry.get(level.getServer());
        var host = IslandWeather.host(level, main).map(registry::getFarmByInstanceId).orElse(null);
        if (host == null || !IslandParrotWorks.HOUSE.completed(host)) return false;
        var key = registry.getRegistryKey(host);
        return key != null && FarmPermissionManager.get().canModify(key, depositor);
    }

    static void refresh(ServerLevel level) {
        refresh(level, BlockPos.ZERO);
    }

    /** {@code offset} is the instance site translation; the authored copy keeps its global ledger. */
    static void refresh(ServerLevel level, BlockPos offset) {
        var MAIN = IslandShippingBin.MAIN.offset(offset);
        var OTHER = IslandShippingBin.OTHER.offset(offset);
        if (!level.hasChunkAt(MAIN) || !level.hasChunkAt(OTHER)) return;
        var host = IslandParrotWorks.HOUSE.farmAt(level, MAIN).orElse(null);
        if (host == null) return;
        var storage = level.getServer().getCommandStorage();
        var site = level.dimension() == IslandInstanceSlots.DIMENSION
                ? ResourceLocation.fromNamespaceAndPath("stardewcraft", "island_shipping_bin/" + host.getInstanceId()) : SITE;
        var status = storage.get(site);
        if (status.getBoolean("installed")) return;
        boolean repaired = IslandParrotWorks.HOUSE.completed(host);
        if (!repaired && status.getBoolean("stowed")) return;

        var bin = ModBlocks.SHIPPING_BIN.get();
        var state = level.getBlockState(MAIN);
        var container = level.getBlockEntity(MAIN) instanceof ShippingBinBlockEntity be ? be : null;
        boolean authored = state.is(bin) && state.getValue(ShippingBinBlock.FACING) == Direction.SOUTH
                && container != null && container.hasFullFootprint();
        if (!repaired) {
            if (!authored || !container.isEmpty()) return;
            var air = Blocks.AIR.defaultBlockState();
            MapDecorStaticBlock.replaceStructureCell(level, MAIN, air, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            MapDecorStaticBlock.replaceStructureCell(level, OTHER, air, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        } else if (!authored) {
            if (!level.isEmptyBlock(MAIN) || !level.isEmptyBlock(OTHER)
                    || !level.getBlockState(MAIN.below()).is(ModBlocks.GRASS_BLOCK.get())
                    || !level.getBlockState(OTHER.below()).is(ModBlocks.GRASS_BLOCK.get())
                    || !level.getEntities((Entity)null, new AABB(MAIN).minmax(new AABB(OTHER)), e -> !e.isSpectator()).isEmpty()) return;
            var main = bin.defaultBlockState().setValue(ShippingBinBlock.FACING, Direction.SOUTH);
            level.setBlock(MAIN, main, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            if (!((ShippingBinBlock)bin).placeExtensions(level, MAIN, main)) {
                MapDecorStaticBlock.replaceStructureCell(level, MAIN, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                return;
            }
        }
        var updated = new CompoundTag();
        updated.putBoolean(repaired ? "installed" : "stowed", true);
        storage.set(site, updated);
    }

    public static void noteDeposit(ServerLevel level) {
        noteDeposit(level, MAIN);
    }

    /** Island instance bins are remembered by position so tonight's settlement can reach their chunks. */
    public static void noteDeposit(ServerLevel level, BlockPos main) {
        var storage = level.getServer().getCommandStorage();
        var tag = storage.get(PENDING).copy();
        if (level.dimension() == IslandInstanceSlots.DIMENSION) {
            long[] known = tag.getLongArray(INSTANCES);
            for (long entry : known) if (entry == main.asLong()) return;
            long[] next = java.util.Arrays.copyOf(known, known.length + 1);
            next[known.length] = main.asLong();
            tag.putLongArray(INSTANCES, next);
        } else {
            if (tag.getBoolean("pending")) return;
            tag.putBoolean("pending", true);
        }
        storage.set(PENDING, tag);
    }

    /** The last batch stays withdrawable until morning, even if everyone went back to town. */
    public static void settle(ServerLevel level) {
        var storage = level.getServer().getCommandStorage();
        var pending = storage.get(PENDING);
        var next = pending.copy();
        if (pending.getBoolean("pending")) {
            boolean settled = true;
            if (level.getBlockEntity(MAIN) instanceof ShippingBinBlockEntity bin) {
                bin.flushBufferForOvernight();
                settled = bin.isEmpty();
            }
            if (settled) next.remove("pending");
        }
        var sites = level.getServer().getLevel(IslandInstanceSlots.DIMENSION);
        if (sites != null && pending.contains(INSTANCES)) {
            var kept = new java.util.ArrayList<Long>();
            for (long entry : pending.getLongArray(INSTANCES)) {
                var main = BlockPos.of(entry);
                // Loads the instance chunk if needed; a bin that still holds items stays pending.
                if (at(sites, main) && sites.getBlockEntity(main) instanceof ShippingBinBlockEntity bin) {
                    bin.flushBufferForOvernight();
                    if (!bin.isEmpty()) kept.add(entry);
                }
            }
            if (kept.isEmpty()) next.remove(INSTANCES);
            else next.putLongArray(INSTANCES, kept.stream().mapToLong(Long::longValue).toArray());
        }
        if (!next.equals(pending)) storage.set(PENDING, next);
    }
}
