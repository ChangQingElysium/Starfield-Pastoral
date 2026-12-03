package com.stardew.craft.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.particle.NightShrineRitual;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public abstract class MemoryShrineFacingMixin {
    @Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V", at = @At("TAIL"))
    private void stardewcraft$faceSouth(AbstractClientPlayer player, PoseStack pose, float bob, float yaw,
                                        float partial, float scale, CallbackInfo ci) {
        float age = NightShrineRitual.memoryPoseAge(player, partial);
        if (age < 0) return;
        float weight = Mth.clamp(Math.min(age / 3, (30 - age) / 4), 0, 1);
        pose.translate(Mth.sin(age * 1.4F) * .012F * weight, 0, 0);
        pose.mulPose(Axis.YP.rotationDegrees(Mth.wrapDegrees(yaw) * weight));
    }
}
