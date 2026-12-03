package com.stardew.craft.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.npcnative.*;
import com.stardew.craft.entity.npc.CamelMerchantEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public final class CamelMerchantGeoRenderer extends EntityRenderer<CamelMerchantEntity> {
    private final NativeNpcPoseRenderer renderer = new NativeNpcPoseRenderer();
    private NativeNpcModel cached;
    private NativeNpcPose pose;

    public CamelMerchantGeoRenderer(EntityRendererProvider.Context context) {
        super(context);
        shadowRadius = .35F;
    }

    @Override public ResourceLocation getTextureLocation(CamelMerchantEntity entity) {
        return ResourceLocation.parse(NativeNpcAssets.model("camel_merchant").texture());
    }

    @Override public void render(CamelMerchantEntity entity, float yaw, float partialTick, PoseStack stack,
                                 MultiBufferSource buffers, int light) {
        var model = NativeNpcAssets.model("camel_merchant");
        if (model != cached) {
            pose = new NativeNpcPose(model);
            cached = model;
        }
        pose.reset();
        pose.apply("idle", (entity.tickCount + partialTick) / 20.0);
        double elapsed = entity.gestureAge(partialTick);
        if (elapsed >= 0 && elapsed < entity.gestureDuration())
            pose.apply(entity.isGreeting() ? "greet" : "eyes_closed", elapsed);
        renderer.render(entity, stack, buffers, light, model, pose, entity.yBodyRot);
        super.render(entity, yaw, partialTick, stack, buffers, light);
    }
}
