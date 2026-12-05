package com.stardew.craft.animal.runtime;

import com.stardew.craft.building.runtime.*;
import com.stardew.craft.farm.FarmInstanceRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

/** Also lists animals whose self-built manager was removed, so they can be housed again. */
public final class LivestockManagement {
    private record Session(UUID nonce, UUID farm, long expires, Map<UUID,Quote> quotes) {}
    private record Quote(UUID home, String name, String species, int price) {}
    private static final Map<UUID, Session> sessions = new HashMap<>();
    private LivestockManagement() {}
    public static void clear() { sessions.clear(); }
    public static UUID open(ServerPlayer player) { return open(player, ""); }
    public static UUID open(ServerPlayer player, String selected) { return open(player,selected,null,null,""); }
    public static UUID openFromLedger(ServerPlayer player,String selected,UUID ledger) { return open(player,selected,null,ledger,""); }
    private static UUID open(ServerPlayer player,String selected,UUID reply,UUID ledger,String error) {
        var server = player.serverLevel().getServer(); LivestockService.recover(server);
        var farm = FarmInstanceRegistry.get(server).getFarmForPlayer(player.getUUID()); if (farm == null) return null;
        var nonce = UUID.randomUUID(); sessions.put(player.getUUID(), new Session(nonce, farm.getInstanceId(), server.getTickCount() + 6000L, new HashMap<>()));
        var tag = new CompoundTag(); tag.putString("Kind", "manage"); tag.putUUID("Nonce", nonce); tag.putString("Selected",selected);if(reply!=null)tag.putUUID("ReplyNonce",reply);
        if (!error.isEmpty()) tag.putString("Error", "livestock.stardewcraft." + error);
        if(ledger!=null)tag.putUUID("ReplyLedgerSession",ledger);
        var rows = new ListTag(); var data = LivestockWorldData.get(server);
        var homes = new ListTag(); var buildings = BuildingWorldData.get(server);
        for (var snapshot : buildings.all()) {
            if (!snapshot.farmId().equals(farm.getInstanceId()) || !PrefabDefinitions.available(snapshot)) continue;
            if (!LivestockHomes.housingFamily(snapshot) || LivestockHomes.suspended(buildings, snapshot)) continue;
            var level = LivestockService.level(server, snapshot); if (level == null) continue;
            LivestockHomes.load(level, LivestockHomes.bounds(snapshot));
            if (snapshot.mode() == BuildingRecord.Mode.SELF_BUILT) BuildingResidence.refresh(level, snapshot);
            var home = buildings.find(snapshot.id());
            // A damaged home still belongs in the filter. describe supplies no allowed species
            // until the residence is valid, so it cannot become a transfer destination.
            if (home == null || (!LivestockHomes.accepts(home) && home.phase() != BuildingRecord.Phase.READY)) continue;
            var row = new CompoundTag(); row.putUUID("Id", home.id()); row.putString("Family", home.family().toString()); row.putInt("Tier", home.tier());
            row.putInt("X", home.manager().getX()); row.putInt("Y", home.manager().getY()); row.putInt("Z", home.manager().getZ());
            row.putString("BuildingName", home.displayName()); row.putInt("Used", data.occupancy(home)); row.putInt("Capacity", LivestockHomes.capacity(level,home)); LivestockHomes.describe(row,level,home);
            if (LivestockHomes.receivingBlocked(buildings, home)) row.put("AllowedSpecies", new ListTag());
            homes.add(row);
        }
        var roster = data.all();
        var namesakes = LivestockUiData.namesakes(roster, farm.getInstanceId());
        for (var a : roster) if (a.farm().equals(farm.getInstanceId())) {
            var row = new CompoundTag(); row.putUUID("Id", a.id()); row.putUUID("Home", a.home()); row.putString("Name", a.name());
            row.putString("Species", a.species().id()); row.putInt("SellPrice", a.species().sellPrice(a.care().friendship()));
            if (namesakes.containsKey(a.id())) row.putInt("Namesake", namesakes.get(a.id()));
            LivestockUiData.care(row,a); sessions.get(player.getUUID()).quotes.put(a.id(),new Quote(a.home(), a.name(), a.species().id(), row.getInt("SellPrice")));
            var residence = buildings.find(a.home());
            if (a.livesIn(residence) && !LivestockHomes.suspended(buildings, residence))
                row.putBoolean("Outside", LivestockOutdoors.outside(LivestockService.level(server, residence), residence, a));
            if (!a.livesIn(residence) || residence.phase() == BuildingRecord.Phase.MISSING || OstrichHousing.oldCoop(residence, a.species()))
                row.putString("HomeIssue", "livestock.stardewcraft.awaiting_home");
            else if (residence.residence() != BuildingRecord.Residence.VALID)
                row.putString("HomeIssue", "livestock.stardewcraft.home_needs_facilities");
            if (data.newborn(a.id())) LivestockBirths.describe(row, server, a);
            row.putBoolean("Reproduction", a.reproduction()); row.putBoolean("CanReproduce", a.species().pregnancy()); rows.add(row);
        }
        tag.put("Animals", rows);
        tag.put("Homes", homes); PacketDistributor.sendToPlayer(player, new LivestockShopPayload(tag)); return nonce;
    }
    public static void submit(ServerPlayer player, LivestockManagePayload request) {
        if (request.action().equals("birth")) {
            String result = LivestockBirths.name(player, request.animal(), request.name());
            LivestockShopPayload.namingReply(player, request.nonce(), result.isEmpty() ? "" : "livestock.stardewcraft." + result);
            return;
        }
        if (request.action().equals("open")) {
            if (LivestockShop.validSession(player, request.nonce())) open(player);
            return;
        }
        var session = sessions.get(player.getUUID());
        if (session == null || !session.nonce.equals(request.nonce())) {
            LivestockService.message(player, "management_changed");
            var stale = new CompoundTag();
            stale.putString("Kind", "manage");
            stale.putUUID("ReplyNonce", request.nonce());
            stale.putBoolean("Close", true);
            PacketDistributor.sendToPlayer(player, new LivestockShopPayload(stale));
            return;
        }
        if (request.action().equals("refresh")) {
            open(player, "", request.nonce(), null, "");
            return;
        }
        String result = apply(player, request);
        if (result.equals("expired") || result.equals("unavailable")) result = "management_changed";
        if (!result.isEmpty()) LivestockService.message(player, result);
        open(player,request.action().equals("sell") && result.isEmpty()?"":request.animal().toString(),request.nonce(),null,result);
    }
    public static String apply(ServerPlayer player, LivestockManagePayload request) {
        var server = player.serverLevel().getServer(); LivestockService.recover(server);
        var session = sessions.get(player.getUUID()); var farm = FarmInstanceRegistry.get(server).getFarmForPlayer(player.getUUID());
        if (session == null || farm == null || !session.nonce.equals(request.nonce()) || session.expires < server.getTickCount() || !session.farm.equals(farm.getInstanceId())) return "expired";
        var data = LivestockWorldData.get(server); var animal = data.find(request.animal());
        if (animal == null && session.quotes.containsKey(request.animal())) return "expired";
        if (animal == null || !animal.farm().equals(session.farm)) return "permission";
        var buildings = BuildingWorldData.get(server); if (data.pendingHome(animal.home()) || buildings.transfer(animal.home()) != null || buildings.moveLift(animal.home()) != null) return "unavailable";
        var quote = session.quotes.get(animal.id());
        if (quote == null || !quote.home().equals(animal.home())) return "expired";
        if (data.newborn(animal.id()))
            return request.action().equals("rename") ? LivestockBirths.name(player, animal.id(), request.name()) : "expired";
        switch (request.action()) {
            case "rename" -> {
                if (!quote.name().equals(animal.name())) return "expired";
                String name = request.name().strip();
                if (name.isEmpty() || name.length() > 32 || name.codePoints().anyMatch(c -> Character.isISOControl(c) || c == 0xA7)) return "name_required";
                if (data.nameTaken(animal.farm(), name, animal.id())) return "name_taken";
                data.put(animal.rename(name));
            }
            case "sell" -> {
                if (!quote.name().equals(animal.name()) || !quote.species().equals(animal.species().id())
                        || quote.price() != animal.species().sellPrice(animal.care().friendship())) return "expired";
                String error = LivestockSales.sell(player, data, animal, quote.price());
                if (!error.isEmpty()) return error;
            }
            case "enable", "disable" -> {
                if (!animal.species().pregnancy()) return "unavailable";
                data.put(animal.reproduction(request.action().equals("enable")));
            }
            case "move" -> {
                var home = buildings.find(request.home());
                if (LivestockHomes.receivingBlocked(buildings, home)) return "unavailable";
                if (!home.farmId().equals(session.farm) || !BuildingService.canManage(player, home)) return "permission";
                var level = LivestockService.level(server, home); if (level == null) return "unavailable";
                LivestockHomes.load(level, LivestockHomes.bounds(home));
                if (home.mode() == BuildingRecord.Mode.SELF_BUILT) BuildingResidence.refresh(level, home);
                home = buildings.find(home.id());
                if (LivestockHomes.receivingBlocked(buildings, home) || !LivestockHomes.accepts(level,home, animal.species())) return "unavailable";
                if (!home.id().equals(animal.home()) && data.occupancy(home) >= LivestockHomes.capacity(level,home)) return "full";
                if (LivestockHomes.spawn(level, home, animal.species(), animal.baby()) == null) return "no_floor";
                var previousHome = buildings.find(animal.home());
                boolean sameFarm = previousHome == null || animal.livesIn(previousHome);
                // Only nights actually recorded as paused may be skipped. Other residents
                // still need the same receipt if the missing manager is restored later.
                data.put((sameFarm ? data.resumeResident(animal) : animal).rehome(home.id()));
                if (previousHome == null || (sameFarm && previousHome.phase() == BuildingRecord.Phase.MISSING)) {
                    for (var egg : data.eggs()) {
                        if (!egg.home().equals(animal.home()) || !egg.animal().equals(animal.id())) continue;
                        boolean outdoors = egg.position() != null && (egg.truffle()
                                || previousHome != null && !previousHome.claim().contains(egg.position()));
                        data.product(new LivestockWorldData.Product(egg.id(), egg.animal(), home.id(), egg.large(),
                                egg.quality(), egg.item(), egg.count(), outdoors ? egg.position() : null, egg.stackData()));
                        for (var world : server.getAllLevels()) {
                            var projection = world.getEntity(egg.id());
                            if (projection != null) projection.discard();
                        }
                    }
                }
                for (var world : server.getAllLevels()) { var entity = world.getEntity(animal.id()); if (entity != null) entity.discard(); }
            }
            default -> { return "unavailable"; }
        }
        sessions.remove(player.getUUID()); LivestockService.project(server); return "";
    }
}
