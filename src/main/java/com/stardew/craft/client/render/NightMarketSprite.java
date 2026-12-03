package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

import com.stardew.craft.port.PortVertex;
/** Camera-facing world sprite from the shared 512 × 640 night market atlas. */
final class NightMarketSprite {
    private NightMarketSprite() {}

    static void draw(PoseStack pose,MultiBufferSource.BufferSource buffers,Vec3 eye,double x,double y,double z,
                               int u,int v,int w,int h,float width,int color) {
        pose.pushPose();pose.translate(x-eye.x,y-eye.y,z-eye.z);
        pose.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
        var layer=RenderType.entityTranslucentEmissive(MermaidSongEffects.SPRITES);
        var out=buffers.getBuffer(layer);
        float half=width/2, height=width*h/w;
        for (int i=0;i<4;i++) {
            boolean right=i>=2, top=i==0||i==3;
            PortVertex.of(out).addVertex(pose.last(),right?half:-half,top?height:0,0).setColor(color)
                    .setUv((u+(right?w:0))/512f,(v+(top?0:h))/640f).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(),0,0,1).endVertex();
        }
        pose.popPose();
    }
}
