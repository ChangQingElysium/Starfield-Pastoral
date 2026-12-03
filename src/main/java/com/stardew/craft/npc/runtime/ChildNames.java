package com.stardew.craft.npc.runtime;

import com.stardew.craft.building.runtime.BuildingWorldData;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.farm.FarmhouseInterior;
import com.stardew.craft.gingerisland.IslandInstanceSlots;
import com.stardew.craft.horse.StableHorses;
import com.stardew.craft.monster.MonsterDefinitions;
import com.stardew.craft.monster.StardewMonsterEntity;
import com.stardew.craft.pet.PetWorldData;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/** BirthingEvent also checks Data/Characters; PlayerCoupleBirthingEvent only visits the world's characters. */
final class ChildNames {
    private static final Set<String> CHARACTER_KEYS = Set.of(
            "???", "Abigail", "Alex", "Bear", "Birdie", "Bouncer", "Caroline", "Clint",
            "Demetrius", "Dwarf", "Elliott", "Emily", "Evelyn", "George", "Gil", "Governor",
            "Grandpa", "Gunther", "Gus", "Haley", "Harvey", "Henchman", "Jas", "Jodi",
            "Kent", "Krobus", "Leah", "Leo", "Lewis", "Linus", "Marlon", "Marnie",
            "Maru", "Mister Qi", "Morris", "Old Mariner", "Pam", "Penny", "Pierre", "Robin",
            "Sam", "Sandy", "Sebastian", "Shane", "Vincent", "Welwick", "Willy", "Wizard");

    private static final java.util.Map<String,String> BY_ID = CHARACTER_KEYS.stream().collect(
            java.util.stream.Collectors.toUnmodifiableMap(key -> key.toLowerCase(Locale.ROOT).replace(' ','_'),key -> key));

    private ChildNames() {}

    static UUID farm(BuildingWorldData buildings, UUID residence) {
        var cabin = buildings.find(residence);
        return cabin == null ? residence : cabin.farmId();
    }

    static Set<String> occupied(MinecraftServer server, UUID farm, boolean npcFamily, String requested) {
        var names = new HashSet<String>();
        var valley = server.getLevel(ModDimensions.STARDEW_VALLEY);
        if (CHARACTER_KEYS.contains(requested) && (npcFamily || valley != null
                && NpcSpawnManager.isVisibleInWorld(valley,requested.toLowerCase(Locale.ROOT).replace(' ','_'))))
            names.add(requested);

        for (var pet : PetWorldData.get(server).forFarm(farm)) names.add(pet.name);
        StableHorses.get(server).addFarmNames(BuildingWorldData.get(server),farm,names);
        // A player-couple child was already in the farmhouse under this provisional name.
        if (!npcFamily) names.add("Baby");
        if (names.contains(requested)) return names;
        for (var level : server.getAllLevels()) {
            for (var entity : level.getAllEntities()) {
                String name;
                if (entity instanceof StardewNpcEntity npc) {
                    if (npc.getTags().contains(com.stardew.craft.auction.AuctionService.AUCTION_HOST_TAG)) continue;
                    // The canonical IDs used by map residents are lowercase with spaces mapped to underscores.
                    name = BY_ID.getOrDefault(npc.getNpcId(),npc.getNpcId());
                } else if (entity instanceof StardewMonsterEntity monster && monster.initialized()) {
                    name = MonsterDefinitions.sourceName(monster.monsterState().identity());
                } else continue;
                if (requested.equals(name) && sameWorld(level,entity,farm)) {
                    names.add(name);
                    return names;
                }
            }
        }
        return names;
    }

    private static boolean sameWorld(ServerLevel level, Entity entity, UUID farm) {
        if (level.dimension() == IslandInstanceSlots.DIMENSION)
            return IslandInstanceSlots.get(level.getServer()).owner(entity.blockPosition()).filter(farm::equals).isPresent();
        var site = level.dimension() == ModDimensions.STARDEW_VALLEY ? FarmhouseInterior.farmAt(level,entity.blockPosition())
                : com.stardew.craft.mining.DangerousMines.farmAt(level,entity.blockPosition());
        return site == null || site.getInstanceId().equals(farm);
    }
}
