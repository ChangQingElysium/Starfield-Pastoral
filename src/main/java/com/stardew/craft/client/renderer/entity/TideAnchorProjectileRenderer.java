package com.stardew.craft.client.renderer.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.Config;
import com.stardew.craft.client.weapon.glow.NeptuneSkillFx;
import com.stardew.craft.entity.projectile.TideAnchorProjectileEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** Neptune's glaive's anchor in flight: the anchor model turning along its path, trailing links of water. */
public class TideAnchorProjectileRenderer extends EntityRenderer<TideAnchorProjectileEntity> {

    public TideAnchorProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(@SuppressWarnings("null") TideAnchorProjectileEntity entity) {
        return net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS; // Required renderer API; the model carries its own texture.
    }

    @SuppressWarnings("null")
    @Override
    public void render(@SuppressWarnings("null") TideAnchorProjectileEntity entity, float entityYaw, float partialTicks,
                       @SuppressWarnings("null") PoseStack poseStack, @SuppressWarnings("null") MultiBufferSource buffer, int packedLight) {
        NeptuneSkillFx.renderFlying(poseStack, buffer, entity.getDeltaMovement(), (entity.tickCount + partialTicks) * 50,
                Config.ENABLE_WEAPON_SPECIAL_EFFECTS.getAsBoolean());
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }
}
