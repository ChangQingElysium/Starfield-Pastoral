package com.stardew.craft.communitycenter;

import com.stardew.craft.api.v1.interaction.StardewInteractionHintType;
import net.minecraft.server.level.ServerPlayer;

/** Viewer-specific interaction on a cinema actor. */
public interface CinemaInteractionTarget {
    boolean canInteract(ServerPlayer viewer);

    default StardewInteractionHintType hintType() {
        return StardewInteractionHintType.TALK;
    }
}
