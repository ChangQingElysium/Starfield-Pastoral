package com.stardew.craft.client.weapon;

import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * The galaxy dagger's mark is drawn by {@link com.stardew.craft.client.weapon.glow.GalaxyDaggerSkillFx}:
 * the star mark ticking round in front of the target, with the three nails at its corners. This
 * hook stays so the level-render wiring is unchanged.
 */
public final class GalaxyDaggerMarkRenderer {
    private GalaxyDaggerMarkRenderer() {}

    public static void onRenderLevel(RenderLevelStageEvent event) {}
}
