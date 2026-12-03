package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Anchor beneath the canopy on the plaza floor. Guests approach from the south. */
public record WeddingSceneryCommand(Vec3 origin) implements EventCommand {
    private static final ModelResourceLocation ARBOR = model("ceremony_arbor");
    private static final ModelResourceLocation FLOWERS = model("ceremony_flowers");

    private static ModelResourceLocation model(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("stardewcraft", "event/wedding/" + name));
    }

    @Override public void start(EventPlayer story) {
        if (story.wedding() != null) {
            for (int i = 0; i < story.wedding().guests().size(); i++) {
                // Other farmers stand in the aisle-side rear rows, facing the officiant.
                String tag = "$wedding_guest_" + i;
                double x = (i % 2 == 0 ? 1 : -1) * (1.4 + i % 8 / 2 * 1.05);
                new SpawnActorCommand(tag, "player", origin.x + x, origin.y, origin.z + 8.5 + i / 8 * 1.1,
                        false, 180).spawn(story, story.wedding().guests().get(i));
            }
        }
        // The six-block arbor is baked at quarter size to fit Java model coordinates.
        new SceneModelPropCommand(ARBOR, origin, 0, 4).start(story);
        for (int x : new int[]{-4, 4}) {
            for (int z : new int[]{1, 8}) {
                new SceneModelPropCommand(FLOWERS, origin.add(x, 0, z), 0, 1).start(story);
            }
        }
    }

    @Override public void tick(EventPlayer story) {}
    @Override public boolean isComplete() { return true; }
}
