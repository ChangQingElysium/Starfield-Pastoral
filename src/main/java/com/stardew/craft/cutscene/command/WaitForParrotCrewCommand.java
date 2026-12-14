package com.stardew.craft.cutscene.command;

import com.stardew.craft.client.gingerisland.HutActors;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.gingerisland.IslandParrotWorks;

/** Hold the event camera until the server has built the site and its last bird has departed. */
public final class WaitForParrotCrewCommand implements EventCommand {
    private final IslandParrotWorks site;
    private boolean done;

    public WaitForParrotCrewCommand(String site) {
        this.site = IslandParrotWorks.valueOf(site);
    }

    @Override public void tick(EventPlayer player) {
        // Island instances are shifted copies; the crew works at this copy's perch.
        var origin = com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.get("ginger_island_origin");
        var perch = origin == null ? site.perch : site.perch.offset((int) origin.x, (int) origin.y, (int) origin.z);
        done = HutActors.crewDeparted(perch);
    }
    @Override public boolean isComplete() { return done; }
}
