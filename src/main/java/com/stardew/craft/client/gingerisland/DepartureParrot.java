package com.stardew.craft.client.gingerisland;

import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.gingerisland.LeoIslandHeartEvents;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class DepartureParrot {
    private static final Vec3 RAIL = new Vec3(170.5,61,1918.5);
    private static UUID leo;
    private static String action = "";
    private static int started;

    private DepartureParrot() {}

    public static void cue(EventPlayer event, String next) {
        var actor = event.getActor("leo");
        if (actor == null) return;
        leo = actor.getUUID();
        action = next;
        started = event.presentationTick();
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent stage) {
        if (leo == null || stage.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var event = EventPlayer.get();
        var actor = event.getActor("leo");
        if (!event.isRunning() || !LeoIslandHeartEvents.DEPARTURE.equals(event.currentEvent().id())
                || actor == null || !leo.equals(actor.getUUID())) {
            leo = null;
            return;
        }
        var mc = Minecraft.getInstance();
        var bird = ParrotConstruction.parrot(0);
        if (mc.level == null || bird == null) return;
        double age = Math.max(0, event.presentationTick() - started + stage.getPartialTick());
        // The rail of the scene's island copy (anchor origin is zero on the authored copy).
        var origin = com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry.get("ginger_island_origin");
        var rail = origin == null ? RAIL : RAIL.add(origin);
        double x = rail.x, y = rail.y, z = rail.z, yaw = -90;
        String clip = "perched_idle";
        double sample = age / 20;
        if (action.equals("arrive") && age < 40) {
            // The bird crosses the water first, brakes above the rail and folds its wings as its feet settle.
            double u = com.stardew.craft.port.PortJava.clamp(age / 40, 0, 1);
            x -= 8 * (1-u)*(1-u);
            y += 2.8 * (1 - u*u*(3-2*u));
            z -= 1.4 * (1-u);
            clip = age < 32 ? "fly_fast" : "land_on_perch";
            sample = age < 32 ? age/20 : ((age-32)/8) * bird.model().clips().get("animation.parrot.land_on_perch").length();
        } else if (action.equals("call")) {
            clip = "squawk";
        } else if (action.equals("leave")) {
            if (age > 100) return;
            double speed = Math.min(age / 9, 1);
            double distance = age < 9 ? age*age/18 : age-4.5;
            x += distance*.16;
            y += distance*.23;
            z -= distance*.2;
            yaw = Mth.rotLerp((float)speed, -90, -142);
            clip = age < 8 ? "takeoff" : "fly_fast";
            sample = age < 8 ? (age/8) * bird.model().clips().get("animation.parrot.takeoff").length() : (age-8)/20;
        }
        if (clip.equals("fly_fast") || clip.equals("perched_idle")) {
            sample %= bird.model().clips().get("animation.parrot." + clip).length();
        }
        var cam = stage.getCamera().getPosition();
        var buffers = mc.renderBuffers().bufferSource();
        int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(x,y+.25,z));
        ParrotConstruction.drawBird(bird,stage.getPoseStack(),buffers,light,x-cam.x,y-cam.y,z-cam.z,yaw,clip,sample,1);
        buffers.endBatch();
    }
}
