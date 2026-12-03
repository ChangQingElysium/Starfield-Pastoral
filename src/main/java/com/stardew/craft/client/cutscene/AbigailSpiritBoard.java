package com.stardew.craft.client.cutscene;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class AbigailSpiritBoard {
    private static final ModelResourceLocation BOARD = new ModelResourceLocation(
            new ResourceLocation("stardewcraft", "event/abigail/spirit_board"), "standalone");
    private static final ModelResourceLocation SLIDER = new ModelResourceLocation(
            new ResourceLocation("stardewcraft", "event/abigail/planchette"), "standalone");
    private static final ResourceLocation SWIPE = new ResourceLocation(
            "stardewcraft", "textures/event/abigail/board_swipe.png");
    private static Vec3 base;
    private static int flipTick;
    private static int traceTick;

    private AbigailSpiritBoard() {}

    public record Cue(String phase, Vec3 position) implements EventCommand {
        @Override public void start(EventPlayer player) {
            if ("flip".equals(phase)) {
                flipTick = player.presentationTick();
            } else if ("trace".equals(phase)) {
                traceTick = player.presentationTick();
            } else {
                traceTick = -1;
                base = position;
                flipTick = -1;
            }
        }
        @Override public void tick(EventPlayer player) {}
        @Override public boolean isComplete() { return true; }
    }

    public static void clear() { base = null; }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (base == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float age = flipTick < 0 ? -1 : EventPlayer.get().presentationTick() - flipTick
                + event.getPartialTick();
        var pose = event.getPoseStack();
        var offset = base.subtract(event.getCamera().getPosition());
        var buffers = mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(offset.x, offset.y, offset.z);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.pushPose();
        // The loose panel pivots off its cradle and settles face-down on the floor at "seeds".
        float t = Mth.clamp(age / 18f, 0f, 1f);
        pose.translate(0, 15 / 16.0 * (1 - t * t) + .0625 * t + .17 * Math.sin(Math.PI * t),
                -.89 * t);
        pose.mulPose(Axis.XP.rotationDegrees(-157.5F * t));
        pose.translate(-.5, -15 / 16.0, -.5);
        var sheet = Sheets.cutoutBlockSheet();
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(sheet), null,
                mc.getModelManager().getModel(BOARD), 1, 1, 1,
                LevelRenderer.getLightColor(mc.level, BlockPos.containing(base).above()), OverlayTexture.NO_OVERLAY);
        pose.popPose();
        float now = EventPlayer.get().presentationTick() + event.getPartialTick();
        float trace = traceTick < 0 ? 0 : (now - traceTick) / 20F;
        float across = .102F * Mth.sin(trace * 1.9F);
        float along = .048F * Mth.sin(trace * 2.7F);
        // The reading piece slides on the inclined top. It tumbles free when the board falls.
        pose.pushPose();
        if (age < 0) {
            pose.translate(0, 15 / 16.0, 0);
            pose.mulPose(Axis.XP.rotationDegrees(-22.5F));
            pose.translate(across, 1 / 16.0, along);
        } else {
            float atFlip = (flipTick - traceTick) / 20F;
            float fromX = .102F * Mth.sin(atFlip * 1.9F);
            float fromZ = .048F * Mth.sin(atFlip * 2.7F);
            float startHeight = 15 / 16F + .0625F * .92388F + fromZ * .38268F;
            pose.translate(Mth.lerp(t, fromX, .32F), startHeight * (1 - t*t) + .13 * Math.sin(Math.PI*t),
                    Mth.lerp(t, fromZ * .92388F - .02392F, -1.38F));
            pose.mulPose(Axis.XP.rotationDegrees(-22.5F + 382.5F*t));
        }
        // Keep the palm-sized reader between both hands and within the edge of the tablet.
        pose.mulPose(Axis.YP.rotationDegrees(22.5F));
        pose.scale(.625F, .625F, .625F);
        pose.translate(-.5, 0, -.5);
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(sheet), null,
                mc.getModelManager().getModel(SLIDER), 1, 1, 1,
                LevelRenderer.getLightColor(mc.level, BlockPos.containing(base).above()), OverlayTexture.NO_OVERLAY);
        pose.popPose();
        buffers.endBatch(sheet);
        // Four original 128 px frames at 60 ms each, drawn beside the hands during the swipe.
        if (age >= 0 && age < 4.8F) {
            int frame = (int)(age / 1.2F);
            pose.translate(0, 1.04, 0);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.mulPose(PortCamera.rotation(event.getCamera()));
            var type = RenderType.entityTranslucent(SWIPE);
            var vertices = buffers.getBuffer(type);
            var p = pose.last();
            float u = frame * .25F;
            vertex(vertices, p, -.8F, -.8F, u, 1);
            vertex(vertices, p, .8F, -.8F, u + .25F, 1);
            vertex(vertices, p, .8F, .8F, u + .25F, 0);
            vertex(vertices, p, -.8F, .8F, u, 0);
            buffers.endBatch(type);
        }
        pose.popPose();
    }

    private static void vertex(VertexConsumer v, PoseStack.Pose pose, float x, float y, float u, float t) {
        PortVertex.of(v).addVertex(pose, x, y, 0).setColor(-1).setUv(u, t).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 0, 1).endVertex();
    }
}
