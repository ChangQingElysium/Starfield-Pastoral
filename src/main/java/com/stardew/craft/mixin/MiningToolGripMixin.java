package com.stardew.craft.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.tool.FarmToolThirdPerson;
import com.stardew.craft.client.tool.PanRinse;
import com.stardew.craft.client.tool.WateringCanMotion;
import com.stardew.craft.client.tool.WateringCanSpray;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import com.stardew.craft.item.tool.HoeItem;
import com.stardew.craft.item.tool.PanItem;
import com.stardew.craft.item.tool.StardewAxeItem;
import com.stardew.craft.item.tool.ScytheItem;
import com.stardew.craft.item.tool.StardewPickaxeItem;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
public abstract class MiningToolGripMixin {
    @Inject(method = "renderArmWithItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void stardewcraft$turnMiningToolAtGrip(LivingEntity entity, ItemStack stack, ItemDisplayContext display,
            HumanoidArm arm, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (entity instanceof AbstractClientPlayer player && (stack.getItem() instanceof StardewAxeItem
                || stack.getItem() instanceof StardewPickaxeItem || stack.getItem() instanceof HoeItem
                || stack.getItem() instanceof ScytheItem || stack.getItem() instanceof PanItem || WateringCanMotion.matches(stack))) {
            FarmToolThirdPerson.turnMiningHaft(pose, player, arm);
            if (WateringCanMotion.matches(stack) || stack.getItem() instanceof PanItem) {
                var hand = arm == player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
                float partial = com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false);
                if (stack.getItem() instanceof PanItem) PanRinse.draw(player, hand, stack, display, arm == HumanoidArm.LEFT, partial, pose, buffers, light);
                else WateringCanSpray.draw(player, hand, stack, display, arm == HumanoidArm.LEFT, partial, pose, buffers, light);
            }
        }
    }
}
