package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.model.nativebb.BlockbenchAssets;
import com.stardew.craft.client.model.nativebb.BlockbenchFrame;
import com.stardew.craft.client.model.nativebb.BlockbenchPlayback;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import net.minecraft.world.entity.Entity;
import com.stardew.craft.entity.animal.CoopAnimalVariant;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.model.ModelAnimation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Vector3f;

public final class ShaneHenCare {
    private static final CoopAnimalVariant CHARLIE = CoopAnimalVariant.WHITE_CHICKEN;
    private static BlockbenchPlayback bird;
    private ShaneHenCare() {}

    public static void render(Entity shane, String clip, NativeNpcPose pose, float yaw, float ground, double seconds,
                              float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        boolean brush = "hens_paint".equals(clip);
        if (!brush && !"hen_lift".equals(clip) && !"hen_cradle".equals(clip) && !"hen_lower".equals(clip)) return;
        var palm = pose.boneMatrix("forearm_right").transformPosition(new Vector3f(-6, 13, -.65f));
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - yaw));
        if (brush) {
            stack.translate(palm.x / 16, (palm.y + ground) / 16 + .1, palm.z / 16 - .1);
            stack.mulPose(Axis.YP.rotationDegrees(86));
            stack.mulPose(Axis.ZP.rotationDegrees(-23));
            stack.scale(.67f, .67f, .67f);
            Minecraft.getInstance().getItemRenderer().renderStatic(ModItems.PAINTBRUSH.toStack(), ItemDisplayContext.FIXED,
                    light, OverlayTexture.NO_OVERLAY, stack, buffers, shane.level(), shane.getId());
        } else {
            var other = pose.boneMatrix("forearm_left").transformPosition(new Vector3f(6, 13, -.65f));
            palm.lerp(other, .5f);
            double t = switch (clip) {
                case "hen_lift" -> Mth.smoothstep(Mth.clamp(seconds, 0, 1));
                case "hen_lower" -> 1 - Mth.smoothstep(Mth.clamp(seconds, 0, 1));
                default -> 1;
            };
            // Cradle the body between the hands. Keep the original floor point at both handoffs.
            stack.translate(palm.x / 16 * t, (palm.y + ground - 3.6) / 16 * t,
                    Mth.lerp(t, -.86, (palm.z - 3) / 16));
            stack.mulPose(Axis.YP.rotationDegrees((float) (54 * t)));
            stack.scale(1 / 16f, 1 / 16f, 1 / 16f);
            var model = BlockbenchAssets.get(id(CHARLIE.modelPath(false)), id(CHARLIE.animationPath(false)));
            if (bird == null || bird.model() != model) bird = new BlockbenchPlayback(model);
            var sampled = bird.sample(ModelAnimation.loop("idle"), (shane.tickCount + partial) / 20.0, 0);
            new BlockbenchFrame(model, sampled).render(stack, buffers, new BlockbenchFrame.Material() {
                public RenderType type(int bone) { return RenderType.entityCutoutNoCull(id(CHARLIE.texturePath(false))); }
                public int light(int bone) { return light; }
            }, OverlayTexture.NO_OVERLAY, -1);
        }
        stack.popPose();
    }
    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath("stardewcraft", path); }
}
