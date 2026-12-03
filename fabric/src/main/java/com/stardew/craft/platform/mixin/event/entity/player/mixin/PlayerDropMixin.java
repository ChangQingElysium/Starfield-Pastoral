package com.stardew.craft.platform.mixin.event.entity.player.mixin;

import com.stardew.craft.platform.fabric.event.FabricEvents;
import com.stardew.craft.platform.fabric.event.entity.player.ItemTossEvent;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

@Mixin(Player.class)
public abstract class PlayerDropMixin {
    @ModifyReturnValue(method = "drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("RETURN"))
    private ItemEntity stardewcraft$toss(ItemEntity item) {
        if (item != null && !item.level().isClientSide()) FabricEvents.GAME.post(new ItemTossEvent(item));
        return item;
    }
}
