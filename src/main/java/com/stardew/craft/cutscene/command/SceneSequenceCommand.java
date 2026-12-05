package com.stardew.craft.cutscene.command;

import com.google.gson.JsonArray;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import java.util.ArrayList;
import java.util.List;

/** Play a route inside a simultaneous group. Every walker advances on their own arrival. */
public final class SceneSequenceCommand implements EventCommand {
    private final List<EventCommand> route = new ArrayList<>();
    private int next;

    public SceneSequenceCommand(List<EventCommand> instructions) {
        route.addAll(instructions);
    }

    public SceneSequenceCommand(JsonArray instructions) {
        for (var element : instructions) {
            var step = EventCommandFactory.create(element.getAsJsonObject());
            if (!(step instanceof NavigateActorCommand || step instanceof EnterConcertBusCommand || step instanceof FaceActorCommand
                    || step instanceof TextAboveHeadCommand || step instanceof PauseCommand || step instanceof SpeakCommand || step instanceof EmoteCommand
                    || step instanceof JumpCommand || step instanceof ActorTransferCommand
                    || step instanceof AnimateCommand || step instanceof PlaySoundCommand || step instanceof RemoveActorCommand))
                throw new IllegalArgumentException("Invalid actor route step " + element);
            route.add(step);
        }
    }

    @Override public void start(EventPlayer player) {
        if (!route.isEmpty()) route.get(0).start(player);
    }

    @Override public void tick(EventPlayer player) {
        if (isComplete()) return;
        var step = route.get(next);
        step.tick(player);
        if (step.isComplete() && ++next < route.size()) route.get(next).start(player);
    }

    @Override public void onSkip(EventPlayer player) {
        if (!isComplete()) route.get(next).onSkip(player);
    }

    @Override public boolean isComplete() { return next == route.size(); }
}
