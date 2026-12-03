package com.stardew.craft.mixin;

import com.stardew.craft.client.fishing.FishingMinigameHud;
import com.stardew.craft.client.weapon.YetiFreezeClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public class StardewKeyboardInputMixin {
    @Inject(method = "tick", at = @At("RETURN"))
    private void stardewcraft$limitInput(boolean slow, float factor, CallbackInfo callback) {
        var input = (Input) (Object) this;
        var player = Minecraft.getInstance().player;
        boolean frozen = player != null && YetiFreezeClientState.isFrozen(player.getId(), player.level().getGameTime());
        if (frozen) {
            input.forwardImpulse = 0;
            input.leftImpulse = 0;
        }
        if (frozen || FishingMinigameHud.active()) input.jumping = false;
    }
}
