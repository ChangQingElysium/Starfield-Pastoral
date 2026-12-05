package com.stardew.craft.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.model.nativebb.BlockbenchEntityRenderer;
import com.stardew.craft.client.model.nativebb.BlockbenchModel;
import com.stardew.craft.entity.passive.CoastalGull;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

import com.stardew.craft.port.PortVertex;
public final class CoastalGullRenderer extends BlockbenchEntityRenderer<CoastalGull> {
    private static final ResourceLocation GEO = asset("geo/entity/coastal_gull.geo.json");
    private static final ResourceLocation SKIN = asset("textures/entity/coastal_gull.png");
    private static final ResourceLocation MOTION = asset("animations/entity/coastal_gull.animation.json");
    private static final ResourceLocation WAKE = asset("textures/block/decor/floating_leaf_ripples_0.png");

    private static ResourceLocation asset(String path) { return new ResourceLocation(StardewCraft.MODID, path); }

    public CoastalGullRenderer(EntityRendererProvider.Context context) {
        super(context, new BlockbenchModel<>() {
            @Override public ResourceLocation getModelResource(CoastalGull bird) { return GEO; }
            @Override public ResourceLocation getTextureResource(CoastalGull bird) { return SKIN; }
            @Override public ResourceLocation getAnimationResource(CoastalGull bird) { return MOTION; }
        });
    }

    @Override public void render(CoastalGull bird, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!bird.floating() || bird.isInvisible()) {
            super.render(bird, yaw, partial, pose, buffers, light);
            return;
        }
        double phase = bird.waterPhase(partial);
        // The ring belongs to the water surface, independent of the bird's bob.
        double progress = phase / .6;
        if (progress < 1) {
            var out = buffers.getBuffer(RenderType.entityTranslucent(WAKE));
            int alpha = (int)(190 * Math.sin(Math.PI * progress));
            float r = (float)(.32 + .42 * progress);
            corner(out,pose,-r,-r,0,0,alpha,light);
            corner(out,pose,-r,r,0,1,alpha,light);
            corner(out,pose,r,r,1,1,alpha,light);
            corner(out,pose,r,-r,1,0,alpha,light);
        }
        pose.pushPose();
        pose.translate(0,-.235 - .016*Math.cos(phase*2*Math.PI),0);
        super.render(bird,yaw,partial,pose,buffers,light);
        pose.popPose();
    }

    private static void corner(VertexConsumer out, PoseStack pose, float x, float z, float u, float v, int alpha, int light) {
        PortVertex.of(out).addVertex(pose.last().pose(),x,.012F,z).setColor(255,255,255,alpha).setUv(u,v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose.last(),0,1,0).endVertex();
    }
}
