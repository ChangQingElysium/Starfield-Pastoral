package com.stardew.craft.client.renderer.layer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.weapon.YetiFreezeClientState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

/**
 * A frozen body takes a cold cast: the entity's own skin again, tinted ice blue and laid over it, so
 * its pixels stay its own; a hold of the dragontooth shiv's stab takes a dragon-purple cast instead.
 * The ice or the fang and the held pose are drawn elsewhere ({@code YetiToothVisuals},
 * {@code FangPinBoard}, {@code FrozenPose}).
 */
public class YetiFreezeLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {

    public YetiFreezeLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, T entity,
                       float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        if (entity.getType() == EntityType.WARDEN || entity.isInvisible()) return;
        if (!YetiFreezeClientState.isFrozen(entity.getId(), entity.level().getGameTime())) return;
        // The infinity dagger stops time instead (InfinityDaggerFx): no ice cast.
        if (YetiFreezeClientState.isInfinity(entity.getId())) return;
        RenderType renderType = RenderType.entityTranslucent(getTextureLocation(entity));
        getParentModel().renderToBuffer(poseStack, buffer.getBuffer(renderType), packedLight,
                OverlayTexture.NO_OVERLAY,
                // The shiv's pin: a dragon-purple cast instead of ice. PORT(1.20.1): float RGBA.
                YetiFreezeClientState.isDragon(entity.getId()) ? 206 / 255F : 150 / 255F,
                YetiFreezeClientState.isDragon(entity.getId()) ? 150 / 255F : 214 / 255F,
                1F,
                YetiFreezeClientState.isDragon(entity.getId()) ? 140 / 255F : 150 / 255F);
    }
}
