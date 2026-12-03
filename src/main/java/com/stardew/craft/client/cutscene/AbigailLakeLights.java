package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class AbigailLakeLights {
    private static final RenderType GLOW = RenderType.entityTranslucentEmissive(
            new ResourceLocation("stardewcraft:textures/event/abigail/lake_glow.png"));
    private record Mote(double x,double y,double z,int xPeriod,int yPeriod,double xRadius,double yRadius) {}

    // Original abbyAtLake sprites, grouped at the lantern and over the water.
    private static final Mote[] MOTES = {
            new Mote(89.05, 81.65, -119.8, 2000, 1600, 0.5, 0.328125),
            new Mote(89.05, 81.65, -119.8, 1000, 1600, 0.25, 0.328125),
            new Mote(89.05, 81.65, -119.8, 2400, 2800, 0.328125, 0.5),
            new Mote(89.05, 81.65, -119.8, 2000, 2400, 0.25, 0.25),
            new Mote(101.0, 81.9, -117.5, 2000, 2600, 0.328125, 0.75),
            new Mote(102.0, 81.9, -117.5, 2000, 2600, 0.5, 0.328125),
            new Mote(102.0, 81.4, -117.5, 4000, 5000, 0.65625, 0.5),
            new Mote(101.5, 82.4, -117.5, 4000, 5500, 0.5, 0.5),
            new Mote(103.5, 82.05, -123, 2400, 3600, 0.5, 0.328125),
            new Mote(104.5, 82.05, -123, 2500, 3600, 0.65625, 0.796875),
            new Mote(104.5, 81.55, -123, 4500, 3000, 0.328125, 0.5),
            new Mote(104.0, 82.55, -123, 5000, 4500, 1.0, 0.75),
            new Mote(112.05, 81.85, -116.8, 2000, 3000, 0.5, 0.328125),
            new Mote(113.05, 81.85, -116.8, 2900, 3200, 0.328125, 0.5),
            new Mote(113.05, 81.35, -116.8, 4200, 3300, 0.25, 0.5),
            new Mote(112.55, 82.35, -116.8, 5100, 4000, 0.5, 0.25)
    };

    private static boolean active() {
        var scene = EventPlayer.get();
        return scene.isRunning() && "abigail_mountain_duet".equals(scene.currentEvent().id());
    }

    @SubscribeEvent public static void mist(ViewportEvent.ComputeFogColor e) {
        if (!active()) return;
        e.setRed(e.getRed() * .72f);
        e.setGreen(e.getGreen() * .79f);
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || !active()) return;
        var mc = Minecraft.getInstance();
        var buffers = mc.renderBuffers().bufferSource();
        var out = buffers.getBuffer(GLOW);
        var camera = e.getCamera();
        var eye = camera.getPosition();
        var stack = e.getPoseStack();
        double ms = 50 * (EventPlayer.get().presentationTick() + e.getPartialTick());
        for (Mote m : MOTES) {
            stack.pushPose();
            stack.translate(m.x - eye.x + m.xRadius * Math.sin(ms * (2.0 * Math.PI) / m.xPeriod),
                    m.y - eye.y + m.yRadius * Math.sin(ms * (2.0 * Math.PI) / m.yPeriod), m.z - eye.z);
            stack.mulPose(camera.rotation());
            vertex(out,stack.last(),-.085f,-.085f,0,1);
            vertex(out,stack.last(),.085f,-.085f,1,1);
            vertex(out,stack.last(),.085f,.085f,1,0);
            vertex(out,stack.last(),-.085f,.085f,0,0);
            stack.popPose();
        }
        buffers.endBatch(GLOW);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float u, float v) {
        PortVertex.of(out).addVertex(pose,x,y,0).setColor(-1).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose,0,0,1).endVertex();
    }
}
