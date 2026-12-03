package com.stardew.craft.npc.runtime;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NpcActivityDialogueTest {
    @Test
    void towelDialogueFollowsActualPerformanceAtThisStop() {
        String id = "resort:sam_towel";
        String towel = "ginger_resort_14_27";
        var event = new CompoundTag();
        assertFalse(NpcInteractionService.activityDialogueReady(event, id, towel, 100));
        event.putString("definition", id);
        event.putString("point", towel);
        event.putLong("start", 100);
        event.putInt("enterTicks", 44);
        assertFalse(NpcInteractionService.activityDialogueReady(event, id, towel, 143));
        assertTrue(NpcInteractionService.activityDialogueReady(event, id, towel, 144));
        assertFalse(NpcInteractionService.activityDialogueReady(event, id, "ginger_resort_20_27", 145));
        event.putLong("exit", 150);
        assertFalse(NpcInteractionService.activityDialogueReady(event, id, towel, 150));
    }

    @Test
    void unreadDailyLineSurvivesReloadAndExpiresAfterThatDay() {
        var state = NpcFriendshipDataManager.FriendshipState.fromNbt(new CompoundTag());
        assertFalse(state.hasDeferredDailyDialogue(20));
        state.setLastTalkDayKey(20);
        state.deferDailyDialogue(20);
        state = NpcFriendshipDataManager.FriendshipState.fromNbt(state.toNbt());
        assertTrue(state.hasDeferredDailyDialogue(20));
        assertFalse(state.hasDeferredDailyDialogue(21));
        state.clearDeferredDailyDialogue();
        assertFalse(state.hasDeferredDailyDialogue(20));
        assertEquals(20, state.lastTalkDayKey());
    }
}
