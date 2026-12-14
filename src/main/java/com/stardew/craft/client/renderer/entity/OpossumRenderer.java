package com.stardew.craft.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.model.nativebb.BlockbenchEntityRenderer;
import com.stardew.craft.client.model.nativebb.BlockbenchModel;
import com.stardew.craft.entity.passive.Opossum;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public final class OpossumRenderer extends BlockbenchEntityRenderer<Opossum> {
    private static final ResourceLocation GEO = ResourceLocation.parse("stardewcraft:geo/entity/opossum.geo.json");
    private static final ResourceLocation COAT = ResourceLocation.parse("stardewcraft:textures/entity/opossum.png");
    private static final ResourceLocation MOTION = ResourceLocation.parse("stardewcraft:animations/entity/opossum.animation.json");

    public OpossumRenderer(EntityRendererProvider.Context context) {
        super(context,new BlockbenchModel<>() {
            @Override public ResourceLocation getModelResource(Opossum animal) { return GEO; }
            @Override public ResourceLocation getTextureResource(Opossum animal) { return COAT; }
            @Override public ResourceLocation getAnimationResource(Opossum animal) { return MOTION; }
        });
    }

    @Override public void render(Opossum animal, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(animal,yaw,partial,pose,buffers,light);
        BushRunnerVisibility.report(animal);
    }
}
