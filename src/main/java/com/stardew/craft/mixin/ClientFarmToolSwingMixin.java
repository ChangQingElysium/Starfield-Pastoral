package com.stardew.craft.mixin;

import com.stardew.craft.client.tool.FarmToolCarry;
import com.stardew.craft.client.tool.FarmToolThirdPerson;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class ClientFarmToolSwingMixin {
    @Inject(method = "swing(Lnet/minecraft/world/InteractionHand;Z)V", at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/entity/LivingEntity;swingingArm:Lnet/minecraft/world/InteractionHand;",
            opcode = Opcodes.PUTFIELD, shift = At.Shift.AFTER))
    private void stardewcraft$rememberTool(InteractionHand hand, boolean updateSelf, CallbackInfo callback) {
        if ((Object) this instanceof LocalPlayer local) {
            FarmToolCarry.swing(local, hand);
        }
        if ((Object) this instanceof AbstractClientPlayer player) {
            FarmToolThirdPerson.beginSwing(player, hand);
        }
    }
}
