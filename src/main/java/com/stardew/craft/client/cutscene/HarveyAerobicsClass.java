package com.stardew.craft.client.cutscene;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.npcnative.NativeActorAnimation;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.util.HashMap;
import java.util.Map;

/** Caroline's cues and the pupils' individual responses share the music clock. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class HarveyAerobicsClass implements EventCommand {
    private record Beat(int tick, Map<String, Integer> faces, boolean flash) {}
    private record Turn(float from, float arc, int start, int ticks) {}
    private static final String ID = "harvey_aerobics";
    public static final String PIVOT = "aerobics_pivot";
    private static int flashAt = -100;
    private final Beat[] beats;
    private final int duration;
    private final Map<EventActorEntity, Turn> dancers = new HashMap<>();
    private int start;
    private int next;
    private int elapsed;

    public HarveyAerobicsClass(JsonObject script) {
        beats = new Gson().fromJson(script.getAsJsonArray("beats"), Beat[].class);
        duration = script.get("ticks").getAsInt();
    }

    @Override public void start(EventPlayer scene) {
        start = scene.presentationTick();
        flashAt = -100;
        tick(scene);
    }

    @Override public void tick(EventPlayer scene) {
        elapsed = scene.presentationTick() - start;
        while (next < beats.length && beats[next].tick() <= elapsed) {
            Beat beat = beats[next++];
            if (beat.flash()) flashAt = scene.presentationTick();
            for (var entry : beat.faces().entrySet()) {
                var actor = (EventActorEntity) scene.getActor(entry.getKey());
                float arc = Mth.wrapDegrees(entry.getValue() - actor.getYRot());
                if (Math.abs(arc) < .1f) continue;
                int ticks = Math.abs(arc) > 100 ? 10 : 7;
                dancers.put(actor, new Turn(actor.getYRot(), arc, elapsed, ticks));
                actor.setCustomAnimation(PIVOT, false);
                actor.presentationStart = scene.presentationTick();
            }
        }
        dancers.forEach((actor, turn) -> {
            float t = Mth.clamp((float)(elapsed - turn.start()) / turn.ticks(), 0, 1);
            float yaw = turn.from() + turn.arc() * t * t * (3 - 2*t);
            actor.setYRot(yaw);
            actor.setYHeadRot(yaw);
            actor.setYBodyRot(yaw);
            if (isComplete()) actor.clearCustomAnimation();
        });
    }

    /** Use each pupil's own gait for the two weight transfers of a turn, at normal cadence. */
    public static void pose(EventActorEntity actor, NativeNpcPose pose, NativeNpcModel model, float partial) {
        double age = Math.max(0, (EventPlayer.get().presentationTick() - actor.presentationStart + partial) / 20.0);
        String walk = NativeActorAnimation.resolve(model, actor.getNpcId(), "walk");
        if (walk != null && age < .72) {
            double weight = Math.min(Math.min(age / .13, (.72 - age) / .20), 1);
            pose.blend(walk, age, .62 * weight);
        }
        if ("harvey".equals(actor.getNpcId())) {
            NativeActorAnimation.apply(pose, model, "animation.harvey.aerobics_lift", age, false);
        }
    }

    @SubscribeEvent public static void flash(RenderGuiEvent.Post event) {
        var scene = EventPlayer.get();
        if (!scene.isRunning() || !ID.equals(scene.currentEvent().id())) return;
        double age = scene.presentationTick() - flashAt + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        if (age < 0 || age >= 4) return;
        var graphics = event.getGuiGraphics();
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), ((int)(255 * (1-age/4)) << 24) | 0xffffff);
    }

    @Override public boolean isComplete() { return elapsed >= duration; }
}
