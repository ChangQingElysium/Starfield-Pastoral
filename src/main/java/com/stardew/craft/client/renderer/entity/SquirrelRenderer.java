package com.stardew.craft.client.renderer.entity;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.model.nativebb.BlockbenchEntityRenderer;
import com.stardew.craft.client.model.nativebb.BlockbenchModel;
import com.stardew.craft.entity.passive.WoodlandSquirrel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public final class SquirrelRenderer extends BlockbenchEntityRenderer<WoodlandSquirrel> {
    private static final ResourceLocation GEO = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,"geo/entity/woodland_squirrel.geo.json");
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,"textures/entity/woodland_squirrel.png");
    private static final ResourceLocation MOTION = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,"animations/entity/woodland_squirrel.animation.json");

    public SquirrelRenderer(EntityRendererProvider.Context context) {
        super(context,new BlockbenchModel<>() {
            @Override public ResourceLocation getModelResource(WoodlandSquirrel squirrel) { return GEO; }
            @Override public ResourceLocation getTextureResource(WoodlandSquirrel squirrel) { return SKIN; }
            @Override public ResourceLocation getAnimationResource(WoodlandSquirrel squirrel) { return MOTION; }
        });
    }

    @Override public void render(WoodlandSquirrel squirrel, float yaw, float partial, com.mojang.blaze3d.vertex.PoseStack pose,
                                 net.minecraft.client.renderer.MultiBufferSource buffers, int light) {
        pose.pushPose();
        if (squirrel.climbing()) {
            float sign = squirrel.getYRot() < 0 ? 1 : -1;
            pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(90 * sign));
        }
        super.render(squirrel,yaw,partial,pose,buffers,light);
        pose.popPose();
    }
}
