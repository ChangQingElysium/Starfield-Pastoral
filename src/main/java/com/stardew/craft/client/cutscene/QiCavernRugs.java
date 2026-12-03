package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.secretnote.SecretNoteStoryTriggerService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.stardew.craft.port.PortVertex;
/** Textile surfaces from the two original qiCave scenery layers, at their source tile offsets. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class QiCavernRugs {
    private record Rug(RenderType type, float x, float z, float width, float depth) {
        Rug(String texture, int pixelX, int pixelZ, int width, int depth) {
            this(RenderType.entityCutoutNoCull(new ResourceLocation("stardewcraft",
                    "textures/event/qi_cavern/" + texture + ".png")), pixelX / 16f, pixelZ / 16f, width / 16f, depth / 16f);
        }
    }

    private static final Rug[] RUGS = {
            new Rug("blue_rug", 151, 99, 87, 44),
            new Rug("runner", 99, 113, 16, 47),
            new Rug("green_rug", 119, 146, 78, 30)
    };

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var scene = EventPlayer.get().currentEvent();
        if (scene == null || !SecretNoteStoryTriggerService.EVENT.equals(scene.id())) return;
        var origin = CutsceneAnchorRegistry.get("qi_cave");
        var mc = Minecraft.getInstance();
        if (origin == null || mc.level == null) return;

        var camera = event.getCamera().getPosition();
        var stack = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        stack.pushPose();
        stack.translate(origin.x - camera.x, origin.y + 1.05 / 16 - camera.y, origin.z - camera.z);
        for (var rug : RUGS) {
            var out = buffers.getBuffer(rug.type);
            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(
                    origin.add(rug.x + rug.width / 2, 1, rug.z + rug.depth / 2)));
            var pose = stack.last();
            corner(out, pose, rug.x, rug.z, 0, 0, light);
            corner(out, pose, rug.x, rug.z + rug.depth, 0, 1, light);
            corner(out, pose, rug.x + rug.width, rug.z + rug.depth, 1, 1, light);
            corner(out, pose, rug.x + rug.width, rug.z, 1, 0, light);
            buffers.endBatch(rug.type);
        }
        stack.popPose();
        QiCavernSerpents.render(event, mc, origin);
    }

    private static void corner(VertexConsumer out, PoseStack.Pose pose, float x, float z, float u, float v, int light) {
        PortVertex.of(out).addVertex(pose, x, 0, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, 0, 1, 0).endVertex();
    }
}
