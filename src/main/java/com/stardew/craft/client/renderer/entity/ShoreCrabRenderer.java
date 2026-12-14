package com.stardew.craft.client.renderer.entity;

import net.minecraft.client.renderer.RenderType;
import com.stardew.craft.client.model.nativebb.BlockbenchEntityRenderer;
import com.stardew.craft.client.model.nativebb.BlockbenchModel;
import com.stardew.craft.entity.passive.ShoreCrab;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public final class ShoreCrabRenderer extends BlockbenchEntityRenderer<ShoreCrab> {
    private static final ResourceLocation GEO = ResourceLocation.parse("stardewcraft:geo/entity/shore_crab.geo.json");
    private static final ResourceLocation COAT = ResourceLocation.parse("stardewcraft:textures/entity/shore_crab.png");
    private static final ResourceLocation MOTION = ResourceLocation.parse("stardewcraft:animations/entity/shore_crab.animation.json");

    public ShoreCrabRenderer(EntityRendererProvider.Context context) {
        super(context,new BlockbenchModel<>() {
            @Override public ResourceLocation getModelResource(ShoreCrab animal) { return GEO; }
            @Override public ResourceLocation getTextureResource(ShoreCrab animal) { return COAT; }
            @Override public ResourceLocation getAnimationResource(ShoreCrab animal) { return MOTION; }
        });
    }

    @Override public RenderType getRenderType(ShoreCrab crab,ResourceLocation texture,MultiBufferSource buffers,float partial) {
        return crab.opacity(partial)<1 ? RenderType.entityTranslucent(texture) : super.getRenderType(crab,texture,buffers,partial);
    }

    @Override public int getRenderColor(ShoreCrab crab,float partial,int light) {
        return (Math.round(255 * crab.opacity(partial)) << 24) | 0xFFFFFF;
    }
}
