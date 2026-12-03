package com.stardew.craft.mixin;

import com.stardew.craft.port.PortItemProperties;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Item.class)
public abstract class PortItemDefaultsMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void stardewcraft$registerDefaults(Item.Properties properties, CallbackInfo callback) {
        PortItemProperties.register((Item) (Object) this, properties);
    }
}
