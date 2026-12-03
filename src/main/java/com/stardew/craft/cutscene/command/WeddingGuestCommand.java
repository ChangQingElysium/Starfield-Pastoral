package com.stardew.craft.cutscene.command;

import com.stardew.craft.client.NpcFriendshipClientCache;
import com.stardew.craft.client.hud.StardewTimeHud;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;

/** Weddings.json guest rules, evaluated for the farmer whose ceremony is playing. */
public record WeddingGuestCommand(String npc, double x, double y, double z, float facing) implements EventCommand {
    @Override public void start(EventPlayer story) {
        var spouse = story.getActor("spouse");
        if (spouse == null) throw new IllegalStateException("Wedding has no partner");
        if (spouse instanceof EventActorEntity partner && npc.equals(partner.getNpcId())) return;
        if (story.wedding() != null) {
            if (story.wedding().absent().contains(npc)) return;
        } else if ("kent".equals(npc) && StardewTimeHud.getClientTimeCache().getCurrentYear() < 2) return;
        else if ("sandy".equals(npc) || "dwarf".equals(npc)) {
            var entry = NpcFriendshipClientCache.findByNpcId(npc);
            if (entry == null || !entry.met()) return;
        }
        new SpawnActorCommand(npc, npc, x, y, z, false, facing).start(story);
    }

    @Override public void tick(EventPlayer story) {}
    @Override public boolean isComplete() { return true; }
}
