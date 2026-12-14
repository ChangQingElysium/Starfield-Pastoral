package com.stardew.craft.client.renderer.entity;

import net.minecraft.client.renderer.RenderType;
import com.stardew.craft.client.model.nativebb.BlockbenchEntityRenderer;
import com.stardew.craft.client.model.nativebb.BlockbenchModel;
import com.stardew.craft.entity.passive.WildFrog;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public final class WildFrogRenderer extends BlockbenchEntityRenderer<WildFrog> {
    private static final ResourceLocation GEO = ResourceLocation.parse("stardewcraft:geo/entity/wild_frog.geo.json");
    private static final ResourceLocation COAT = ResourceLocation.parse("stardewcraft:textures/entity/wild_frog.png");
    private static final ResourceLocation OLIVE = ResourceLocation.parse("stardewcraft:textures/entity/wild_frog_olive.png");
    private static final ResourceLocation MOTION = ResourceLocation.parse("stardewcraft:animations/entity/wild_frog.animation.json");

    public WildFrogRenderer(EntityRendererProvider.Context context) {
        super(context,new BlockbenchModel<>() {
            @Override public ResourceLocation getModelResource(WildFrog animal) { return GEO; }
            @Override public ResourceLocation getTextureResource(WildFrog animal) { return animal.shore() ? OLIVE : COAT; }
            @Override public ResourceLocation getAnimationResource(WildFrog animal) { return MOTION; }
        });
    }

    @Override public RenderType getRenderType(WildFrog frog,ResourceLocation texture,MultiBufferSource buffers,float partial) {
        return frog.opacity(partial)<1 ? RenderType.entityTranslucent(texture) : super.getRenderType(frog,texture,buffers,partial);
    }

    @Override public int getRenderColor(WildFrog frog,float partial,int light) {
        return (Math.round(255 * frog.opacity(partial)) << 24) | 0xFFFFFF;
    }
}
