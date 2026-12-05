package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.ClientPlayerDataCache;
import com.stardew.craft.item.cosmetic.StardewHatItem;
import com.stardew.craft.item.cosmetic.StardewCosmeticSlot;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

public class StardewHatLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public StardewHatLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> renderer) {
        super(renderer);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        if (player.isInvisible()) {
            return;
        }

        String hatId = ClientPlayerDataCache.getEquippedHat(player.getUUID());
        if (hatId.isEmpty()) return;
        ResourceLocation id = ResourceLocation.tryParse(hatId);
        if (id == null) return;
        Item item = BuiltInRegistries.ITEM.get(id);
        if (!(item instanceof StardewHatItem) && !StardewCosmeticSlot.isWearableProp(item)) return;
        poseStack.pushPose();
        getParentModel().head.translateAndRotate(poseStack);
        if (item instanceof StardewHatItem hat) {
            BlockbenchElementRenderer.renderHat(hat, poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY);
        } else {
            ResourceLocation model = id.withPath(path -> "native_models/entity/hat/" + path + ".json");
            BlockbenchElementRenderer.renderHeadDisplay(model, poseStack, buffer, packedLight, OverlayTexture.NO_OVERLAY, -1);
        }
        poseStack.popPose();
    }
}
