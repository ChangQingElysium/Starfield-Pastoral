package com.stardew.craft.client.model.entity;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.entity.npc.DesertTraderCamel;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.client.model.nativebb.BlockbenchModel;

public class DesertTraderCamelModel extends BlockbenchModel<DesertTraderCamel> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(
            StardewCraft.MODID, "geo/entity/desert_trader_camel/desert_trader_camel.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            StardewCraft.MODID, "textures/entity/desert_trader_camel/desert_trader_camel.png");
    private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(
            StardewCraft.MODID, "animations/entity/desert_trader_camel/desert_trader_camel.animation.json");

    @Override
    public ResourceLocation getModelResource(DesertTraderCamel animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(DesertTraderCamel animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(DesertTraderCamel animatable) {
        return ANIMATION;
    }
}
