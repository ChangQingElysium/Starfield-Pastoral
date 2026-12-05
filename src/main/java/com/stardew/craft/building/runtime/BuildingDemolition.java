package com.stardew.craft.building.runtime;

import com.stardew.craft.animal.runtime.*;
import com.stardew.craft.floor.SurfaceFloorData;
import net.minecraft.core.BlockPos;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import java.util.List;

public final class BuildingDemolition {
    private BuildingDemolition() {}
    static boolean cabinAllowsDemolition(ServerPlayer player, BuildingRecord record) {
        if (!UtilityBuildings.isCabin(record.family())) return true;
        var farm = com.stardew.craft.farm.FarmInstanceRegistry.get(player.server).getFarmByInstanceId(record.farmId());
        var resident = BuildingWorldData.get(player.server).cabinResident(record.id());
        return farm != null && !BuildingWorldData.get(player.server).upgradingCabin(record.id()) && farm.getOwnerUUID().equals(player.getUUID())
                && (resident == null || player.server.getPlayerList().getPlayer(resident) == null);
    }

    // Some templates store only the main cell. Include generated parts only when the
    // live part resolves back to the matching authored machine, never by adjacency alone.
    static java.util.Set<BlockPos> demolitionCells(ServerLevel level, BuildingRecord record) {
        var nativeCells = BuildingTransfer.nativeCells(level, record, record.tier());
        var cells = new java.util.LinkedHashSet<>(nativeCells.keySet());
        cells.removeIf(pos -> com.stardew.craft.farm.SlimeHutchRoom.legacyDoorObstruction(level, record, pos));
        nativeCells.forEach((pos, cell) -> {
            var expected = cell.state();
            if (!(expected.getBlock() instanceof MapDecorStaticBlock block)
                    || expected.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN) return;
            var live = level.getBlockState(pos);
            if (!live.is(block) || live.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN
                    || live.getValue(MapDecorStaticBlock.FACING) != expected.getValue(MapDecorStaticBlock.FACING)) return;
            for (var part : block.placementPositions(pos, live.getValue(MapDecorStaticBlock.FACING))) {
                if (!record.claim().contains(part) || cells.contains(part)) continue;
                var state = level.getBlockState(part);
                if (state.is(block) && state.getValue(MapDecorStaticBlock.PART) == MapDecorStaticBlock.Part.EXTENSION
                        && pos.equals(block.findMainPos(level, part, state))) cells.add(part);
            }
        });
        return cells;
    }

    public static boolean perform(ServerPlayer player, BuildingRecord record) {
        if (HutchManagerPlacement.legacy(record)) { BuildingPlacementService.message(player, "hutch_clear_front"); return false; }
        if (!cabinAllowsDemolition(player, record)) {
            BuildingPlacementService.message(player, "cabin_demolish_rule");
            return false;
        }
        if (com.stardew.craft.greenhouse.GreenhouseBuildings.isGreenhouse(record.family())) {
            BuildingPlacementService.message(player, "greenhouse_move_only");
            return false;
        }
        var level=player.serverLevel(); var data=BuildingWorldData.get(player.server); var animals=LivestockWorldData.get(player.server);
        if (UtilityBuildings.STABLE.equals(record.family())) {
            var horse = com.stardew.craft.horse.StableHorses.get(player.server).find(player.server, record.id());
            if (horse != null && horse.isVehicle()) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("stardewcraft.horse.InUse"), true);
                return false;
            }
        }
        if(data.pendingLivestock(record.id()) || data.moveLift(record.id())!=null){BuildingPlacementService.message(player,"work_stale");return false;}
        if (FishPondPrefabs.isPond(record.family()) && com.stardew.craft.fishpond.data.FishPondWorldData.get(level)
                .findPondByManagerAnyOwner(level.dimension().location().toString(),record.manager())
                .map(pond -> pond.currentPopulation()>0 || pond.outputCount()>0).orElse(false)) {
            BuildingPlacementService.message(player,"demolish_contents"); return false;
        }
        if(animals.occupancy(record.id())>0 || animals.eggs().stream().anyMatch(e->e.home().equals(record.id()))) { BuildingPlacementService.message(player,"demolish_animals"); return false; }
        for (var pos : BlockPos.betweenClosed(BuildingTransfer.contentBounds(record).min(),BuildingTransfer.contentBounds(record).maxInclusive())) {
            if (level.getBlockEntity(pos) instanceof com.stardew.craft.blockentity.IncubatorBlockEntity incubator && incubator.hasInput()) {
                BuildingPlacementService.message(player,"demolish_contents"); return false;
            }
        }
        if(record.mode()==BuildingRecord.Mode.SELF_BUILT) {
            var delivery=BuildingRemovalJournal.refundPlan(player, record);
            if (delivery == null) {
                com.stardew.craft.network.GlobalHudMessagePayload.sendTo(player,
                        net.minecraft.network.chat.Component.translatable("livestock.stardewcraft.inventory_full"));
                return false;
            }
            BuildingRemovalJournal.get(player.server).prepare(player,record,List.of(record.manager()));
        } else {
            var nativeCells=demolitionCells(level,record); var floors=SurfaceFloorData.get(level);
            for(var pos:nativeCells) {
                var be=level.getBlockEntity(pos);
                if(be != null && BuildingRemovalChecks.containsItems(be.saveWithFullMetadata(level.registryAccess()))) { BuildingPlacementService.message(player,"demolish_contents"); return false; }
                if(floors.at(pos)!=null) { BuildingPlacementService.message(player,"demolish_attachments"); return false; }
            }
            for(var entity:level.getEntitiesOfClass(HangingEntity.class,BuildingPlacementService.aabb(record.claim()).inflate(1))) {
                if(nativeCells.contains(entity.getPos().relative(entity.getDirection().getOpposite()))) { BuildingPlacementService.message(player,"demolish_attachments"); return false; }
            }
            if(BuildingRemovalChecks.unsupportedAddition(level,nativeCells)!=null){BuildingPlacementService.message(player,"demolish_attachments");return false;}
            var removed = new java.util.ArrayList<>(nativeCells);
            var hutch = data.hutch(record.id());
            if (hutch != null) {
                if (!hutch.occupantsLoaded(level)) {
                    BuildingPlacementService.message(player, "scan_pending");
                    return false;
                }
                var cells = hutch.demolitionCells(level);
                if (cells == null) {
                    BuildingPlacementService.message(player, "demolish_hutch");
                    return false;
                }
                removed.addAll(cells);
            }
            var room = data.cabinRoom(record.id());
            if (room != null) {
                var roomCells = room.demolitionCells(level);
                if (roomCells == null) {
                    BuildingPlacementService.message(player,"demolish_contents");
                    return false;
                }
                removed.addAll(roomCells);
            }
            BuildingRemovalJournal.get(player.server).prepare(player,record,removed);
        }
        BuildingRemovalJournal.get(player.server).recover(player.server);
        BuildingPlacementService.message(player,"demolished");
        return true;
    }
}
