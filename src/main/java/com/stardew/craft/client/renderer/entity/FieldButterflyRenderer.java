package com.stardew.craft.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.entity.passive.FieldButterfly;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class FieldButterflyRenderer extends EntityRenderer<FieldButterfly> {
    public FieldButterflyRenderer(EntityRendererProvider.Context context) { super(context); }

    @Override public ResourceLocation getTextureLocation(FieldButterfly entity) { return ButterflyModels.colour(entity.colour()); }

    @Override public void render(FieldButterfly entity,float yaw,float partial,PoseStack stack,MultiBufferSource buffers,int light) {
        var seconds=((entity.level().getGameTime()+entity.getId())%200+partial)/20.0;
        ButterflyModels.draw(stack,buffers,entity.colour()==397?0xF000F0:light,OverlayTexture.NO_OVERLAY,
                false,entity.colour(),false,Mth.rotLerp(partial,entity.yRotO,entity.getYRot()),.63f,seconds,0xFFFFFFFF);
        super.render(entity,yaw,partial,stack,buffers,light);
    }
}
