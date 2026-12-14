package com.stardew.craft.client.renderer.entity;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.glow.PixelCanvas;
import com.stardew.craft.client.weapon.glow.SoftFx;
import com.stardew.craft.entity.passive.AmbientFirefly;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

public final class AmbientFireflyRenderer extends EntityRenderer<AmbientFirefly> {
    private static final ResourceLocation GLOW = new ResourceLocation("stardewcraft:textures/effect/soft/glow.png");

    public AmbientFireflyRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public ResourceLocation getTextureLocation(AmbientFirefly entity) { return GLOW; }
    @Override public void render(AmbientFirefly entity,float yaw,float partial,PoseStack stack,MultiBufferSource buffers,int light) {
        var rotation = PortCamera.cameraOrientation(entityRenderDispatcher);
        var right = new Vector3f(1,0,0).rotate(rotation);
        var up = new Vector3f(0,1,0).rotate(rotation);
        var center = new Vector3f();
        var matrix = stack.last().pose();
        float radius = (entity.getId() & 1) == 0 ? .20f : .25f;
        SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add(false)),matrix,center,right,up,radius,0,0xd6e985,.60f);
        PixelCanvas.square(buffers,matrix,center,right,up,1f/16,0xfff8d6);
    }
}
