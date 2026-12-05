package com.stardew.craft.animal.runtime;

import com.stardew.craft.building.runtime.*;
import com.stardew.craft.farm.FarmInstanceRegistry;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

/** Pending newborns reserve a real bed until named. */
public final class LivestockBirths {
    private static final Set<UUID> prompted = new HashSet<>();
    private LivestockBirths() {}
    public static void clear() { prompted.clear(); }
    static void roll(MinecraftServer server, com.stardew.craft.farm.FarmInstance farm, int day,
                     StardewDeterministicRandom random) {
        var data = LivestockWorldData.get(server);
        var buildings = BuildingWorldData.get(server);
        for(var home:buildings.all()) {
            if(!home.farmId().equals(farm.getInstanceId()) || !LivestockHomes.allowsPregnancy(home)
                    || !LivestockHomes.accepts(home) || LivestockHomes.suspended(buildings, home)) continue;
            var level = LivestockService.level(server, home);
            if (level == null || data.occupancy(home) >= LivestockHomes.capacity(level, home)) continue;
            var residents=data.all().stream().filter(a->a.livesIn(home)).toList();
            if(residents.isEmpty() || random.nextDouble()>=residents.size()*.0055) continue;
            var parent=residents.get(Math.min(residents.size()-1,(int)(random.nextDouble()*residents.size())));
            // Source chooses among all residents before checking adulthood and reproduction permission.
            if(!parent.baby() && parent.reproduction() && parent.species().known() && parent.species().pregnancy() && com.stardew.craft.api.v1.agriculture.StardewAnimalReproductionRules.allows(new com.stardew.craft.api.v1.agriculture.StardewAnimalReproductionContext(level,home,parent,day))) {
                var baby = newborn(parent, data.allocateRandomId(), day);
                data.put(baby);data.newborn(baby.id(),true);
            }
            break;
        }
    }
    static LivestockRecord newborn(LivestockRecord parent, long randomId, int day) {
        // Keep the name at birth even if the parent is renamed, moved or sold before naming.
        var origin = new CompoundTag();
        origin.putString("BirthParent", parent.name());
        return new LivestockRecord(UUID.randomUUID(), parent.owner(), parent.farm(), parent.home(), "",
                randomId, day, LivestockCare.purchased()).species(parent.species()).extra(origin);
    }

    static void describe(CompoundTag tag, MinecraftServer server, LivestockRecord animal) {
        tag.putBoolean("Newborn", true);
        tag.putString("BirthParent", animal.extra().getString("BirthParent"));
        var buildings = BuildingWorldData.get(server);
        var home = buildings.find(animal.home());
        if (!animal.livesIn(home)) return;
        tag.putString("BuildingName", home.title().getString());
        var level = LivestockService.level(server, home);
        if (level != null && !LivestockHomes.suspended(buildings, home)) {
            tag.putInt("Used", LivestockWorldData.get(server).occupancy(home));
            tag.putInt("Capacity", LivestockHomes.capacity(level, home));
        }
    }

    public static void prompt(ServerPlayer player, UUID id) {
        var data=LivestockWorldData.get(player.serverLevel().getServer()); var animal=data.find(id);
        var farm=FarmInstanceRegistry.get(player.serverLevel().getServer()).getFarmForPlayer(player.getUUID());
        if(animal==null || farm==null || !animal.farm().equals(farm.getInstanceId()) || !data.newborn(id)) return;
        var tag = new CompoundTag();
        tag.putString("Kind", "birth");
        tag.putUUID("Id", id);
        LivestockUiData.describe(tag, animal.species());
        describe(tag, player.server, animal);
        PacketDistributor.sendToPlayer(player, new LivestockShopPayload(tag));
    }
    public static void promptOnline(MinecraftServer server) {
        var data=LivestockWorldData.get(server);
        for(var animal:data.all()) if(data.newborn(animal.id()) && !data.pendingHome(animal.home()) && !prompted.contains(animal.id())) {
            var player=server.getPlayerList().getPlayer(animal.owner());
            if(player!=null) {prompt(player,animal.id());prompted.add(animal.id());}
        }
    }
    public static String name(ServerPlayer player, UUID id, String name) {
        var data=LivestockWorldData.get(player.serverLevel().getServer());var animal=data.find(id);
        var farm=FarmInstanceRegistry.get(player.serverLevel().getServer()).getFarmForPlayer(player.getUUID());
        if (farm == null || animal != null && !animal.farm().equals(farm.getInstanceId())) return "permission";
        if (animal == null || !data.newborn(id)) return "management_changed";
        var buildings = BuildingWorldData.get(player.server);
        if (data.pendingHome(animal.home()) || buildings.transfer(animal.home()) != null
                || buildings.moveLift(animal.home()) != null) return "unavailable";
        name=name.strip();if(name.isEmpty() || name.length()>32 || name.codePoints().anyMatch(c->Character.isISOControl(c)||c==0xA7))return "name_required";if(data.nameTaken(animal.farm(),name,id))return "name_taken";
        data.put(animal.rename(name).rehome(animal.home()));data.newborn(id,false);prompted.remove(id);LivestockService.project(player.serverLevel().getServer());return "";
    }
}
