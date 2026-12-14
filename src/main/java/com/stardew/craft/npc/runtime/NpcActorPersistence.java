package com.stardew.craft.npc.runtime;

import com.stardew.craft.entity.npc.StardewNpcEntity;
import com.stardew.craft.time.StardewTimeManager;
import net.minecraft.server.level.ServerLevel;

/** Save the actor's safe physical location independently from the schedule's desired destination. */
public final class NpcActorPersistence {
    private NpcActorPersistence() {}
    static NpcRuntimeState.ActualPosition currentDayPosition(ServerLevel level, NpcRuntimeState state) {
        var actual = state.actualPosition();
        return actual != null && actual.day() == StardewTimeManager.get().getAbsoluteDay()
                && actual.dimension().equals(level.dimension().location().toString()) ? actual : null;
    }

    static void restoreOutfit(ServerLevel level, StardewNpcEntity npc, NpcRuntimeState state) {
        if (state == null || !"island".equals(state.activeScheduleKey())) return;
        var actual = currentDayPosition(level,state);
        if (actual != null && actual.beachAttire()
                && npc.position().distanceToSqr(actual.x(),actual.y(),actual.z()) < .01
                && com.stardew.craft.gingerisland.IslandClimate.contains(level.dimension(),npc.blockPosition())) {
            npc.setBeachAttire(true);
        }
    }

    public static void capture(StardewNpcEntity npc) {
        if (!(npc.level() instanceof ServerLevel level) || npc.isRemoved() || !npc.isAlive()
                || npc.getTags().contains(com.stardew.craft.auction.AuctionService.AUCTION_HOST_TAG)
                || npc.isIslandStandIn() || !npc.onGround() || npc.isInWaterOrBubble() || npc.isPassenger()
                || com.stardew.craft.festival.FestivalNpcController.controlsNpc(npc.getNpcId())) return;
        var data=NpcRuntimeDataManager.get(level);
        if (data.getOrCreate(npc.getNpcId()).rememberPosition(new NpcRuntimeState.ActualPosition(
                level.dimension().location().toString(),npc.getX(),npc.getY(),npc.getZ(),npc.getYRot(),
                StardewTimeManager.get().getAbsoluteDay(),npc.wearsBeachAttire()))) data.setDirty();
    }
}
