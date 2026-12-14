package com.stardew.craft.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.model.nativebb.BlockbenchEntityRenderer;
import com.stardew.craft.client.model.nativebb.BlockbenchModel;
import com.stardew.craft.entity.passive.WildRabbit;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public final class WildRabbitRenderer extends BlockbenchEntityRenderer<WildRabbit> {
    private static final ResourceLocation GEO = ResourceLocation.parse("stardewcraft:geo/entity/wild_rabbit.geo.json");
    private static final ResourceLocation BROWN = ResourceLocation.parse("stardewcraft:textures/entity/wild_rabbit.png");
    private static final ResourceLocation WINTER = ResourceLocation.parse("stardewcraft:textures/entity/wild_rabbit_winter.png");
    private static final ResourceLocation MOTION = ResourceLocation.parse("stardewcraft:animations/entity/wild_rabbit.animation.json");

    public WildRabbitRenderer(EntityRendererProvider.Context context) {
        super(context,new BlockbenchModel<>() {
            @Override public ResourceLocation getModelResource(WildRabbit rabbit) { return GEO; }
            @Override public ResourceLocation getTextureResource(WildRabbit rabbit) { return rabbit.winter() ? WINTER : BROWN; }
            @Override public ResourceLocation getAnimationResource(WildRabbit rabbit) { return MOTION; }
        });
    }

    @Override public void render(WildRabbit rabbit, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(rabbit,yaw,partial,pose,buffers,light);
        BushRunnerVisibility.report(rabbit);
    }
}
