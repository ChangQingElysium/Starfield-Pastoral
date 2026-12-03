package com.stardew.craft.npc.runtime;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class NpcWeddingDateTest {
    private final UUID player = UUID.randomUUID();
    private final UUID farm = UUID.randomUUID();
    private final NpcFriendshipDataManager data = new NpcFriendshipDataManager();

    private void getEngaged() {
        data.getOrCreate(player, "alex").addPoints(2500, 2500);
        assertTrue(data.engage(player, "alex", 28, farm));
    }

    @Test
    void cancellingAnyNpcWeddingReleasesBothPartiesAfterReload() {
        var rival = UUID.randomUUID();
        var house = UUID.randomUUID();
        var candidates = java.util.List.of("abigail","alex","elliott","emily","haley","harvey",
                "leah","maru","penny","sam","sebastian","shane");
        for (int i=0; i<candidates.size(); i++) {
            String npc = candidates.get(i), next = candidates.get((i+1)%candidates.size());
            var data = new NpcFriendshipDataManager();
            data.getOrCreate(player,npc).addPoints(2500,2749);
            data.getOrCreate(rival,npc).addPoints(2500,2749);
            assertTrue(data.engage(player,npc,21,house),npc);
            assertFalse(data.engage(rival,npc,21,house),npc);
            data = NpcFriendshipDataManager.load(data.save(new CompoundTag(),null),null);
            data.get(player,npc).endDating();
            data = NpcFriendshipDataManager.load(data.save(new CompoundTag(),null),null);
            var former = data.get(player,npc);
            assertFalse(former.isDating(),npc);
            assertEquals(1250,former.points(),npc);
            assertEquals(0,former.weddingDay(),npc);
            assertFalse(data.finishWedding(player,21),npc);
            assertTrue(data.engage(rival,npc,25,house),npc);
            data.getOrCreate(player,next).addPoints(2500,2749);
            assertTrue(data.engage(player,next,25,house),next);
            assertEquals(npc,data.committedPartner(rival));
            assertEquals(next,data.committedPartner(player));
        }
    }

    @Test
    void ceremonyMayFinishOnTheScheduledDayButNeverEarly() {
        getEngaged();
        assertFalse(data.finishWedding(player, 27));
        assertFalse(data.get(player, "alex").isMarried());
        assertEquals(28, data.get(player, "alex").weddingDay());
        assertTrue(data.finishWedding(player, 28));
        assertTrue(data.get(player, "alex").isMarried());
        assertEquals(28, data.get(player, "alex").weddingDay());
    }

    @Test
    void overdueEngagementRecordsActualDayAcrossSaveReloadAndRepeatedCompletion() {
        getEngaged();
        var restored = NpcFriendshipDataManager.load(data.save(new CompoundTag(), null), null);
        assertEquals(28, restored.get(player, "alex").weddingDay());
        assertTrue(restored.finishWedding(player, 32));
        var saved = restored.save(new CompoundTag(), null);
        assertEquals(farm, saved.getCompound("Player_0").getCompound("Npc_0").getUUID("HomeFarm"));
        var married = NpcFriendshipDataManager.load(saved, null);
        assertTrue(married.get(player, "alex").isMarried());
        assertFalse(married.finishWedding(player, 35));
        assertEquals(32, married.get(player, "alex").weddingDay());
    }

    @Test
    void existingMarriedSaveKeepsItsOnlyRecordedDate() {
        var npc = new CompoundTag();
        npc.putString("NpcId", "alex");
        npc.putBoolean("Married", true);
        npc.putInt("WeddingDay", 14);
        var farmer = new CompoundTag();
        farmer.putUUID("UUID", player);
        farmer.putInt("NpcCount", 1);
        farmer.put("Npc_0", npc);
        var legacy = new CompoundTag();
        legacy.putInt("PlayerCount", 1);
        legacy.put("Player_0", farmer);

        var restored = NpcFriendshipDataManager.load(legacy, null);
        assertEquals(player, restored.spouseOwner("alex"));
        assertFalse(restored.finishWedding(player, 80));
        assertEquals(14, restored.get(player, "alex").weddingDay());
    }
}
