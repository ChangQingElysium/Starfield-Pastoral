package com.stardew.craft.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import com.stardew.craft.client.model.entity.CrowGeoModel;
import com.stardew.craft.entity.passive.CrowEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import com.stardew.craft.client.model.nativebb.BlockbenchEntityRenderer;

public class CrowEntityRenderer extends BlockbenchEntityRenderer<CrowEntity> {
    public CrowEntityRenderer(EntityRendererProvider.Context context) {
        super(context, new CrowGeoModel());
        this.shadowRadius = 0.2F;
    }

    @Override
    public void render(CrowEntity bird, float yaw, float partialTick, PoseStack stack,
                       MultiBufferSource buffers, int light) {
        // The 15.44-unit standing pose should fit the existing half-block bird.
        stack.pushPose();
        stack.scale(0.52F, 0.52F, 0.52F);
        super.render(bird, yaw, partialTick, stack, buffers, light);
        stack.popPose();
    }
}
