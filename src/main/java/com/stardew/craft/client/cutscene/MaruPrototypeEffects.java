package com.stardew.craft.client.cutscene;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

import com.stardew.craft.port.PortVertex;
/** Original 40 ms electric flash and the eight 80 ms frames of burn relief, anchored to this actor. */
public final class MaruPrototypeEffects {
    private static final RenderType ELECTRIC = sprite("device_shock");
    private static final RenderType RELIEF = sprite("burn_relief");
    private static RenderType sprite(String name) {
        return RenderType.entityTranslucent(new ResourceLocation(StardewCraft.MODID,
                "textures/event/maru/" + name + ".png"));
    }
    public static void render(EventPlayerActorEntity actor, float partial, PoseStack stack, MultiBufferSource buffers) {
        float age = actor.devicePoseAge(partial);
        boolean electric = actor.devicePose() == EventPlayerActorEntity.DevicePose.SHOCK;
        if (!electric && actor.devicePose() != EventPlayerActorEntity.DevicePose.HEALED) return;
        int frame = (int)(age / (electric ? .8F : 1.6F));
        if (electric ? frame >= 20 || frame % 2 != 0 : frame >= 8) return;
        float width = electric ? .87F : 1, height = electric ? 1.78F : 1;
        stack.pushPose();
        stack.translate(0, electric ? .92 : 1.14, 0);
        stack.mulPose(PortCamera.cameraOrientation(Minecraft.getInstance().getEntityRenderDispatcher()));
        // Move the sprite to the near side of the torso, so the actor cannot hide its own effect.
        stack.translate(0, 0, .34);
        var verts = buffers.getBuffer(electric ? ELECTRIC : RELIEF);
        for (int i = 0; i < 4; i++) {
            int u = i >= 2 ? 1 : 0, v = i == 1 || i == 2 ? 1 : 0;
            PortVertex.of(verts).addVertex(stack.last(), (u - .5F) * width, (.5F - v) * height, 0)
                    .setColor(-1).setUv(electric ? u : (frame + u) / 8F, v)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT)
                    .setNormal(stack.last(), 0, 0, 1).endVertex();
        }
        stack.popPose();
    }
}
