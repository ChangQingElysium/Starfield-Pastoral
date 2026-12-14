package com.stardew.craft.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.entity.projectile.MeowmereProjectileEntity;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;


public class MeowmereProjectileRenderer extends EntityRenderer<MeowmereProjectileEntity> {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("stardewcraft", "textures/gui/weapon_skill/meowmere_head.png");

    public MeowmereProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(@SuppressWarnings("null") MeowmereProjectileEntity entity) {
        return TEXTURE;
    }

    @SuppressWarnings("null")
    @Override
    public void render(@SuppressWarnings("null") MeowmereProjectileEntity entity, float entityYaw, float partialTicks, @SuppressWarnings("null") PoseStack poseStack, @SuppressWarnings("null") MultiBufferSource buffer, int packedLight) {
        // The cat is a 3D model drawn with the rest of the meowmere's pixels (MeowmereVisuals / MeowFx), so it can come
        // off the blade tip or out of the symphony's big cat before it eases onto its real path.
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }
}
