package com.stardew.craft.cutscene.command;

import com.stardew.craft.client.npcnative.NativeNpcAssets;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;

/** Change the costume in place so the actor keeps their position, identity and dialogue. */
public record SetActorOutfitCommand(String actorTag, String outfit) implements EventCommand {
    @Override
    public void start(EventPlayer player) {
        if (player.getActor(actorTag) instanceof EventActorEntity actor) {
            if (!outfit.isEmpty() && NativeNpcAssets.model(actor.getNpcId() + "_" + outfit) == null)
                throw new IllegalArgumentException("Unknown outfit for " + actor.getNpcId() + ": " + outfit);
            actor.setOutfit(outfit);
        }
    }

    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }
}
