package com.stardew.craft.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.stardew.craft.client.tool.FarmToolCarry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
abstract class FarmToolHeldItemRendererMixin implements FarmToolCarry.DisplayedHands {
    @Shadow private ItemStack mainHandItem;
    @Shadow private ItemStack offHandItem;
    @Shadow private float mainHandHeight;
    @Shadow private float oMainHandHeight;

    @Override
    public ItemStack stardewcraft$displayedStack(InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? mainHandItem : offHandItem;
    }

    @Override
    public float stardewcraft$mainHandHeight(float partial) {
        return Mth.lerp(partial, oMainHandHeight, mainHandHeight);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void stardewcraft$advanceFarmToolHands(CallbackInfo ci) {
        var display = FarmToolCarry.updateDisplayed(Minecraft.getInstance().player, mainHandItem, offHandItem);
        mainHandItem = display.main();
        offHandItem = display.off();
    }

    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;getAttackStrengthScale(F)F"))
    private float stardewcraft$keepFarmToolRaised(float cooldown) {
        var player = Minecraft.getInstance().player;
        // The renderer still lowers before replacing the stack. Attack cooldown does not put the tool away.
        return player != null && FarmToolCarry.manages(player.getMainHandItem()) ? 1 : cooldown;
    }
}
