// Upstream-SHA256: 4e1737e361b6aeed0443242ed53f4bb147923ab98006ec14bfc9d23126e5e422
package com.stardew.craft.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.item.cosmetic.StardewShirtItem;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
public abstract class ShirtMenuScaleMixin {
    // Clothing.drawInMenu centres an 8x8 source sprite in the 16x16 item slot.
    @Inject(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V",
            ordinal = 0, shift = At.Shift.AFTER))
    private void stardewcraft$sizeShirtIcon(ItemStack stack, ItemDisplayContext display, boolean leftHand,
            PoseStack pose, MultiBufferSource buffers, int light, int overlay, BakedModel model, CallbackInfo ci) {
        if (display == ItemDisplayContext.GUI && stack.getItem() instanceof StardewShirtItem)
            pose.scale(.5F, .5F, .5F);
    }
}
