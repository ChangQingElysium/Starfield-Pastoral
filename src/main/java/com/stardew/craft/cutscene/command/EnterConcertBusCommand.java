package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;
import com.stardew.craft.desert.BusLayout;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** NavigateActor brings the passenger to the curb. Inside the vehicle the authored steps and aisle
 * replace the coarse exterior vehicle collision. The passenger remains on board until the scene fades. */
public final class EnterConcertBusCommand implements EventCommand {
    private final String tag;
    private final int slot;
    private Mob actor;
    private Vec3[] route;
    private int index;

    public EnterConcertBusCommand(String tag, int slot) {
        if (slot < 0 || slot >= 14) throw new IllegalArgumentException("Unknown concert passenger slot " + slot);
        this.tag = tag;
        this.slot = slot;
    }

    @Override public void start(EventPlayer player) {
        actor = player.getActor(tag);
        var stop = ConcertBusDoorCommand.BUS;
        if (actor == null || actor.position().distanceTo(BusLayout.curb(stop)) > .32)
            throw new IllegalStateException(tag + " did not reach the concert bus door");
        var stairs = BusLayout.steps(stop);
        route = java.util.Arrays.copyOf(stairs, stairs.length + 2);
        // Fill the twelve footwells from the rear, leaving the vestibule clear until last.
        double row = slot < 12 ? 165 - 23 * (slot / 2) : slot == 12 ? 15 : 30;
        double side = slot < 12 ? (slot % 2 == 0 ? 17 : 47) : 36;
        if ("pam".equals(tag)) {
            row = 21;
            side = 17;
        }
        route[stairs.length] = BusLayout.world(stop, row, 18, 32);
        route[stairs.length + 1] = BusLayout.world(stop, row, 18, side);
        index = 0;
        walking(true);
    }

    private void walking(boolean value) {
        if (actor instanceof EventActorEntity npc) npc.setWalking(value);
        if (actor instanceof EventPlayerActorEntity farmer) farmer.setWalking(value);
    }

    @Override public void tick(EventPlayer player) {
        var delta = route[index].subtract(actor.position());
        if (delta.horizontalDistanceSqr() > 1e-6) {
            float yaw = Mth.approachDegrees(actor.getYRot(), (float)Math.toDegrees(Math.atan2(-delta.x, delta.z)), 24);
            actor.setYRot(yaw);
            actor.setYHeadRot(yaw);
            actor.setYBodyRot(yaw);
        }
        double distance = delta.length();
        if (distance <= .12) {
            actor.setPos(route[index++]);
            if (isComplete()) {
                walking(false);
                actor.setYRot(90);
                actor.setYHeadRot(90);
                actor.setYBodyRot(90);
                if (slot < 12 && actor instanceof EventActorEntity npc) npc.sitOnBus("pam".equals(tag));
            }
        } else actor.setPos(actor.position().add(delta.scale(.12 / distance)));
    }

    @Override public boolean isComplete() { return route != null && index == route.length; }
}
