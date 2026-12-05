package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.farm.WitchNight;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.stardew.craft.port.PortVertex;
/** Fixed-camera flyover. Both poses live in the original cursor sheets already shipped for UI. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class WitchNightArt {
    private static final int CAST = 160;
    private static final RenderType NORMAL = sheet("gui/cursors");
    private static final RenderType GOLD = sheet("gui/cursors2");
    private static final RenderType SPARK = sheet("gui/geode/sparkle");
    private static final RenderType GLOW = sheet("event/abigail/lake_glow");

    private static RenderType sheet(String path) {
        return RenderType.entityTranslucent(new ResourceLocation("stardewcraft",
                "textures/" + path + ".png"));
    }

    private static String scene() {
        var player = EventPlayer.get();
        return player.isRunning() && player.currentEvent() != null ? player.currentEvent().id() : "";
    }

    @SubscribeEvent public static void sound(ClientTickEvent.Post event) {
        String scene = scene();
        if (!WitchNight.isScene(scene) || Minecraft.getInstance().isPaused()) return;
        boolean gold = WitchNight.GOLD.equals(scene);
        var cue = switch (EventPlayer.get().presentationTick()) {
            case 64, CAST + 90 -> gold ? ModSounds.YOBA : ModSounds.CACKLING_WITCH;
            case CAST -> gold ? ModSounds.DISCOVER_MINERAL : ModSounds.DEBUFF_SPELL;
            default -> null;
        };
        if (cue != null) Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(cue.get(), 1, 1));
    }

    private static double bob(float tick) {
        return .16 * Math.sin(tick * Math.PI / (tick > CAST + 60 ? 5.12 : 10.24));
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        String scene = scene();
        if (!WitchNight.isScene(scene)) return;
        var roof = CutsceneAnchorRegistry.get(WitchNight.EVENT);
        if (roof == null) return;
        boolean gold = WitchNight.GOLD.equals(scene);
        float tick = EventPlayer.get().presentationTick() + event.getPartialTick();
        if (tick < 40 || tick > 300) return;
        double x = .4 * (Math.max(0, 120 - tick) - Math.max(0, tick - CAST - 60));
        var camera = event.getCamera();
        var eye = camera.getPosition();
        var towardLens = eye.subtract(roof).multiply(1, 0, 1).normalize();
        var center = roof.add(0, 4.8, 0).add(towardLens.scale(2.4)).subtract(eye);
        double rightX = towardLens.z;
        double rightZ = -towardLens.x;
        var pose = event.getPoseStack();
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(center.x + rightX * x, center.y + bob(tick), center.z + rightZ * x);
        pose.mulPose(camera.rotation());
        quad(buffers.getBuffer(GLOW), pose.last(), 5, 5, 0, 0, 1, 1, gold ? 0x45fff58e : 0x3064ff94);
        buffers.endBatch(GLOW);
        pose.translate(0, 0, .01);
        var sheet = gold ? GOLD : NORMAL;
        float width = gold ? 256 : 704;
        float height = gold ? 320 : 2256;
        float u = gold ? 215 : 277;
        float v = (gold ? 262 : 1886) + (tick >= CAST && tick < CAST + 40 ? 29 : 0);
        quad(buffers.getBuffer(sheet), pose.last(), 3.4f, 2.9f, u / width, v / height,
                (u + 34) / width, (v + 29) / height, -1);
        buffers.endBatch(sheet);
        pose.popPose();

        if (tick < CAST || tick > CAST + 68) return;
        var sparks = buffers.getBuffer(SPARK);
        var random = new java.util.Random(83);
        for (int i = 0; i < 75; i++) {
            int color = random.nextBoolean() ? (gold ? 0xffd700 : 0x00ff00) : (gold ? 0xff9600 : 0x9400d3);
            double drift = (random.nextInt(200) - 100) * .001875;
            float age = tick - CAST - i * .6f;
            if (age < 0 || age >= 22) continue;
            int alpha = (int)(255 * (1 - age / 22));
            int frame = Math.min(7, (int)(age * 8 / 22));
            pose.pushPose();
            double lateral = -1.35 + drift * age;
            pose.translate(center.x + rightX * lateral, center.y + bob(CAST) - .55 - .28 * age,
                    center.z + rightZ * lateral);
            pose.mulPose(camera.rotation());
            quad(sparks, pose.last(), .54f, .54f, frame / 8f, 0, (frame + 1) / 8f, 1, alpha << 24 | color);
            pose.popPose();
        }
        buffers.endBatch(SPARK);
    }

    private static void quad(VertexConsumer out, PoseStack.Pose pose, float width, float height,
                             float u, float v, float right, float bottom, int color) {
        vertex(out, pose, -width / 2, -height / 2, u, bottom, color);
        vertex(out, pose, width / 2, -height / 2, right, bottom, color);
        vertex(out, pose, width / 2, height / 2, right, v, color);
        vertex(out, pose, -width / 2, height / 2, u, v, color);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float u, float v, int color) {
        PortVertex.of(out).addVertex(pose, x, y, 0).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 0, 1).endVertex();
    }
}
