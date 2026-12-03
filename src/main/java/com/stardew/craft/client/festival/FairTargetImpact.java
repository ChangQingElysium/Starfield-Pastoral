package com.stardew.craft.client.festival;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.font.StardewFonts;
import com.stardew.craft.network.payload.FairTargetHitPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import java.util.ArrayList;
import java.util.List;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class FairTargetImpact {
    private record Hit(Vec3 point, int type, long start) {}
    private static final String[] SPRITES = {"basic", "bonus", "deluxe"};
    private static final String[] POINTS = {"1", "2", "5"};
    private static final List<Hit> hits = new ArrayList<>();
    private static ClientLevel world;
    private FairTargetImpact() {}

    public static void hit(FairTargetHitPayload event) {
        var level = Minecraft.getInstance().level;
        if (level == null || event.typeIndex() < 0 || event.typeIndex() >= SPRITES.length) return;
        if (world != level) hits.clear();
        world = level;
        hits.add(new Hit(new Vec3(event.x(), event.y(), event.z()), event.typeIndex(), level.getGameTime()));
    }

    @SubscribeEvent public static void leave(net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        hits.clear();
        world = null;
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || hits.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (world != mc.level || world == null) { hits.clear(); world = null; return; }
        double now = world.getGameTime() + event.getPartialTick();
        hits.removeIf(hit -> now - hit.start() >= 18);
        var buffers = mc.renderBuffers().bufferSource();
        var pose = event.getPoseStack();
        var camera = event.getCamera();
        var font = StardewFonts.dialogue();
        for (var hit : hits) {
            float age = (float)(now - hit.start());
            Vec3 offset = hit.point().subtract(camera.getPosition());
            pose.pushPose();
            pose.translate(offset.x, offset.y, offset.z);
            pose.mulPose(camera.rotation());
            int frame = (int)(age / 1.2f);
            if (frame >= 0 && frame < 3) {
                var texture = new ResourceLocation("stardewcraft", "textures/gui/fair/target_game/target_" + SPRITES[hit.type()] + "_shatter.png");
                var layer = RenderType.text(texture);
                var vertices = buffers.getBuffer(layer);
                var matrix = pose.last().pose();
                float left = frame / 3f, right = (frame + 1) / 3f;
                vertex(vertices, matrix, -.5f, -.5f, left, 1);
                vertex(vertices, matrix, .5f, -.5f, right, 1);
                vertex(vertices, matrix, .5f, .5f, right, 0);
                vertex(vertices, matrix, -.5f, .5f, left, 0);
                buffers.endBatch(layer);
            }
            pose.translate(0, .18 + .065 * age - .0022 * age * age, .035);
            pose.scale(.035f, -.035f, .035f);
            String text = POINTS[hit.type()];
            font.drawInBatch(text, -font.width(text) / 2f, 0, 0xffff8200, true, pose.last().pose(),
                    buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, float x, float y, float u, float v) {
        PortVertex.of(out).addVertex(matrix, x, y, 0).setColor(-1).setUv(u, v).setLight(LightTexture.FULL_BRIGHT).endVertex();
    }
}
