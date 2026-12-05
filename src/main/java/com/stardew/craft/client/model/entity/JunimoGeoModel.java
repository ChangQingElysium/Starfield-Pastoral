package com.stardew.craft.client.model.entity;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.entity.junimo.JunimoEntity;
import net.minecraft.resources.ResourceLocation;
import com.stardew.craft.client.model.nativebb.BlockbenchModel;

public class JunimoGeoModel extends BlockbenchModel<JunimoEntity> {
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(
            StardewCraft.MODID, "geo/entity/junimo/junimo.geo.json");
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            StardewCraft.MODID, "textures/entity/junimo/junimo_forbidden.png");
    private static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(
            StardewCraft.MODID, "animations/entity/junimo/junimo.animation.json");

    @Override
    public void pose(JunimoEntity actor, com.stardew.craft.client.npcnative.NativeNpcPose pose, float partialTick) {
        float age = actor.goodbyeAge(partialTick);
        if (age < 0) return;
        // Junimo.update uses frames 16–23 (50 ms) and 28–31 (80 ms).
        // Keep the actual jump clip on airborne actors. The shorter dance is a one-arm wave.
        double beat = age * (2 * Math.PI) / (actor.wavesGoodbye() ? 6.4 : 8);
        double lift = Math.max(0, Math.sin(beat));
        pose.addRotation("root", 0, -Math.min(1, age / 6) * (actor.wavesGoodbye() ? 54 : 33), 0);
        if (!actor.onGround()) return;
        if (actor.wavesGoodbye()) {
            double wave = Math.sin(beat);
            pose.addPosition("root", 0, lift * .85, 0);
            pose.addRotation("body", 0, 0, 5 * wave);
            pose.addPosition("arm_right", .45, 1.55, 0);
            pose.addRotation("arm_right", 0, 0, 58 + 19 * wave);
            pose.addRotation("arm_left", 0, 0, -12 * wave);
        } else {
            pose.addPosition("root", 0, 2.2 * lift, 0);
            pose.addRotation("arm_left", 0, 0, -24 * lift);
            pose.addRotation("arm_right", 0, 0, 24 * lift);
            pose.addRotation("leg_left", -25 * lift, 0, 0);
            pose.addRotation("leg_right", 25 * lift, 0, 0);
        }
    }

    @Override
    public ResourceLocation getModelResource(JunimoEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(JunimoEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(JunimoEntity animatable) {
        return ANIMATION;
    }
}
