package com.stardew.craft.client.cutscene;

import com.stardew.craft.port.PortCamera;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.render.BooksellerDecorBlockEntityRenderer;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.stardew.craft.port.PortVertex;
/** Railroad 528052. The basket floor is seven model pixels above the balloon's base. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class HarveyBalloonScene implements EventCommand {
    private static final Vec3 LANDING = new Vec3(6, 85, -189.5);
    // The temporary sky map opens above the town after the departure fade.
    private static final double SOUTHWARD_FLIGHT = 96;
    private static boolean sky;
    private static final float SCALE = .84f;
    private static final double FLOOR = 7 * SCALE / 16;
    private static final int LAND_TICKS = 128;
    private static final int LIFT_TICKS = 280;
    private static final ResourceLocation BIRDS = new ResourceLocation(
            StardewCraft.MODID, "textures/event/harvey/balloon_birds.png");
    private static HarveyBalloonScene flight;
    private static HarveyBalloonScene gate;
    private static int birdsStart = -1;
    private static int birdsOffset;
    private final String phase;
    private final int duration;
    private double from, to;
    private int start, elapsed;

    public HarveyBalloonScene(String phase) {
        this.phase = phase;
        duration = switch (phase) {
            case "land" -> LAND_TICKS;
            case "lift" -> LIFT_TICKS;
            case "open", "close" -> 12;
            case "sky", "birds", "birds_return" -> 0;
            default -> throw new IllegalArgumentException("Unknown balloon phase " + phase);
        };
    }

    @Override public void start(EventPlayer story) {
        start = story.presentationTick();
        elapsed = 0;
        if (phase.equals("sky")) {
            sky = true;
            for (var tag : new String[]{"harvey", "fake_player"}) {
                var rider = story.getActor(tag);
                if (rider != null) rider.moveTo(rider.getX(), rider.getY(), rider.getZ() + SOUTHWARD_FLIGHT,
                        rider.getYRot(), rider.getXRot());
            }
            return;
        }
        if (duration == 0) {
            birdsStart = start;
            birdsOffset = phase.equals("birds_return") ? 2 : 0;
            return;
        }
        if (phase.equals("open") || phase.equals("close")) {
            gate = this;
            return;
        }
        boolean landing = phase.equals("land");
        if (landing) gate = null;
        from = landing ? LANDING.y + 12 : LANDING.y;
        to = landing ? LANDING.y : LANDING.y + 26.25;
        flight = this;
        moveRiders(story, from);
    }

    @Override public void tick(EventPlayer story) {
        if (duration == 0) return;
        elapsed = Math.min(duration, story.presentationTick() - start);
        if (this != gate) moveRiders(story, altitude(elapsed));
    }

    private static float gateAngle(float time) {
        if (gate == null) return 0;
        float t = Mth.clamp((time - gate.start) / gate.duration, 0, 1);
        float fraction = t * t * (3 - 2 * t);
        return 110 * (gate.phase.equals("open") ? fraction : 1 - fraction);
    }

    private double altitude(double age) {
        return Mth.lerp(Mth.clamp(age / duration, 0, 1), from, to);
    }

    private void moveRiders(EventPlayer story, double y) {
        if (phase.equals("land")) moveRider(story, "marcello", y);
        else {
            moveRider(story, "harvey", y);
            moveRider(story, "fake_player", y);
        }
    }

    private static void moveRider(EventPlayer story, String name, double y) {
        var rider = story.getActor(name);
        if (rider != null) rider.setPos(rider.getX(), y + FLOOR, rider.getZ());
    }

    @Override public boolean isComplete() { return elapsed >= duration; }

    public static boolean aboveWeather() { return sky; }

    private static double basketZ() { return LANDING.z + (sky ? SOUTHWARD_FLIGHT : 0); }

    public static void clear() {
        sky = false;
        flight = null;
        gate = null;
        birdsStart = -1;
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (flight == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var story = EventPlayer.get();
        var mc = Minecraft.getInstance();
        if (mc.level == null || !story.isRunning() || !"harvey_balloon".equals(story.currentEvent().id())) return;
        float partial = event.getPartialTick();
        float time = story.presentationTick() - 1 + partial;
        double y = flight.altitude(time - flight.start);
        var eye = event.getCamera().getPosition();
        var pose = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(LANDING.x - eye.x, y - eye.y, basketZ() - eye.z);
        pose.scale(SCALE, SCALE, SCALE);
        pose.translate(-.5, 0, -.5);
        int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(LANDING.x, y + 1, basketZ()));
        BooksellerDecorBlockEntityRenderer.drawParts("bookseller_balloon", pose, buffers, light,
                OverlayTexture.NO_OVERLAY, gateAngle(time));
        pose.popPose();
        buffers.endBatch(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        if (birdsStart >= 0) drawBirds(event, story.presentationTick() + partial - birdsStart, light);
    }

    // Original sky flock, drawn at two depths. Its six wing frames change every 100 ms.
    // Source rows are separated by one tile. Bird eight trails the near flock.
    private static final int[] DELAY_MS = {1500,1250,1100,1000,1080,1300,1450,5450,500,250,100,0,80,300,450};
    private static final int[] COLUMN = {48,47,46,45,46,47,48,46,48,47,46,45,46,47,48};
    private static final int[] ROW = {12,13,14,15,16,17,18,15,10,11,12,13,14,15,16};
    private static void drawBirds(RenderLevelStageEvent event, float age, int light) {
        var eye = event.getCamera().getPosition();
        var pose = event.getPoseStack();
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        var type = RenderType.entityCutoutNoCull(BIRDS);
        var vertices = buffers.getBuffer(type);
        // The source strip faces left. Project the eastbound flight onto the
        // billboard's horizontal axis so a reverse camera cannot reverse the birds.
        boolean mirror = new org.joml.Vector3f(1, 0, 0).rotate(PortCamera.rotation(event.getCamera())).x > 0;
        for (int i = 0; i < DELAY_MS.length; i++) {
            float t = age - DELAY_MS[i] / 50f;
            if (t < 0 || t > 300) continue;
            boolean far = i >= 8;
            int row = ROW[i] - 12;
            double speed = far ? .09375 : i == 7 ? .1875 : .140625;
            double x = LANDING.x - 13 - (COLUMN[i] - 45) + t * speed;
            double z = basketZ() + (far ? 18 : 11) + row * .55;
            double y = LANDING.y + 27.5 + (far ? 3 : 0) + birdsOffset - .22 * row;
            pose.pushPose();
            pose.translate(x - eye.x, y - eye.y, z - eye.z);
            pose.mulPose(PortCamera.rotation(event.getCamera()));
            float w = far ? .325f : .65f, h = w * 22 / 24;
            float u = ((int)(t / 2) % 6) / 6f;
            var p = pose.last();
            for (int corner = 0; corner < 4; corner++) {
                boolean right = corner == 1 || corner == 2, top = corner >= 2;
                PortVertex.of(vertices).addVertex(p, right ? w : -w, top ? h : -h, 0)
                        .setColor(-1).setUv(right != mirror ? u + 1 / 6f : u, top ? 0 : 1)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, 1).endVertex();
            }
            pose.popPose();
        }
        buffers.endBatch(type);
    }
}
