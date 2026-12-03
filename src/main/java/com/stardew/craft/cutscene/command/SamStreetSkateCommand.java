package com.stardew.craft.cutscene.command;

import com.google.gson.JsonArray;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Choreography for Town/45. The native clip owns the feet and deck, the street owns travel. */
public final class SamStreetSkateCommand implements EventCommand {
    private record Mark(int tick, Vec3 point) {}
    private final List<Mark> marks = new ArrayList<>();
    private final boolean loose;
    private EventActorEntity actor;
    private int elapsed;
    private int start;

    public SamStreetSkateCommand(boolean loose, JsonArray route) {
        this.loose = loose;
        for (var entry : route) {
            var row = entry.getAsJsonArray();
            marks.add(new Mark(row.get(0).getAsInt(), new Vec3(row.get(1).getAsDouble(),
                    row.get(2).getAsDouble(), row.get(3).getAsDouble())));
        }
        if (marks.size() != (loose ? 2 : 6) || marks.get(0).tick != 0)
            throw new IllegalArgumentException("Missing street skate marks");
        for (int i = 1; i < marks.size(); i++)
            if (marks.get(i).tick <= marks.get(i - 1).tick)
                throw new IllegalArgumentException("Street skate marks must be in time order");
    }

    @Override public void start(EventPlayer player) {
        String tag = loose ? "loose_board" : "sam";
        if (!(player.getActor(tag) instanceof EventActorEntity staged))
            throw new IllegalStateException("Missing street actor " + tag);
        actor = staged;
        start = player.presentationTick();
        new AnimateCommand(tag, "animation.sam.skateboard_" + (loose ? "loose" : "street"), false).start(player);
        actor.setPos(com.stardew.craft.port.PortJava.getFirst(marks).point);
    }

    @Override public void tick(EventPlayer player) {
        int previous = elapsed;
        elapsed = Math.min(player.presentationTick() - start, com.stardew.craft.port.PortJava.getLast(marks).tick);
        int segment = 1;
        while (elapsed > marks.get(segment).tick) segment++;
        var from = marks.get(segment - 1);
        var to = marks.get(segment);
        double t = (elapsed - from.tick) / (double) (to.tick - from.tick);
        Vec3 position;
        if (loose) {
            // Original motion (-8,-10) and acceleration (+.02,+.3) per 60 Hz update.
            double frames = elapsed * 3.0;
            double west = com.stardew.craft.port.PortJava.clamp((8 * frames - .01 * frames * (frames - 1)) / 640, 0, 1);
            position = from.point.lerp(to.point, west);
            double rise = Math.max(0, (10 * frames - .15 * frames * (frames - 1)) / 64);
            position = position.add(0, rise, 0);
        } else {
            double factor = switch (segment) {
                case 1 -> t + .21 * t * (1 - t); // coast loses speed before the preload
                default -> t;
            };
            position = from.point.lerp(to.point, factor);
            if (segment == 3) position = position.add(0, 1.8 * t * (1 - t), 0);
            if (segment == 5) position = new Vec3(position.x,
                    from.point.y + (to.point.y - from.point.y) * t * t, position.z);
            if (elapsed == marks.get(2).tick && previous < elapsed) sound(player, "crafting");
            if (elapsed == marks.get(3).tick && previous < elapsed) sound(player, "hammer");
            if (elapsed == marks.get(5).tick && previous < elapsed) sound(player, "thud_step");
        }
        actor.setPos(position);
    }

    private static void sound(EventPlayer player, String cue) {
        new PlaySoundCommand("stardewcraft:" + cue, 1, 1).start(player);
    }

    @Override public boolean isComplete() { return elapsed >= com.stardew.craft.port.PortJava.getLast(marks).tick; }
}
