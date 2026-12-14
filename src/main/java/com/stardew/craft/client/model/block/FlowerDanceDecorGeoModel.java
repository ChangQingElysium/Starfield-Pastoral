package com.stardew.craft.client.model.block;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.blockentity.FlowerDanceDecorBlockEntity;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.client.model.nativebb.BlockbenchModel;

public class FlowerDanceDecorGeoModel extends BlockbenchModel<FlowerDanceDecorBlockEntity> {
    private static final ResourceLocation FLOWER_CLUSTER_MODEL = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "geo/block/festival/flower_cluster.geo.json");
    private static final ResourceLocation FLOWER_CLUSTER_TEXTURE = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, "textures/block/festival/flower_cluster.png");

    @Override
    public ResourceLocation getModelResource(FlowerDanceDecorBlockEntity animatable) {
        return FLOWER_CLUSTER_MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(FlowerDanceDecorBlockEntity animatable) {
        return FLOWER_CLUSTER_TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(FlowerDanceDecorBlockEntity animatable) {
        return null;
    }
}