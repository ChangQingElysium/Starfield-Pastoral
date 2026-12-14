package com.stardew.craft.client.tool;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;

import static com.stardew.craft.client.tool.MiningStroke.*;

/** Rim-led scoop, two progressively shorter washes, decant, then inspect the bed. */
final class PanningMotion {
    // Scoop away from the hip, carry the slurry in a shallow oval, then brake
    // the pan before tilting the near lip down. The wrist lags each reversal.
    private static final Track REACH = new Track(
            key(0,0,0,0), key(2.4f,.051f,.022f,.057f), key(6.1f,-.03f,-.065f,-.102f),
            key(9.3f,-.096f,-.093f,-.194f), key(12.3f,-.159f,.066f,-.152f),
            key(15.1f,-.074f,.037f,-.18f), key(17.4f,-.127f,.022f,-.232f),
            key(20.1f,-.168f,.06f,-.167f), key(22.7f,-.091f,.048f,-.133f),
            key(25.1f,-.134f,.026f,-.186f), key(28.25f,-.135f,.049f,-.198f),
            key(31,-.121f,.047f,-.163f), key(34.5f,-.117f,.171f,-.088f),
            key(36.8f,-.093f,.133f,-.068f), key(40,0,0,0));
    private static final Track ARM = new Track(
            key(0,0,0,0), key(2.8f,-12,2,3), key(8.7f,-49,1,-2),
            key(12.3f,-47,-12,8), key(15.6f,-44,0,-6), key(18.4f,-46,-6,4),
            key(21f,-44,-15,7), key(24.1f,-43,-4,-4), key(27.5f,-47,-12,4),
            key(31,-52,-7,8), key(34.55f,-66,-14,6), key(37,-54,-10,4), key(40,0,0,0));
    private static final Track WRIST = new Track(
            key(0,0,0,0), key(4,-4,2,2), key(8.9f,17,-3,-7), key(11.7f,5,-7,7),
            key(14.6f,-7,6,12), key(17.7f,6,-2,-10), key(20.4f,0,-8,8),
            key(23.1f,-4,5,-6), key(25.8f,2,-4,-3), key(28.5f,25,4,16),
            key(30.8f,32,7,22), key(32.7f,11,3,9), key(34.8f,18,1,-3),
            key(37,16,0,0), key(40,0,0,0));

    private PanningMotion() {}

    static Frame at(float tick) {
        if (tick <= 0 || tick >= 40) return REST;
        var arm = ARM.sample(tick);
        return new Frame(REACH.sample(tick), new Vec(arm.x() * .12f, arm.y() * .35f, arm.z() * .45f),
                WRIST.sample(tick), arm, new Vec(arm.y() * .55f, arm.x() * .28f, arm.z() * -.25f),
                -17 * FarmToolMotion.smooth(tick / 8.5f) * (1 - FarmToolMotion.smooth((tick - 9.5f) / 3.6f)));
    }

    static Frame sample(AbstractClientPlayer player, InteractionHand hand, float partial) {
        return player.isUsingItem() && player.getUsedItemHand() == hand ? at(player.getTicksUsingItem() + partial) : REST;
    }

    static void seatRim(PoseStack pose, int side) {
        pose.mulPose(Axis.XP.rotationDegrees(12));
        pose.scale(.70f, .70f, .70f);
        pose.translate(-side * 6.3f / 16, -.1f / 16, -.8f / 16);
    }
}
