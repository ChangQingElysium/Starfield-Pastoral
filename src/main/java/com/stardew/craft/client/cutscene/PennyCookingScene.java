package com.stardew.craft.client.cutscene;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
public final class PennyCookingScene {
    private static final RenderType REACTION = RenderType.entityTranslucent(new ResourceLocation(
            StardewCraft.MODID, "textures/event/penny/cook_reaction.png"));
    private static final int[] START_TICKS = {10, 20, 25, 30};
    private static final float[] OFFSETS = {0, .25f, -.25f, 0};

    private PennyCookingScene() {}

    public static void renderDish(NativeNpcPose pose, float yaw, float ground, PoseStack stack,
                                  MultiBufferSource buffers, int light) {
        var left = pose.boneMatrix("forearm_left").transformPosition(new Vector3f(5, 12.8f, -.5f));
        var right = pose.boneMatrix("forearm_right").transformPosition(new Vector3f(-5, 12.8f, -.5f));
        var centre = left.lerp(right, .5f);
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        stack.translate(centre.x / 16, (centre.y + ground + .7) / 16, (centre.z - .7) / 16);
        drawDish(stack, buffers, light);
        stack.popPose();
    }

    public static void drawDish(PoseStack stack, MultiBufferSource buffers, int light) {
        var event = com.stardew.craft.cutscene.runtime.EventPlayer.get().currentEvent();
        boolean popover = event != null && com.stardew.craft.npc.runtime.PennyBedroom.OFFER.equals(event.id());
        float scale = popover ? .60F : .76F;
        stack.scale(scale, scale, scale);
        stack.translate(-.5, 0, -.5);
        var dish = ModBlocks.PLACED_COOKING_FOODS.get(popover ? "strange_bun" : "vegetable_medley").get();
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(dish.defaultBlockState(), stack, buffers,
                light, OverlayTexture.NO_OVERLAY);
    }

    public static void renderReaction(EventPlayerActorEntity actor, float partial, PoseStack stack, MultiBufferSource buffers) {
        float ticks = actor.tastingReactionAge(partial);
        if (ticks < START_TICKS[0] || ticks >= 39) return;
        for (int i = 0; i < START_TICKS.length; i++) {
            float time = ticks - START_TICKS[i];
            if (time < 0 || time >= 9) continue;
            int frame = (int)(time / 1.5f);
            stack.pushPose();
            stack.translate(0, 1.63 + time * .0234, 0);
            stack.mulPose(PortCamera.cameraOrientation(Minecraft.getInstance().getEntityRenderDispatcher()));
            stack.translate(OFFSETS[i], 0, .34);
            var vertices = buffers.getBuffer(REACTION);
            for (int corner = 0; corner < 4; corner++) {
                int u = corner >= 2 ? 1 : 0, v = corner == 1 || corner == 2 ? 1 : 0;
                PortVertex.of(vertices).addVertex(stack.last(), u - .5f, 1 - 2 * v, 0)
                        .setColor(-1).setUv((frame + u) / 6f, v).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(LightTexture.FULL_BRIGHT).setNormal(stack.last(), 0, 0, 1).endVertex();
            }
            stack.popPose();
        }
    }
}
