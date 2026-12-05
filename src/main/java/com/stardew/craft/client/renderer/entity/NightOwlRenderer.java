package com.stardew.craft.client.renderer.entity;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.model.nativebb.BlockbenchEntityRenderer;
import com.stardew.craft.client.model.nativebb.BlockbenchModel;
import com.stardew.craft.entity.passive.NightOwl;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public final class NightOwlRenderer extends BlockbenchEntityRenderer<NightOwl> {
    private static final ResourceLocation GEO = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,"geo/entity/owl.geo.json");
    private static final ResourceLocation SKIN = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,"textures/entity/owl.png");
    private static final ResourceLocation MOTION = ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID,"animations/entity/owl.animation.json");

    public NightOwlRenderer(EntityRendererProvider.Context context) {
        super(context,new BlockbenchModel<>() {
            @Override public ResourceLocation getModelResource(NightOwl bird) { return GEO; }
            @Override public ResourceLocation getTextureResource(NightOwl bird) { return SKIN; }
            @Override public ResourceLocation getAnimationResource(NightOwl bird) { return MOTION; }
        });
    }

    @Override public void render(NightOwl bird, float yaw, float partialTick, PoseStack stack, MultiBufferSource buffers, int light) {
        // Twilight in the 2D sky overlay does not receive terrain shadows a second time.
        int moonlight = LightTexture.pack(Math.max(8, LightTexture.block(light)), LightTexture.sky(light));
        super.render(bird, yaw, partialTick, stack, buffers, moonlight);
    }

    @Override public int getRenderColor(NightOwl bird, float partialTick, int light) {
        return 0xFF899DE0;
    }
}
