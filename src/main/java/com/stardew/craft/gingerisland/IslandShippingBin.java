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

    private IslandShippingBin() {}

    public static boolean at(Level level, BlockPos main) {
        return MAIN.equals(main) && level.dimension() == ModDimensions.STARDEW_VALLEY;
    }

    public static boolean canShip(ServerLevel level, UUID depositor) {
        var registry = FarmInstanceRegistry.get(level.getServer());
        var host = IslandWeather.host(level, MAIN).map(registry::getFarmByInstanceId).orElse(null);
        if (host == null || !IslandParrotWorks.HOUSE.completed(host)) return false;
        var key = registry.getRegistryKey(host);
        return key != null && FarmPermissionManager.get().canModify(key, depositor);
    }

    static void refresh(ServerLevel level) {
        if (!level.hasChunkAt(MAIN) || !level.hasChunkAt(OTHER)) return;
        var storage = level.getServer().getCommandStorage();
        var status = storage.get(SITE);
        if (status.getBoolean("installed")) return;
        var host = IslandParrotWorks.HOUSE.farm(level).orElse(null);
        if (host == null) return;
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
        storage.set(SITE, updated);
    }

    public static void noteDeposit(ServerLevel level) {
        var storage = level.getServer().getCommandStorage();
        if (storage.get(PENDING).getBoolean("pending")) return;
        var tag = new CompoundTag();
        tag.putBoolean("pending", true);
        storage.set(PENDING, tag);
    }

    /** The last batch stays withdrawable until morning, even if everyone went back to town. */
    public static void settle(ServerLevel level) {
        var storage = level.getServer().getCommandStorage();
        if (!storage.get(PENDING).getBoolean("pending")) return;
        if (level.getBlockEntity(MAIN) instanceof ShippingBinBlockEntity bin) {
            bin.flushBufferForOvernight();
            if (!bin.isEmpty()) return;
        }
        storage.set(PENDING, new CompoundTag());
    }
}
