package com.stardew.craft.client.renderer.entity;

import com.stardew.craft.entity.projectile.ElfBladeLeafEntity;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Draws nothing of its own: the leaves, their light and their trails are drawn together after the
 * particles by {@link com.stardew.craft.client.weapon.glow.ElfLeafFx}, which also sees them leave
 * the orbit and go.
 */
public class ElfBladeLeafRenderer extends EntityRenderer<ElfBladeLeafEntity> {
    public ElfBladeLeafRenderer(EntityRendererProvider.Context context) { super(context); }
    @Override public ResourceLocation getTextureLocation(ElfBladeLeafEntity entity) {
        return net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS;
    }
}
