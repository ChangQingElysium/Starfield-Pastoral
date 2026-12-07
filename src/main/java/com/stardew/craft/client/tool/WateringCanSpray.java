package com.stardew.craft.client.tool;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.item.tool.FarmToolRelease;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/** Three brief rows of droplets leave the rose during a successful pour. */
public final class WateringCanSpray {
    private static final ResourceLocation WHITE = new ResourceLocation("textures/misc/white.png");

    private WateringCanSpray() {}

    public static void draw(AbstractClientPlayer player, InteractionHand hand, ItemStack stack,
                            ItemDisplayContext display, boolean left, float partial, PoseStack poses,
                            MultiBufferSource buffers, int light) {
        var release = FarmToolRelease.current(player, hand, stack.getItem());
        if (release == null || (player.isUsingItem() && player.getUsedItemHand() == hand
                && (player.isLocalPlayer() || player.tickCount - player.getTicksUsingItem() >= release.started()))) return;
        float t = release.progress(player, partial);
        if (t <= .34f || t >= .83f) return;
        poses.pushPose();
        try {
            if (display != ItemDisplayContext.NONE) {
                var model = Minecraft.getInstance().getItemRenderer().getModel(stack, player.level(), player, player.getId());
                model.getTransforms().getTransform(display).apply(left, poses);
            }
            poses.translate(-.5f, -.5f, -.5f);
            poses.scale(1f / 16, 1f / 16, 1f / 16);
            flight(t, poses.last(), buffers.getBuffer(RenderType.entityCutoutNoCull(WHITE)), light);
        } finally {
            poses.popPose();
        }
    }

    static void flight(float t, PoseStack.Pose pose, VertexConsumer vertices, int light) {
        var m = pose.pose();
        var down = new Vector3f(-m.m01(), -m.m11(), -m.m21()).normalize();
        for (int row = 0; row < 3; row++) {
            float flight = (t - .34f - row * .085f) / .32f;
            if (flight <= 0 || flight >= 1) continue;
            float fade = Mth.sin(flight * Mth.PI);
            for (int outlet = -1; outlet <= 1; outlet++) {
                // Actual end face at (0.55,6,8), rotated -45 degrees about (5.35,6,8).
                float travel = .16f + flight * 6;
                float fall = flight * flight * 5;
                float x = 1.956f - .707f * travel + down.x * fall;
                float y = 9.394f + .707f * travel + down.y * fall;
                float z = 8 + outlet * (.57f + .65f * flight) + down.z * fall;
                float width = .16f * fade;
                float dx = -.25f + down.x * .6f * flight, dy = .25f + down.y * .6f * flight;
                dropVertex(vertices, pose, x, y, z - width, light);
                dropVertex(vertices, pose, x + dx, y + dy, z - width, light);
                dropVertex(vertices, pose, x + dx, y + dy, z + width, light);
                dropVertex(vertices, pose, x, y, z + width, light);
            }
        }
    }

    private static void dropVertex(VertexConsumer v, PoseStack.Pose pose, float x, float y, float z, int light) {
        PortVertex.of(v).addVertex(pose, x, y, z).setColor(153, 212, 247, 255).setUv(.5f, .5f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0).endVertex();
    }
}
