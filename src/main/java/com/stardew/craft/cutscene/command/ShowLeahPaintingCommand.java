package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.npc.runtime.LeahPaintingLesson;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** The forest version of the classic portrait has the original bright blue background. */
public final class ShowLeahPaintingCommand implements EventCommand {
    private final Vec3 origin;
    private final float yaw, scale;
    private boolean shown;

    public ShowLeahPaintingCommand(Vec3 origin, float yaw, float scale) {
        this.origin = origin;
        this.yaw = yaw;
        this.scale = scale;
    }

    private static final List<String> MODELS = List.of("marnie_classic_held", "marnie_pop", "marnie_modern");

    @Override public void tick(EventPlayer player) {
        if (shown) return;
        var choice = CutsceneAnchorRegistry.get(LeahPaintingLesson.PORTRAIT);
        if (choice == null) return;
        var id = ResourceLocation.fromNamespaceAndPath("stardewcraft", "event/leah/painting/" + MODELS.get((int) choice.x));
        new SceneModelPropCommand(List.of(ModelResourceLocation.standalone(id)), 1, origin, yaw, scale,
                "leah_portrait", 0xffffff).start(player);
        shown = true;
    }

    @Override public boolean isComplete() { return shown; }
}
