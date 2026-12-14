package com.stardew.craft.building.runtime;

import com.stardew.craft.time.StardewTimeManager;
import java.util.LinkedHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public final class BuildingUpgradeService {
    private BuildingUpgradeService() {}
    public static boolean use(ServerPlayer player, BlockPos pos, ItemStack stack, BuildingUpgradePermitItem item) {
        var level = player.serverLevel(); var data = BuildingWorldData.get(level.getServer());
        var id = data.occupying(level.dimension().location(), pos);
        var record = id == null ? null : data.find(id);
        if (record == null || !PrefabDefinitions.available(record) || !item.availableFor(player) || !record.manager().equals(pos) || record.mode() != BuildingRecord.Mode.PREFAB
                || !record.family().equals(item.family()) || record.tier() + 1 != item.targetTier()
                || record.phase() != BuildingRecord.Phase.READY || data.transfer(id) != null || data.moveLift(id) != null) {
            BuildingPlacementService.message(player, "upgrade_target"); return false;
        }
        if (!BuildingService.canManage(player, record)) { BuildingPlacementService.message(player, "permission"); return false; }
        var permit = BuildingBlueprintItem.permit(stack);
        if (!data.permitsUpgrade(permit, record.farmId(), record.family(), item.targetTier())) {
            BuildingPlacementService.message(player, "permit"); return false;
        }
        if (!level.hasChunksAt(record.claim().min(), record.claim().maxInclusive())) {
            BuildingPlacementService.message(player, "unloaded"); return false;
        }
        try { BuildingTransfer.upgrade(level, record); }
        catch (BuildingTransfer.Collision collision) {
            var tag = new CompoundTag();
            tag.put("Obstacles", obstacles(level, collision));
            tag.put("Building", preview(record));
            com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                    new com.stardew.craft.network.payload.BuildingWorkPayload(tag));
            return false;
        }
        if (BuildingLifecycleService.noticePosition(level, record) == null || BuildingLifecycleService.indoorWorkPosition(level, record) == null) {
            BuildingPlacementService.message(player, "asset_error"); return false;
        }
        if (data.beginPermittedUpgrade(id, record.revision(), permit, item.targetTier(),
                StardewTimeManager.get().getAbsoluteDay()) != BuildingWorldData.Result.SUCCESS) return false;
        stack.shrink(1); player.getInventory().setChanged();
        BuildingLifecycleService.upgradeScaffold(level, data.find(id));
        BuildingPlacementService.message(player, "started");
        return true;
    }

    public static ListTag obstacles(ServerLevel level, BuildingTransfer.Collision collision) {
        var byBlock = new LinkedHashMap<ResourceLocation, CompoundTag>();
        for (var pos : collision.positions) {
            var block = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
            var row = byBlock.computeIfAbsent(block, id -> {
                var tag = new CompoundTag();
                tag.putString("Block", id.toString());
                tag.putInt("X", pos.getX());
                tag.putInt("Y", pos.getY());
                tag.putInt("Z", pos.getZ());
                tag.put("Positions", new ListTag());
                return tag;
            });
            var positions = row.getList("Positions", Tag.TAG_LONG);
            positions.add(LongTag.valueOf(pos.asLong()));
            row.putInt("Count", positions.size());
        }
        var rows = new ListTag();
        rows.addAll(byBlock.values());
        return rows;
    }

    static CompoundTag preview(BuildingRecord record) {
        var building = record.save();
        var bounds = PrefabDefinitions.transform(PrefabDefinitions.get(record.family()).tier(record.tier() + 1).bounds(),
                record.anchor(), PrefabDefinitions.rotation(record.facing()));
        building.putLong("TargetMin", bounds.min().asLong());
        building.putLong("TargetMax", bounds.maxExclusive().asLong());
        return building;
    }
}
