package com.stardew.craft.cutscene.command;

import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;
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

    // West-facing town bus. Manifest X runs along the bus and Z runs inward from the door leaves.
    private static Vec3 cabin(double x, double y, double z) {
        var bus = ConcertBusDoorCommand.BUS;
        return new Vec3(bus.getX() + (x - 64) / 16, bus.getY() + y / 16, bus.getZ() + (z - 16) / 16);
    }

    @Override public void start(EventPlayer player) {
        actor = player.getActor(tag);
        if (actor == null || actor.position().distanceTo(cabin(22, 0, -10)) > .32)
            throw new IllegalStateException(tag + " did not reach the concert bus door");
        // Fill the rear first. Twelve footwells and two standing places by the entry.
        double row = slot < 12 ? 106 - 15 * (slot / 2) : 24;
        double side = slot < 12 ? (slot % 2 == 0 ? 14 : 34) : (slot == 12 ? 18 : 33);
        route = new Vec3[]{cabin(22, 0, -4), cabin(22, 10, 4.5), cabin(22, 13, 7.5),
                cabin(22, 16, 10.5), cabin(22, 16, 24), cabin(row, 16, 24), cabin(row, 16, side)};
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
        if (distance <= .09) {
            actor.setPos(route[index++]);
            if (isComplete()) walking(false);
        } else actor.setPos(actor.position().add(delta.scale(.09 / distance)));
    }

    @Override public boolean isComplete() { return route != null && index == route.length; }
}
