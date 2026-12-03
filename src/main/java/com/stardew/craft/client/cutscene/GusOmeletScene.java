package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class GusOmeletScene {
    private static final ModelResourceLocation WHOLE = model("event/gus/giant_omelet");
    private static final ModelResourceLocation PORTION = model("block/cooking/omelet");

    private static ModelResourceLocation model(String name) {
        return new ModelResourceLocation(new ResourceLocation(StardewCraft.MODID, name), "standalone");
    }

    @SubscribeEvent
    public static void renderTabletop(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var table = EventPlayer.get().getSceneEntity("gus_serving_table");
        if (table == null) return;
        var origin = table.position().subtract(event.getCamera().getPosition());
        var stack = event.getPoseStack();
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        stack.pushPose();
        stack.translate(origin.x, origin.y + 1, origin.z);
        draw(WHOLE, stack, buffers, LevelRenderer.getLightColor(table.level(), table.blockPosition().above()));
        stack.popPose();
        buffers.endBatch(Sheets.cutoutBlockSheet());
    }

    public static void renderPlate(String name, NativeNpcPose pose, float yaw, float offsetY,
                                   PoseStack stack, MultiBufferSource buffers, int light) {
        // Both thumbs support the near rim. Coordinates are in each actor's unposed model.
        float palmY = switch (name) {
            case "lewis" -> 10.8f;
            case "willy" -> 11.8f;
            case "robin" -> 12.8f;
            case "pam" -> 9.8f;
            default -> Float.NaN;
        };
        if (!Float.isFinite(palmY)) return;
        var left = pose.boneMatrix("forearm_left").transformPosition(new Vector3f(5.6f,palmY,-.5f));
        var right = pose.boneMatrix("forearm_right").transformPosition(new Vector3f(-5.6f,palmY,-.5f));
        var centre = left.lerp(right,.5f);
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180-yaw));
        stack.translate(centre.x/16, (centre.y+offsetY+.75)/16, (centre.z-1.1)/16);
        stack.scale(.63f,.63f,.63f);
        stack.translate(-.5,0,-.5);
        draw(PORTION,stack,buffers,light);
        stack.popPose();
    }

    private static void draw(ModelResourceLocation key, PoseStack stack, MultiBufferSource buffers, int light) {
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(key), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
    }
}
