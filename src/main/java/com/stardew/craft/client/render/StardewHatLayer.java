package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.item.cosmetic.StardewHatItem;
import com.stardew.craft.item.cosmetic.StardewCosmeticSlot;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import java.util.function.Function;

public class StardewHatLayer<T extends LivingEntity> extends RenderLayer<T, PlayerModel<T>> {
    private final Function<T, String> outfit;

    public StardewHatLayer(RenderLayerParent<T, PlayerModel<T>> renderer, Function<T, String> outfit) {
        super(renderer);
        this.outfit = outfit;
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, T player,
                       float limbSwing, float limbSwingAmount, float partialTick, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        if (player.isInvisible()) {
            return;
        }

        String hatId = outfit.apply(player);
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
