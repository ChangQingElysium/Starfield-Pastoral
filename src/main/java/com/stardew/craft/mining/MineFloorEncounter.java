package com.stardew.craft.mining;

import com.stardew.craft.effect.ModMobEffects;
import com.stardew.craft.time.StardewTimeManager;
import com.stardew.craft.util.StardewDeterministicRandom;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;

/** Day/save roll for source MineShaft.loadLevel special rooms. */
enum MineFloorEncounter {
    STANDARD, MONSTERS, SLIMES, PREHISTORIC;

    static MineFloorEncounter choose(ServerLevel level, MineFloorAddress room, OrdinaryMineLayout layout, MineFloorData data) {
        // Authored reward rooms contain a permanent way down and never become combat gates.
        if (room.number()<=1 || room.number()==120 || data.isTreasureRoom() || layout.metadata.has("downward_entries"))
            return STANDARD;
        int map = layout.metadata.has("source_layout_number")
                ? layout.metadata.get("source_layout_number").getAsInt() : room.number()%40;
        boolean garlic = room.number()<=120 && data.difficulty()==0
                && room.party(level).stream().anyMatch(player->player.hasEffect(ModMobEffects.AVOID_MONSTERS.get()));
        var random = StardewDeterministicRandom.createFromDoubles(StardewTimeManager.get().getAbsoluteDay(),
                level.getSeed()/2L,room.number()*100.0,0,0).asMinecraftSource();
        return choose(room.number(),map,garlic,random);
    }

    static MineFloorEncounter choose(int floor, int map, boolean garlic, RandomSource random) {
        int band = map%40;
        if (garlic || random.nextDouble()>=.044 || map%5==0 || band<=5 || band>=30
                || band==19 || map==47 || map==51) return STANDARD;
        var encounter = random.nextBoolean()?MONSTERS:SLIMES;
        return floor>126 && random.nextBoolean()?PREHISTORIC:encounter;
    }

    static MineFloorEncounter load(String value, boolean legacyMonsterArea) {
        for (var encounter : values()) if (encounter.name().equals(value)) return encounter;
        return legacyMonsterArea?MONSTERS:STANDARD;
    }
}
