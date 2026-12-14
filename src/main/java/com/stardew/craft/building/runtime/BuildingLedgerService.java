package com.stardew.craft.building.runtime;

import com.stardew.craft.animal.runtime.*;
import com.stardew.craft.network.payload.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import com.stardew.craft.farm.SlimeHutchRoom;
import java.util.*;

/** One manager session authorizes a concrete building revision, never client-supplied facility counts. */
public final class BuildingLedgerService {
    private record Session(UUID token, UUID building, long revision, UUID resident, UUID moveDocument,
                           boolean outdoors, boolean full, int days, Map<UUID, String> residents, Set<UUID> outside, List<ResidenceEquipment.Fault> faults, SlimeHutchRoom.Overview hutch, long expires) {}

    private static Map<UUID, String> residents(LivestockWorldData livestock, BuildingRecord building) {
        var names = new HashMap<UUID, String>();
        for (var animal : livestock.all()) if (animal.livesIn(building)) names.put(animal.id(), animal.name());
        return names;
    }

    private static boolean accessible(ServerPlayer player, BuildingRecord record) {
        return record != null && record.dimension().equals(player.serverLevel().dimension().location())
                && player.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(record.manager())) <= 64
                && player.serverLevel().getBlockState(record.manager()).is(PrefabDefinitions.managerBlock(record.family()));
    }

    // Never rotate the token during a background check. A click or a child dialog may
    // already be using it by the time the client receives the notification.
    private static SlimeHutchRoom.Overview overview(ServerPlayer player, BuildingWorldData data, UUID id) {
        var room = data.hutch(id);
        return room == null ? null : room.overview(player.serverLevel());
    }

    private static void check(ServerPlayer player, UUID token) {
        var session = sessions.get(player.getUUID());
        if (session != null && session.token.equals(token) && session.expires >= player.server.getTickCount()) {
            var data = BuildingWorldData.get(player.server);
            var record = data.find(session.building);
            var move = data.moveLift(session.building);
            var order = data.order(session.building);
            var livestock = LivestockWorldData.get(player.server);
            if (accessible(player, record) && BuildingService.canManage(player, record) && record.revision() == session.revision
                    && Objects.equals(session.moveDocument, move == null ? null : move.document())
                    && Objects.equals(session.resident, data.cabinResident(session.building))
                    && session.days == (order == null ? 0 : order.remainingDays())
                    && session.full == (player.getInventory().getFreeSlot() < 0)
                    && session.outdoors == livestock.outdoorsAllowed(session.building)
                    && Objects.equals(session.hutch, overview(player, data, record.id()))
                    && session.residents.equals(residents(livestock, record))
                    && session.outside.equals(LivestockOutdoors.outsideResidents(player.serverLevel(), record))) return;
        }
        var tag = new CompoundTag();
        tag.putUUID("ChangedSession", token);
        PacketDistributor.sendToPlayer(player, new BuildingLedgerPayload(tag));
    }
    private static final Map<UUID, Session> sessions = new HashMap<>();
    private BuildingLedgerService() {}
    public static void clear() { sessions.clear(); }
    public static void open(ServerPlayer player, BuildingRecord record) { open(player, record, null); }
    private static void open(ServerPlayer player, BuildingRecord record, UUID reply) {
        var data = BuildingWorldData.get(player.server); var level = player.serverLevel();
        BuildingResidence.Assessment scan = null;
        boolean silo = UtilityBuildings.supported(record.family());
        boolean greenhouse = com.stardew.craft.greenhouse.GreenhouseBuildings.isGreenhouse(record.family());
        if (silo) { UtilityBuildings.refresh(level,record); record=data.find(record.id()); }
        else if (record.mode() == BuildingRecord.Mode.SELF_BUILT) { scan = BuildingResidence.refresh(level, record); record = data.find(record.id()); }
        var move = data.moveLift(record.id());
        var livestock = LivestockWorldData.get(player.server);
        var order = data.order(record.id());
        var session = new Session(UUID.randomUUID(), record.id(), record.revision(), data.cabinResident(record.id()),
                move == null ? null : move.document(), livestock.outdoorsAllowed(record.id()),
                player.getInventory().getFreeSlot() < 0, order == null ? 0 : order.remainingDays(),
                residents(livestock, record), LivestockOutdoors.outsideResidents(level, record),
                scan == null ? List.of() : scan.faults(), overview(player, data, record.id()), player.server.getTickCount() + 6000L);
        sessions.put(player.getUUID(), session);
        var tag = record.save(); if(reply!=null)tag.putUUID("ReplySession",reply); tag.putUUID("Session",session.token); tag.putString("Title",record.title().getString());
        if (move != null) {
            tag.putBoolean("Moving", true);
            tag.putBoolean("OwnMove", move.owner().equals(player.getUUID()));
        }
        if (session.resident != null)
            tag.putString("CabinResidentName", com.stardew.craft.player.PlayerDisplayName.get(player.server, session.resident));
        tag.putInt("Days", session.days);
        if (order != null && order.remainingDays() == 0 && record.phase() == BuildingRecord.Phase.UPGRADING && data.transfer(record.id()) == null) {
            try { BuildingTransfer.upgrade(level, record); }
            catch (BuildingTransfer.Collision collision) {
                tag.putLong("Obstruction", collision.pos.asLong());
                tag.put("Obstacles", BuildingUpgradeService.obstacles(level, collision));
                tag.put("UpgradePreview", BuildingUpgradeService.preview(record));
                tag.putString("ObstacleBlock", net.minecraft.core.registries.BuiltInRegistries.BLOCK
                        .getKey(level.getBlockState(collision.pos).getBlock()).toString());
            }
        }
        if (!session.faults.isEmpty()) {
            var issues = new ListTag();
            for (var fault : session.faults) {
                var issue = new CompoundTag();
                issue.putLong("Base", fault.base().asLong());
                issue.putString("Block", net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(fault.main().getBlock()).toString());
                issue.putString("Problem", fault.problem().name().toLowerCase(Locale.ROOT));
                issue.putBoolean("Repairable", fault.repairable());
                issues.add(issue);
            }
            tag.put("EquipmentIssues", issues);
        }
        if (scan != null) {
            tag.putBoolean("Loaded",scan.loaded()); tag.putInt("Eligible",scan.eligibleTier());
            tag.putIntArray("Counts",new int[]{scan.troughs()+scan.automaticTroughs(),scan.automaticTroughs(),scan.hoppers(),scan.incubators()});
            boolean waiting = record.phase() == BuildingRecord.Phase.WAITING;
            boolean repair = !waiting && scan.loaded() && scan.eligibleTier() < record.tier();
            tag.putBoolean("Repair", repair);
            int target = waiting ? 1 : repair ? record.tier()
                    : Math.min(PrefabDefinitions.maxTier(record.family()), record.tier() + 1);
            var needs = PrefabDefinitions.facilities(record.family(),target); tag.putInt("Target",target);
            tag.putIntArray("Needs",new int[]{needs.troughs(),needs.automaticTroughs(),needs.hoppers(),needs.incubators()});
            var facilities=new ListTag();
            var items=new net.minecraft.world.level.block.Block[]{com.stardew.craft.block.ModBlocks.FEED_TROUGH.get(),com.stardew.craft.block.ModBlocks.AUTOFEED_TROUGH.get(),com.stardew.craft.block.ModBlocks.HAY_HOPPER.get(),com.stardew.craft.block.ModBlocks.INCUBATOR.get()};
            int[] counts=tag.getIntArray("Counts"),requirements=tag.getIntArray("Needs");
            for(int i=0;i<items.length;i++)if(requirements[i]>0){var row=new CompoundTag();row.putString("Item",net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(items[i].asItem()).toString());row.putInt("Have",counts[i]);row.putInt("Need",requirements[i]);facilities.add(row);}
            tag.put("Facilities",facilities);
            tag.putBoolean("CanAccept",scan.loaded() && scan.eligibleTier() >= target && (waiting || target > record.tier()));

        }
        if (silo) {
            tag.putInt("Hay",FarmFeed.amount(player.server,record.farmId()));
            tag.putInt("HayCapacity",FarmFeed.capacity(player.server,record.farmId()));
            if(record.mode()==BuildingRecord.Mode.SELF_BUILT) {
                var column=UtilityBuildings.scanSilo(level,record.manager(),record.claim());
                tag.putBoolean("Loaded",column.loaded());tag.putInt("Bricks",column.bricks());
                tag.putBoolean("CanAccept",record.phase()==BuildingRecord.Phase.WAITING && column.valid());
            }
        }
        if (UtilityBuildings.STABLE.equals(record.family())) {
            com.stardew.craft.horse.StableHorses.get(player.server).describe(player.server,record.id(),tag);
        }
        if (FishPondPrefabs.isPond(record.family())) {
            var pond = com.stardew.craft.fishpond.data.FishPondWorldData.get(level)
                    .findPondByManagerAnyOwner(level.dimension().location().toString(),record.manager()).orElse(null);
            if(pond!=null){tag.putString("PondFish",pond.fishTypeId());tag.putInt("PondPopulation",pond.currentPopulation());tag.putInt("PondCapacity",pond.maxPopulation());}
        }
        var rows = new ListTag();
        var roster = livestock.all();
        var namesakes = LivestockUiData.namesakes(roster, record.farmId());
        for (var animal : roster) if (animal.livesIn(record)) {
            var row = new CompoundTag(); row.putUUID("Id",animal.id()); row.putString("Name",animal.name()); row.putString("Species",animal.species().id());
            if (namesakes.containsKey(animal.id())) row.putInt("Namesake", namesakes.get(animal.id()));
            row.putBoolean("Newborn", livestock.newborn(animal.id()));
            LivestockUiData.care(row, animal);
            rows.add(row);
        }
        tag.put("Animals",rows); tag.putInt("Capacity",record.phase()==BuildingRecord.Phase.WAITING || record.phase()==BuildingRecord.Phase.CONSTRUCTING ? 0 : LivestockHomes.capacity(level,record));
        tag.putBoolean("GreenhouseOnly", greenhouse);
        tag.putBoolean("InventoryFull", session.full);
        tag.putBoolean("CanMove",record.phase()==BuildingRecord.Phase.READY);
        if (session.hutch != null) {
            tag.putInt("HutchPopulation", session.hutch.population());
            tag.putInt("HutchCapacity", SlimeHutchRoom.CAPACITY);
            tag.putInt("HutchWater", session.hutch.watered());
            tag.putInt("HutchBalls", session.hutch.balls());
            tag.putBoolean("HutchClear", session.hutch.clearForRemoval());
        }
        tag.putBoolean("CanDemolish",!greenhouse && BuildingDemolition.cabinAllowsDemolition(player, record) && (record.phase()==BuildingRecord.Phase.READY || record.phase()==BuildingRecord.Phase.WAITING));
        tag.putBoolean("CanUpgrade",!greenhouse && !UtilityBuildings.isCabin(record.family()) && record.mode()==BuildingRecord.Mode.PREFAB && record.phase()==BuildingRecord.Phase.READY && (record.phase()==BuildingRecord.Phase.WAITING || record.tier()<PrefabDefinitions.maxTier(record.family())));
        tag.putBoolean("Outdoors", session.outdoors);
        tag.putInt("OutsideCount", session.outside.size());
        PacketDistributor.sendToPlayer(player,new BuildingLedgerPayload(tag));
    }
    private static void close(ServerPlayer player, UUID reply) {
        var current=sessions.get(player.getUUID());
        if(current!=null && current.token.equals(reply))sessions.remove(player.getUUID());
        var tag = new CompoundTag(); tag.putBoolean("Close", true); tag.putUUID("ReplySession",reply);
        PacketDistributor.sendToPlayer(player, new BuildingLedgerPayload(tag));
    }
    public static void action(ServerPlayer player, UUID token, String action, String name) {
        if (action.equals("check")) { check(player, token); return; }
        var session=sessions.get(player.getUUID()); if(session==null || !session.token.equals(token) || session.expires<player.server.getTickCount()) { BuildingPlacementService.message(player,"work_stale"); close(player,token); return; }
        var data=BuildingWorldData.get(player.server); var record=data.find(session.building);
        boolean nearby = accessible(player, record);
        if (!nearby || !BuildingService.canManage(player, record)) {
            BuildingPlacementService.message(player, nearby ? "permission" : "work_stale");
            close(player, token);
            return;
        }
        if (action.equals("move") && HutchManagerPlacement.legacy(record)) {
            BuildingPlacementService.message(player, "hutch_clear_front");
            open(player, record, token);
            return;
        }
        boolean outdated = record.revision() != session.revision || !Objects.equals(session.resident, data.cabinResident(record.id()));
        var move = data.moveLift(record.id());
        boolean transferring = data.transfer(record.id()) != null || BuildingRemovalJournal.get(player.server).contains(record.id());
        if (move != null && !transferring && move.owner().equals(player.getUUID()) && move.document().equals(session.moveDocument)) {
            if (action.equals("cancel_move")) {
                if (!BuildingMoveSession.cancelFromLedger(player, move)) BuildingPlacementService.message(player, "work_stale");
                open(player, record, token);
                return;
            }
            if (action.equals("resume_move") && !outdated && BuildingMoveSession.issue(player, record)) {
                close(player, token);
                return;
            }
        }
        if (transferring || (!action.equals("refresh") && (outdated || move != null || session.moveDocument != null))) { BuildingPlacementService.message(player,"work_stale"); open(player,record,token); return; }
        sessions.remove(player.getUUID());
        boolean ready=record.phase()==BuildingRecord.Phase.READY;
        boolean greenhouse=com.stardew.craft.greenhouse.GreenhouseBuildings.isGreenhouse(record.family());
        if ((UtilityBuildings.STABLE.equals(record.family()) || UtilityBuildings.SLIME_HUTCH.equals(record.family())
                || UtilityBuildings.isCabin(record.family()))
                && !Set.of("move","rename","demolish","refresh").contains(action)) {
            open(player,record,token);
            return;
        }
        if(greenhouse && !action.equals("move") && !action.equals("refresh")) {
            BuildingPlacementService.message(player,"greenhouse_move_only");open(player,record,token);return;
        }
        switch(action) {
            case "rename" -> { if(name.isBlank() || data.rename(record.id(),record.revision(),name)!=BuildingWorldData.Result.SUCCESS) BuildingPlacementService.message(player,"name_invalid"); }
            case "repair_equipment" -> {
                var level = player.serverLevel();
                var fault = session.faults.stream().filter(f -> Long.toString(f.base().asLong()).equals(name)).findFirst().orElse(null);
                if (record.mode() != BuildingRecord.Mode.SELF_BUILT || (!ready && record.phase() != BuildingRecord.Phase.WAITING)
                        || fault == null || !level.mayInteract(player, fault.base().above())
                        || !ResidenceEquipment.repair(level, record.claim(), fault)) {
                    BuildingPlacementService.message(player, "work_stale");
                }
            }
            case "accept" -> {
                if(record.mode()!=BuildingRecord.Mode.SELF_BUILT) { BuildingPlacementService.message(player,"upgrade_hint"); break; }
                if(UtilityBuildings.supported(record.family())) {
                    if(!UtilityBuildings.acceptSilo(player.serverLevel(),record)) BuildingPlacementService.message(player,"requirements_missing");
                    break;
                }
                var scan=BuildingResidence.scan(player.serverLevel(),record.claim(),record.family());
                if(!scan.loaded() || data.acceptSelf(record.id(),record.revision(),scan.eligibleTier())!=BuildingWorldData.Result.SUCCESS) BuildingPlacementService.message(player,"requirements_missing");
            }
            case "grazing" -> {
                if (!UtilityBuildings.supported(record.family()) && (ready || record.phase() == BuildingRecord.Phase.UPGRADING)) {
                    if (!LivestockOutdoors.changeDoor(player.serverLevel(), record, session.outdoors,
                            session.outside, "confirm_close".equals(name))) {
                        BuildingPlacementService.message(player, "work_stale");
                    }
                }
            }
            case "animals" -> {
                if(UtilityBuildings.supported(record.family())) break;
                sessions.put(player.getUUID(),session);
                if(LivestockManagement.openFromLedger(player,name,token)==null) {
                    BuildingPlacementService.message(player,"farm");open(player,record,token);
                }
                return;
            }
            case "refresh" -> {}
            case "preview" -> {
                if(record.mode()==BuildingRecord.Mode.PREFAB && record.tier()<PrefabDefinitions.maxTier(record.family())) {
                    var tag = new CompoundTag();
                    tag.put("Preview", BuildingUpgradeService.preview(record));
                    tag.putUUID("ReplySession",token); PacketDistributor.sendToPlayer(player,new BuildingWorkPayload(tag)); return;
                }
            }
            case "move" -> {
                if(!ready) break;
                if (BuildingMoveSession.issue(player, record)) { close(player, token); return; }
            }
            case "demolish" -> { if(ready || record.phase()==BuildingRecord.Phase.WAITING) { if(BuildingDemolition.perform(player,record)) { close(player,token); return; } } }
            default -> { BuildingPlacementService.message(player,"work_stale"); }
        }
        record=data.find(record.id()); if(record!=null) open(player,record,token);
    }
}
