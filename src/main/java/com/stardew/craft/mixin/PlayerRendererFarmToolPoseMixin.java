package com.stardew.craft.mixin;

import com.stardew.craft.item.tool.HoeItem;
import com.stardew.craft.item.tool.PanItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererFarmToolPoseMixin {
    @Inject(method = "getArmPose", at = @At("HEAD"), cancellable = true)
    private static void stardewcraft$startFromToolGrip(AbstractClientPlayer player, InteractionHand hand,
            CallbackInfoReturnable<HumanoidModel.ArmPose> callback) {
        if (player.isUsingItem() && player.getUsedItemHand() == hand) {
            var item = player.getUseItem().getItem();
            // Both items have native use animations (bow/brush) for input purposes.
            if (item instanceof HoeItem || item instanceof PanItem) {
                callback.setReturnValue(HumanoidModel.ArmPose.ITEM);
            }
        }
    }
}
