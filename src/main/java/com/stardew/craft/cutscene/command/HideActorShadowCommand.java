package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;

/** Original hideShadow command for a temporary event actor. */
public record HideActorShadowCommand(String actorTag, boolean hidden) implements EventCommand {
    @Override
    public void start(EventPlayer player) {
        if (player.getActor(actorTag) instanceof EventActorEntity actor) actor.setShadowHidden(hidden);
    }

    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }
}
