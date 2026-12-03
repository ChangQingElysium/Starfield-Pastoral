package com.stardew.craft.cutscene.command;

import com.google.gson.JsonObject;
import com.stardew.craft.cutscene.runtime.EventPlayer;

/** Original event motions marked "true" continue during the following dialogue. */
public final class ActorAsyncCommand implements EventCommand {
    private final String actor;
    private final EventCommand motion;

    public ActorAsyncCommand(JsonObject command) {
        actor = command.get("actor").getAsString();
        motion = EventCommandFactory.create(command);
        if (!(motion instanceof MoveActorCommand || motion instanceof ShakeActorCommand || motion instanceof SceneSequenceCommand))
            throw new IllegalArgumentException("Expected an actor motion or route");
    }

    @Override public void start(EventPlayer player) { player.startActorMotion(actor, motion); }
    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }
}
