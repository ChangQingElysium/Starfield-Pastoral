package com.stardew.craft.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.client.tool.PunchyToolCompatibility;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Enforce the handoff at draw time, including clips that override Punchy's earlier hand selection. */
@Pseudo
@Mixin(targets = "punchy.client.render.PunchyArmRenderer", remap = false)
abstract class PunchyToolRenderMixin {
    @Inject(method = "renderArm", at = @At("HEAD"), cancellable = true, require = 0)
    private static void stardewcraft$keepToolArm(PlayerModel<?> model, AbstractClientPlayer player, HumanoidArm arm,
            PoseStack pose, MultiBufferSource buffers, int light, ResourceLocation skin, boolean slim,
            float partial, CallbackInfo ci) {
        if (PunchyToolCompatibility.ownsArm(player, arm)) ci.cancel();
    }

    @Inject(method = "renderArmArmor", at = @At("HEAD"), cancellable = true, require = 0)
    private static void stardewcraft$keepToolSleeve(PlayerModel<?> model, AbstractClientPlayer player, HumanoidArm arm,
            PoseStack pose, MultiBufferSource buffers, int light, boolean slim, float partial, CallbackInfo ci) {
        if (PunchyToolCompatibility.ownsArm(player, arm)) ci.cancel();
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true, require = 0)
    private static void stardewcraft$keepToolItem(ItemInHandRenderer renderer, PlayerModel<?> model, LocalPlayer player,
            HumanoidArm arm, PoseStack pose, MultiBufferSource buffers, int light, Matrix4f base, ModelPart armModel,
            ModelPart itemModel, ModelPart sleeve, float partial, CallbackInfo ci) {
        if (PunchyToolCompatibility.ownsArm(player, arm)) ci.cancel();
    }
}
