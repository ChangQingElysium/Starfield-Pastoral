package com.stardew.craft.mixin;

import com.stardew.craft.client.gui.RenovationScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class RenovationLocalPlayerMixin {
    /** The local collision chunks have moved to the room. The server still owns the body at Robin. */
    @Inject(method="tick",at=@At("HEAD"),cancellable=true)
    private void stardewcraft$stayAtCounter(CallbackInfo ci) {
        if (Minecraft.getInstance().screen instanceof RenovationScreen) ci.cancel();
    }
}
