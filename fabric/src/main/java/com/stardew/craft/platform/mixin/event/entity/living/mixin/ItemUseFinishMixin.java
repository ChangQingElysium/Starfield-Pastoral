package com.stardew.craft.platform.mixin.event.entity.living.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalIntRef;
import com.stardew.craft.platform.fabric.event.FabricEvents;
import com.stardew.craft.platform.fabric.event.entity.living.ItemUseFinishHooks;
import com.stardew.craft.platform.fabric.event.entity.living.LivingEntityUseItemEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class ItemUseFinishMixin {
    @WrapOperation(method = "completeUsingItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;finishUsingItem(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack stardewcraft$finish(ItemStack stack, Level level, LivingEntity user, Operation<ItemStack> original) {
        return ItemUseFinishHooks.finish(user, stack, user.getUseItemRemainingTicks(), () -> original.call(stack, level, user));
    }

    @Shadow protected int useItemRemaining;

    @Inject(method = "startUsingItem", at = @At(value = "FIELD", opcode = org.objectweb.asm.Opcodes.PUTFIELD,
            target = "Lnet/minecraft/world/entity/LivingEntity;useItem:Lnet/minecraft/world/item/ItemStack;"), cancellable = true)
    private void stardewcraft$checkStart(InteractionHand hand, CallbackInfo ci, @Share("duration") LocalIntRef duration) {
        LivingEntity entity = (LivingEntity) (Object) this;
        ItemStack stack = entity.getItemInHand(hand);
        var event = FabricEvents.GAME.post(new LivingEntityUseItemEvent.Start(entity, stack, stack.getUseDuration(entity)));
        if (event.isCanceled() || event.getDuration() <= 0) ci.cancel();
        duration.set(event.getDuration());
    }

    @org.spongepowered.asm.mixin.injection.Redirect(method = "startUsingItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;getUseDuration(Lnet/minecraft/world/entity/LivingEntity;)I"))
    private int stardewcraft$startDuration(ItemStack item, LivingEntity user, @Share("duration") LocalIntRef duration) {
        return duration.get();
    }

    @Inject(method = "updateUsingItem", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$tick(ItemStack stack, CallbackInfo ci) {
        LivingEntity entity = (LivingEntity) (Object) this;
        var event = FabricEvents.GAME.post(new LivingEntityUseItemEvent.Tick(entity, stack, useItemRemaining));
        if (event.isCanceled()) ci.cancel();
        else useItemRemaining = event.getDuration();
    }
}
