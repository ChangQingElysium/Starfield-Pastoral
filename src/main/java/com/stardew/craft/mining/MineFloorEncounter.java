package com.stardew.craft.mining;

import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;

/** Day/save roll for source MineShaft.loadLevel special rooms. */
enum MineFloorEncounter {
    STANDARD, MONSTERS, SLIMES, PREHISTORIC, QUARRY;

    static MineFloorEncounter choose(ServerLevel level, MineFloorAddress room, OrdinaryMineLayout layout, MineFloorData data, net.minecraft.server.level.ServerPlayer entrant) {
        // Authored reward rooms contain a permanent way down and never become combat gates.
        if (room.number()<=1 || room.number()==120 || data.isTreasureRoom() || layout.metadata.has("downward_entries"))
            return STANDARD;
        int map = layout.metadata.has("source_layout_number")
                ? layout.metadata.get("source_layout_number").getAsInt() : room.number()%40;
        boolean garlic = room.number()<=120 && data.difficulty()==0
                && room.party(level).stream().anyMatch(player->player.hasEffect(ModMobEffects.AVOID_MONSTERS.get()));
        var random = StardewDeterministicRandom.createFromDoubles(StardewTimeManager.get().getAbsoluteDay(),
                level.getSeed()/2L,room.number()*100.0,0,0).asMinecraftSource();
        // A generated room is shared. Use the farm of the player opening it, never
        // a different online farm. Once generated, the saved encounter stays put.
        if (entrant==null) entrant=level.players().stream()
                .filter(p->MineFloorAddress.at(p.blockPosition()).equals(room)).findFirst().orElse(null);
        boolean unlocked=false;
        if (entrant!=null && room.number()<=120) {
            var owner=com.stardew.craft.communitycenter.state.CommunityCenterOwnership.key(entrant.getUUID());
            var farm=com.stardew.craft.player.PlayerDataManager.getPlayerData(owner);
            unlocked=com.stardew.craft.communitycenter.quarry.QuarryBridge.open(entrant)
                    && (farm.hasMailFlag(QuarryMine.VISITED) || farm.hasMailFlagForTomorrow(QuarryMine.VISITED));
        }
        return choose(room.number(),map,garlic,random,unlocked);
    }

    static MineFloorEncounter choose(int floor, int map, boolean garlic, RandomSource random) {
        return choose(floor,map,garlic,random,false);
    }

    static MineFloorEncounter choose(int floor,int map,boolean garlic,RandomSource random,boolean unlocked) {
        int band = map%40;
        if (!garlic && random.nextDouble()<.044 && map%5!=0 && band>5 && band<30
                && band!=19 && map!=47 && map!=51) {
            var encounter = random.nextBoolean()?MONSTERS:SLIMES;
            return floor>126 && random.nextBoolean()?PREHISTORIC:encounter;
        }
        // loadLevel clears both infestation flags after selecting mine_quarryshaft.
        return unlocked && floor>1 && floor<121 && band>1 && map%5!=0 && random.nextDouble()<.044
                ? QUARRY : STANDARD;
    }

    static MineFloorEncounter load(String value, boolean legacyMonsterArea) {
        for (var encounter : values()) if (encounter.name().equals(value)) return encounter;
        return legacyMonsterArea?MONSTERS:STANDARD;
    }
}
