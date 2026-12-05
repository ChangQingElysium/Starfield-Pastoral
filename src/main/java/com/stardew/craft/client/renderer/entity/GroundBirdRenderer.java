package com.stardew.craft.client.renderer.entity;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.model.nativebb.BlockbenchEntityRenderer;
import com.stardew.craft.client.model.nativebb.BlockbenchModel;
import com.stardew.craft.entity.passive.GroundBirdEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public final class GroundBirdRenderer extends BlockbenchEntityRenderer<GroundBirdEntity> {
    private static final ResourceLocation BROWN_MODEL = resource("geo/entity/ground_bird.geo.json");
    private static final ResourceLocation BLUE_MODEL = resource("geo/entity/ground_bird_blue.geo.json");
    private static final ResourceLocation BLUE = resource("textures/entity/ground_bird_blue.png");
    private static final ResourceLocation PURPLE_MODEL = resource("geo/entity/ground_bird_purple.geo.json");
    private static final ResourceLocation RED_MODEL = resource("geo/entity/ground_bird_red.geo.json");
    private static final ResourceLocation PURPLE = resource("textures/entity/ground_bird_purple.png");
    private static final ResourceLocation RED = resource("textures/entity/ground_bird_red.png");
    private static final ResourceLocation ORANGE = resource("textures/entity/ground_bird_orange.png");
    private static final ResourceLocation ANIMATION = resource("animations/entity/ground_bird.animation.json");
    private static final ResourceLocation BROWN = resource("textures/entity/ground_bird_brown.png");

    private static ResourceLocation resource(String path) {
        return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, path);
    }

    public GroundBirdRenderer(EntityRendererProvider.Context context) {
        super(context, new BlockbenchModel<>() {
            @Override public ResourceLocation getModelResource(GroundBirdEntity bird) {
                return switch (bird.variant()) {
                    case BROWN, ORANGE -> BROWN_MODEL;
                    case BLUE -> BLUE_MODEL;
                    case PURPLE -> PURPLE_MODEL;
                    case RED -> RED_MODEL;
                };
            }
            @Override public ResourceLocation getTextureResource(GroundBirdEntity bird) {
                return switch (bird.variant()) {
                    case BROWN -> BROWN;
                    case BLUE -> BLUE;
                    case ORANGE -> ORANGE;
                    case PURPLE -> PURPLE;
                    case RED -> RED;
                };
            }
            @Override public ResourceLocation getAnimationResource(GroundBirdEntity bird) { return ANIMATION; }
        });
        shadowRadius = .16F;
    }
}
