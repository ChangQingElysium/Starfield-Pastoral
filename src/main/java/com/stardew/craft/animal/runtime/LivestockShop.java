package com.stardew.craft.animal.runtime;

import com.stardew.craft.animal.model.FarmAnimalDefinitions;
import com.stardew.craft.animal.service.AnimalShopService;
import com.stardew.craft.building.runtime.*;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.money.SharedMoneyData;
import com.stardew.craft.player.PlayerStardewDataAPI;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

public final class LivestockShop {
    // FarmAnimals.PurchasePrice 400, Object.salePrice multiplies it by two.
    public static final int CHICKEN_PRICE = 800;
    private record Choice(String entry, LivestockSpecies animal, int price) {}
    private record Session(UUID nonce, long expires, Set<UUID> homes, long generation, Choice choice) {
        Session withChoice(Choice next) { return new Session(nonce, expires, homes, generation, next); }
    }
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private LivestockShop() {}
    public static boolean validSession(ServerPlayer player, UUID nonce) {
        var session = SESSIONS.get(player.getUUID());
        return session != null && session.nonce.equals(nonce) && session.expires >= player.serverLevel().getServer().getTickCount()
                && session.generation == FarmAnimalDefinitions.generation();
    }
    public static void clear() { SESSIONS.clear(); }
    public static UUID openForPlayer(ServerPlayer player) {
        var tag=snapshot(player);PacketDistributor.sendToPlayer(player,new LivestockShopPayload(tag));return tag.getUUID("Nonce");
    }
    private static CompoundTag snapshot(ServerPlayer player) {
        return snapshot(player, false);
    }
    public static void showPhonePrices(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new LivestockShopPayload(snapshot(player, true)));
    }
    private static CompoundTag snapshot(ServerPlayer player, boolean phone) {
        var server = player.serverLevel().getServer(); LivestockService.recover(server);
        var buildings = BuildingWorldData.get(server); var animals = LivestockWorldData.get(server);
        var rows = new ListTag(); var ids = new HashSet<UUID>();
        for (var snapshot : buildings.all()) {
            if (!PrefabDefinitions.available(snapshot) || !BuildingService.canManage(player, snapshot)) continue;
            if (snapshot.phase() != BuildingRecord.Phase.READY && snapshot.phase() != BuildingRecord.Phase.UPGRADING) continue;
            if (!LivestockHomes.housingFamily(snapshot) || LivestockHomes.receivingBlocked(buildings, snapshot)) continue;
            var level = LivestockService.level(server, snapshot); if (level == null) continue;
            LivestockHomes.load(level, LivestockHomes.bounds(snapshot));
            if (snapshot.mode() == BuildingRecord.Mode.SELF_BUILT) BuildingResidence.refresh(level, snapshot);
            var home = buildings.find(snapshot.id());
            if (!LivestockHomes.accepts(home)) continue;
            var row = new CompoundTag(); row.putUUID("Id", home.id()); row.putUUID("Farm", home.farmId()); row.putLong("Revision", home.revision());
            row.putInt("X", home.manager().getX()); row.putInt("Y", home.manager().getY()); row.putInt("Z", home.manager().getZ());
            row.putString("BuildingName",home.displayName()); row.putString("Family", home.family().toString()); row.putInt("Tier", home.tier()); row.putInt("Used", animals.occupancy(home)); row.putInt("Capacity", LivestockHomes.capacity(level,home));
            LivestockHomes.describe(row,level,home);rows.add(row); ids.add(home.id());
        }
        var tag = new CompoundTag();
        if (phone) {
            SESSIONS.remove(player.getUUID());
            tag.putBoolean("PhonePrices", true);
        } else {
            UUID nonce = UUID.randomUUID();
            SESSIONS.put(player.getUUID(), new Session(nonce, server.getTickCount() + 6000L, ids, FarmAnimalDefinitions.generation(), null));
            tag.putUUID("Nonce", nonce);
        }
        tag.put("Homes", rows);
        tag.putInt("Money", PlayerStardewDataAPI.getMoney(player));
        var catalog=new ListTag();
        for(var species:LivestockSpecies.values()) if(species.known() && species.price()>=0) {
            var row = catalogRow(species);
            // A higher tier unlocks the purchase for its farm, including lower-tier compatible homes there.
            var farms = unlockedFarms(rows, species);
            boolean requiredBuilt = !farms.isEmpty();
            boolean homeFound = rows.stream().map(CompoundTag.class::cast).anyMatch(h ->
                    farms.contains(h.getUUID("Farm")) && LivestockHomes.offered(h, row)
                            && h.getInt("Used") < h.getInt("Capacity"));
            String reason=!unlocked(player,species)||!LivestockProjection.supported(player.serverLevel(),species)||!requiredBuilt?"unavailable":!homeFound?"no_home":PlayerStardewDataAPI.getMoney(player)<species.price()?"money":"";
            row.putBoolean("Available",reason.isEmpty());row.putString("Reason",reason);catalog.add(row);
        }
        tag.put("Catalog",catalog);
        return tag;
    }

    static Set<UUID> unlockedFarms(ListTag homes, LivestockSpecies entry) {
        var farms = new HashSet<UUID>();
        for (var value : homes) {
            var home = (CompoundTag) value;
            if (home.getString("Family").equals(entry.family().toString()) && home.getInt("Tier") >= entry.minimumTier())
                farms.add(home.getUUID("Farm"));
        }
        return farms;
    }

    // Only the catalog and phone group variants. Selection and naming show the actual animal.
    static CompoundTag catalogRow(LivestockSpecies species) {
        var row = new CompoundTag();
        LivestockUiData.describe(row, species);
        var definition = FarmAnimalDefinitions.find(species.definitionId());
        if (definition != null) row.putString("NameKey", definition.shopDisplayNameKey());
        row.putInt("Price", species.price());
        return row;
    }

    private static LivestockSpecies roll(ServerPlayer player, LivestockSpecies entry) {
        return LivestockSpecies.parse(AnimalShopService.selectPurchasedAnimalType(entry.definitionId(), player));
    }

    private static CompoundTag describeChoice(Choice choice) {
        var row = new CompoundTag();
        LivestockUiData.describe(row, choice.animal);
        row.putString("Entry", choice.entry);
        row.putBoolean("Baby", choice.animal.matureDays() > 0);
        row.putInt("Price", choice.price);
        if (choice.animal.id().equals("white_cow")) row.putString("NameKey", "livestock.stardewcraft.white_cow");
        return row;
    }

    private static boolean bindChoice(ServerPlayer player, CompoundTag tag, Choice choice) {
        var selected = describeChoice(choice);
        var buildings = BuildingWorldData.get(player.server);
        var homes = tag.getList("Homes", 10);
        var farms = unlockedFarms(homes, LivestockSpecies.parse(choice.entry));
        homes.removeIf(value -> !farms.contains(((CompoundTag) value).getUUID("Farm")));
        for (var value : homes) {
            var row = (CompoundTag) value;
            if (!LivestockHomes.offered(row, selected) || row.getInt("Used") >= row.getInt("Capacity")) continue;
            var home = buildings.find(row.getUUID("Id"));
            var level = home == null ? null : LivestockService.level(player.server, home);
            if (level == null || LivestockHomes.spawn(level, home, choice.animal, selected.getBoolean("Baby")) == null) {
                row.putBoolean("Selectable", false);
                row.putBoolean("NoFloor", true);
            }
        }
        // Keep the choice on retries even if the last usable home was just lost.
        SESSIONS.computeIfPresent(player.getUUID(), (id, current) -> current.withChoice(choice));
        tag.put("Selected", selected);
        return homes.stream().map(CompoundTag.class::cast).anyMatch(h -> LivestockHomes.offered(h, selected));
    }

    public static void select(ServerPlayer player, LivestockSelectionPayload request) {
        var reply = select(player, request.nonce(), request.entry());
        if (reply != null) PacketDistributor.sendToPlayer(player, new LivestockShopPayload(reply));
    }

    public static CompoundTag select(ServerPlayer player, UUID nonce, String entry) {
        var session = SESSIONS.get(player.getUUID());
        if (entry.isEmpty()) {
            if (session != null && session.nonce.equals(nonce))
                SESSIONS.put(player.getUUID(), session.withChoice(null));
            return null;
        }
        if (!validSession(player, nonce)) return reply(new CompoundTag(), nonce, "expired", true);

        // Issue a fresh receipt for each selection. Late replies and cancelled names cannot buy it.
        var tag = snapshot(player);
        var item = tag.getList("Catalog", 10).stream().map(CompoundTag.class::cast)
                .filter(row -> entry.equals(row.getString("Species"))).findFirst().orElse(null);
        if (item == null || !item.getBoolean("Available"))
            return reply(tag, nonce, item == null ? "unavailable" : item.getString("Reason"), true);
        var selected = roll(player, LivestockSpecies.parse(entry));
        if (!selected.known() || !LivestockProjection.supported(player.serverLevel(), selected))
            return reply(tag, nonce, "unavailable", true);
        var choice = new Choice(entry, selected, item.getInt("Price"));
        if (!bindChoice(player, tag, choice)) {
            SESSIONS.computeIfPresent(player.getUUID(), (id, current) -> current.withChoice(null));
            tag.remove("Selected");
            return reply(tag, nonce, "no_home", true);
        }
        return reply(tag, nonce, "", true);
    }

    private static CompoundTag reply(CompoundTag tag, UUID nonce, String result, boolean selection) {
        tag.putUUID("RequestNonce", nonce);
        tag.putString("Result", result);
        if (selection) tag.putString("Kind", "selection");
        return tag;
    }

    public static String purchase(ServerPlayer player, UUID nonce, UUID homeId, long revision, String name) {
        return purchase(player, nonce, homeId, revision, name, LivestockSpecies.WHITE_CHICKEN.id());
    }
    public static String purchase(ServerPlayer player, UUID nonce, UUID homeId, long revision, String name, String speciesId) {
        LivestockSpecies species;
        try { species = LivestockSpecies.parse(speciesId); } catch (IllegalArgumentException invalid) { return "unavailable"; }
        if (!species.known() || species.price() < 0 || !unlocked(player,species)) return "unavailable";
        var server = player.serverLevel().getServer(); LivestockService.recover(server);
        var animals = LivestockWorldData.get(server);
        // The server-issued nonce is also the permanent purchase receipt/animal identity.
        var completed = animals.find(nonce);
        if (completed != null) return completed.owner().equals(player.getUUID()) ? "" : "permission";
        var session = SESSIONS.get(player.getUUID());
        if (!validSession(player, nonce) || !session.homes.contains(homeId)) return "expired";
        var buildings = BuildingWorldData.get(server); var home = buildings.find(homeId);
        if (home == null || !PrefabDefinitions.available(home) || !BuildingService.canManage(player, home)) return "permission";
        var farm = home.farmId();
        boolean requiredBuilt = session.homes.stream().map(buildings::find)
                .anyMatch(b -> b != null && farm.equals(b.farmId()) && BuildingService.canManage(player, b)
                        && !LivestockHomes.receivingBlocked(buildings, b) && LivestockHomes.accepts(b, species)
                        && b.tier() >= species.minimumTier());
        if (!requiredBuilt) return "unavailable";
        if (LivestockHomes.receivingBlocked(buildings, home)) return "unavailable";
        var level = LivestockService.level(server, home); if (level == null) return "unavailable";
        LivestockHomes.load(level, LivestockHomes.bounds(home));
        if (home.mode() == BuildingRecord.Mode.SELF_BUILT) BuildingResidence.refresh(level, home);
        home = buildings.find(homeId);
        if (LivestockHomes.receivingBlocked(buildings, home) || !LivestockHomes.accepts(home) || home.revision() != revision) return "unavailable";
        if (animals.occupancy(home) >= LivestockHomes.capacity(level,home)) return "full";
        name = name.strip();
        if (name.isEmpty() || name.length() > 32 || name.codePoints().anyMatch(c -> Character.isISOControl(c) || c == 0xA7)) return "name_required";
        if (animals.nameTaken(home.farmId(), name, null)) return "name_taken";
        // Direct server callers may buy without opening the picker. Network purchases always bind a choice.
        var choice = session.choice;
        if (choice != null && (!choice.entry.equals(species.id()) || choice.price != species.price())) return "expired";
        var selected = choice == null ? roll(player, species) : choice.animal;
        if (!LivestockProjection.supported(level, selected) || !LivestockHomes.accepts(level, home, selected)) return "unavailable";
        if (LivestockHomes.spawn(level, home, selected, selected.matureDays() > 0) == null) return "no_floor";
        if (PlayerStardewDataAPI.getMoney(player) < species.price()) return "money";
        var animal = new LivestockRecord(nonce, player.getUUID(), home.farmId(), home.id(), name,
                animals.allocateRandomId(), StardewTimeManager.get().getAbsoluteDay(), LivestockCare.purchased()).species(selected);
        // Persist the chosen home, previous occupants and random-id reservation before the debit.
        try {
            if (!animals.recoverPurchase(server)) return "save_failed";
            FarmInstanceRegistry.get(server).checkpoint(server);
            buildings.checkpoint(server);
            animals.checkpoint(server);
            if (!SharedMoneyData.get(server).payForAnimal(player, species.price(), animal)) return "money";
        } catch (java.io.UncheckedIOException failure) {
            com.stardew.craft.StardewCraft.LOGGER.error("Could not save animal purchase {}", nonce, failure);
            return "save_failed";
        }
        SESSIONS.remove(player.getUUID());
        animals.recoverPurchase(server);
        LivestockService.project(server);
        return "";
    }

    private static boolean unlocked(ServerPlayer player,LivestockSpecies species) {
        var d=species.definition();
        return d==null || d.unlockCondition()==null || com.stardew.craft.api.v1.condition.StardewConditions.test(
                d.unlockCondition(),com.stardew.craft.api.v1.condition.StardewConditionContext.forPlayer(player)).result().orElse(false);
    }
    public static CompoundTag confirm(ServerPlayer player, LivestockPurchasePayload request) {
        var nonce = request.nonce();
        var data = LivestockWorldData.get(player.server);
        data.recoverPurchase(player.server);
        var purchased = data.find(nonce);
        if (purchased == null) {
            var session = SESSIONS.get(player.getUUID());
            if (!validSession(player, nonce) || session.choice == null || !session.choice.entry.equals(request.species()))
                return reply(new CompoundTag(), nonce, "expired", false);
            var outcome = purchase(player, nonce, request.home(), request.revision(), request.name(), request.species());
            if (!outcome.isEmpty()) {
                var tag = snapshot(player);
                // A failed name or a lost bed must not roll another animal.
                bindChoice(player, tag, session.choice);
                return reply(tag, nonce, outcome, false);
            }
            purchased = data.find(nonce);
        }
        if (purchased == null || !purchased.owner().equals(player.getUUID()))
            return reply(new CompoundTag(), nonce, "permission", false);
        var tag = new CompoundTag();
        tag.putString("PurchasedName", purchased.name());
        return reply(tag, nonce, "", false);
    }

    public static void submit(ServerPlayer player, LivestockPurchasePayload request) {
        PacketDistributor.sendToPlayer(player, new LivestockShopPayload(confirm(player, request)));
    }
}
