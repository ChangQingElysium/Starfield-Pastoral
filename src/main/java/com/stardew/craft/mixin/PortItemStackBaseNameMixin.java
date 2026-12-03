package com.stardew.craft.mixin;

import com.stardew.craft.port.PortItemNbt;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 1.21 getHoverName: custom_name, then item_name, then the Item's ordinary name. */
@Mixin(ItemStack.class)
public abstract class PortItemStackBaseNameMixin {
    @Inject(method = {"<init>(Lnet/minecraft/world/level/ItemLike;ILnet/minecraft/nbt/CompoundTag;)V",
            "<init>(Lnet/minecraft/nbt/CompoundTag;)V"}, at = @At("RETURN"))
    private void stardewcraft$materializeDefaults(org.spongepowered.asm.mixin.injection.callback.CallbackInfo callback) {
        com.stardew.craft.port.PortItemProperties.apply((ItemStack) (Object) this);
    }

    @Inject(method = "is(Lnet/minecraft/core/Holder;)Z", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$resolveDeferredHolder(net.minecraft.core.Holder<net.minecraft.world.item.Item> holder,
            CallbackInfoReturnable<Boolean> callback) {
        if (holder instanceof com.stardew.craft.port.net.neoforged.neoforge.registries.DeferredHolder<?, ?> deferred) {
            callback.setReturnValue(deferred.getDelegate() == ((ItemStack) (Object) this).getItem().builtInRegistryHolder());
        }
    }

    @Inject(method = "hasFoil", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$overrideGlint(CallbackInfoReturnable<Boolean> callback) {
        var tag = ((ItemStack) (Object) this).getTag();
        if (tag != null && tag.contains(PortItemNbt.GLINT_OVERRIDE, net.minecraft.nbt.Tag.TAG_BYTE)) {
            callback.setReturnValue(tag.getBoolean(PortItemNbt.GLINT_OVERRIDE));
        }
    }

    @Inject(method = "getHoverName", at = @At("RETURN"), cancellable = true)
    private void stardewcraft$independentBaseName(CallbackInfoReturnable<Component> callback) {
        ItemStack stack = (ItemStack) (Object) this;
        if (stack.hasCustomHoverName()) return;
        Component name = PortItemNbt.itemName(stack);
        if (name != null) callback.setReturnValue(name);
    }
}
