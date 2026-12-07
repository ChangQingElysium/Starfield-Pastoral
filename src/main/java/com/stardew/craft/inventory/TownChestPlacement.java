package com.stardew.craft.inventory;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.api.v1.world.StardewLocations;
import com.stardew.craft.building.runtime.BuildingProtection;
import com.stardew.craft.core.FarmAreaResolver;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

public final class TownChestPlacement {
    private static final ResourceLocation TOWN = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "town");
    private static final TagKey<Block> PLACEABLE = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "town_placeable_chests"));
    private static final String OWNER = "StardewTownChestOwner";

    private TownChestPlacement() {}

    public static boolean allowsAt(Level level, BlockPos pos, BlockState state) {
        return state.is(PLACEABLE)
                && StardewLocations.find(level, pos).filter(location -> location.id().equals(TOWN)).isPresent()
                && (!(level instanceof ServerLevel server) || FarmAreaResolver.getOwnerAt(pos) == null
                && !BuildingProtection.protects(server, pos));
    }

    public static boolean allowsPlacement(ServerPlayer player, BlockPos pos, BlockState replacedState) {
        ServerLevel level = player.serverLevel();
        BlockState state = level.getBlockState(pos);
        if (!replacedState.isAir() || !allowsAt(level, pos, state)) return false;
        return !state.is(Blocks.CHEST) || state.getValue(ChestBlock.TYPE) == ChestType.SINGLE
                || isOwnedBy(player, pos.relative(ChestBlock.getConnectedDirection(state)));
    }

    public static void markPlaced(ServerPlayer player, BlockPos pos, BlockState replacedState) {
        if (!allowsPlacement(player, pos, replacedState)) return;
        BlockEntity chest = player.serverLevel().getBlockEntity(pos);
        if (chest != null) {
            chest.getPersistentData().putUUID(OWNER, player.getUUID());
            chest.setChanged();
        }
    }

    public static boolean isPlaced(ServerLevel level, BlockPos pos) {
        CompoundTag data = chestData(level, pos);
        return data != null && data.hasUUID(OWNER);
    }

    public static boolean isOwnedBy(ServerPlayer player, BlockPos pos) {
        CompoundTag data = chestData(player.serverLevel(), pos);
        return data != null && data.hasUUID(OWNER) && data.getUUID(OWNER).equals(player.getUUID());
    }

    private static CompoundTag chestData(ServerLevel level, BlockPos pos) {
        if (!allowsAt(level, pos, level.getBlockState(pos))) return null;
        BlockEntity chest = level.getBlockEntity(pos);
        return chest == null ? null : chest.getPersistentData();
    }
}
