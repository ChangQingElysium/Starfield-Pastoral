package com.stardew.craft.platform.mixin.extension.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.stardew.craft.platform.fabric.extension.ItemAbilities;
import com.stardew.craft.platform.fabric.extension.ItemActions;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Port NeoForge's rod-ability checks without bypassing the owner's life or distance checks. */
@Mixin(FishingHook.class)
public abstract class FishingRodAbilityMixin {
    @WrapOperation(method = "shouldStopFishing", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z"), require = 2)
    private boolean stardewcraft$canKeepFishing(ItemStack stack, Item vanillaRod, Operation<Boolean> original) {
        return original.call(stack, vanillaRod) || ItemActions.canPerformAction(stack, ItemAbilities.FISHING_ROD_CAST);
    }
}
