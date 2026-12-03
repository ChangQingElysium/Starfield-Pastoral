package com.stardew.craft.mixin;

import com.stardew.craft.item.ModItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class GoldenWalnutRemovalMixin {
    /** Pickup consumes the stack first. Chunk unload and dimension transfer must still detach the entity. */
    @Inject(method = "setRemoved", at = @At("HEAD"), cancellable = true)
    private void stardewcraft$keepUncollectedWalnut(Entity.RemovalReason reason, CallbackInfo callback) {
        if (reason.shouldDestroy() && (Object) this instanceof ItemEntity drop
                && drop.level() instanceof ServerLevel level && drop.getItem().is(ModItems.GOLDEN_WALNUT.get())
                && level.getEntity(drop.getId()) == drop) {
            callback.cancel();
        }
    }
}
