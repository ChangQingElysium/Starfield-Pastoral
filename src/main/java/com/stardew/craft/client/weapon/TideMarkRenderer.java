package com.stardew.craft.client.weapon;

import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** The tide mark on marked targets: Neptune's glaive's ring of wave, drawn with the entities. */
public final class TideMarkRenderer {
    private TideMarkRenderer() {}

    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        NeptuneGlaiveVisuals.renderMarks(event);
    }
}
