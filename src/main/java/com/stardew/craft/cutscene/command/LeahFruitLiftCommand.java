package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Forest/52. Move Leah and the supporting hands on one clock, including the return to ground. */
public final class LeahFruitLiftCommand implements EventCommand {
    private final boolean raising;
    private Mob leah;
    private EventPlayerActorEntity farmer;
    private Vec3 start;
    private int tick;

    public LeahFruitLiftCommand(boolean raising) {
        this.raising = raising;
    }

    @Override public void start(EventPlayer scene) {
        leah = scene.getActor("leah");
        if (leah == null || !(scene.getActor("farmer") instanceof EventPlayerActorEntity actor)) return;
        farmer = actor;
        start = leah.position();
        farmer.supportingLeah = true;
        tick = 0;
    }

    @Override public void tick(EventPlayer scene) {
        if (farmer == null) return;
        tick++;
        // First find a grip underneath her hips. Reverse this same path before releasing.
        float phase = raising ? tick : 20 - tick;
        float reach = Mth.clamp(phase / 6f, 0, 1);
        float rise = Mth.clamp((phase - 6f) / 14f, 0, 1);
        rise = rise * rise * (3 - 2 * rise);
        farmer.previousLiftHeight = farmer.liftHeight;
        farmer.previousGripWeight = farmer.gripWeight;
        farmer.liftHeight = rise;
        farmer.gripWeight = reach * reach * (3 - 2 * reach);
        double offset = raising ? rise : rise - 1;
        leah.setPos(start.x + .13 * offset, start.y + 1.03 * offset, start.z);
        if (tick == 20 && !raising) farmer.supportingLeah = false;
    }

    @Override public boolean isComplete() { return farmer == null || tick >= 20; }
}
