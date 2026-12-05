package com.stardew.craft.platform.mixin.registry;

import com.stardew.craft.platform.fabric.registry.DeferredHolder;
import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ItemStack.class)
abstract class ItemStackHolderMixin {
    // Vanilla compares the registry holder by object identity.
    @ModifyVariable(method = "is(Lnet/minecraft/core/Holder;)Z", at = @At("HEAD"), argsOnly = true)
    private Holder<Item> stardewcraft$resolveItemHolder(Holder<Item> holder) {
        return holder instanceof DeferredHolder<Item, ?> deferred ? deferred.getDelegate() : holder;
    }
}
