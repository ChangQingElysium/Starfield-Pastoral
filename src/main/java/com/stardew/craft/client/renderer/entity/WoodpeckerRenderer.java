package com.stardew.craft.client.renderer.entity;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.model.nativebb.BlockbenchEntityRenderer;
import com.stardew.craft.client.model.nativebb.BlockbenchModel;
import com.stardew.craft.entity.passive.WoodpeckerEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public final class WoodpeckerRenderer extends BlockbenchEntityRenderer<WoodpeckerEntity> {
    private static final ResourceLocation GEO = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,"geo/entity/woodpecker.geo.json");
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,"textures/entity/woodpecker.png");
    private static final ResourceLocation MOTION = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,"animations/entity/woodpecker.animation.json");

    public WoodpeckerRenderer(EntityRendererProvider.Context context) {
        super(context,new BlockbenchModel<>() {
            @Override public ResourceLocation getModelResource(WoodpeckerEntity bird) { return GEO; }
            @Override public ResourceLocation getTextureResource(WoodpeckerEntity bird) { return SKIN; }
            @Override public ResourceLocation getAnimationResource(WoodpeckerEntity bird) { return MOTION; }
        });
    }
}
