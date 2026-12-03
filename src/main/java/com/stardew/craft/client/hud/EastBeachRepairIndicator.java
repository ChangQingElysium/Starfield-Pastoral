package com.stardew.craft.client.hud;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class EastBeachRepairIndicator {
    private static final RenderType ICON = RenderType.entityCutoutNoCull(ResourceLocation.fromNamespaceAndPath(
            "stardewcraft", "textures/misc/east_beach_repair.png"));
    private static final BlockPos TIP = new BlockPos(91, 59, 106);
    private static final BlockPos GAP = TIP.east(2);

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        var level = Minecraft.getInstance().level;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || level == null
                || level.dimension() != com.stardew.craft.core.ModDimensions.STARDEW_VALLEY
                || !TIP.closerToCenterThan(event.getCamera().getPosition(), 24)
                || !level.getBlockState(TIP).is(net.minecraft.world.level.block.Blocks.STRIPPED_SPRUCE_LOG)
                || !level.getBlockState(GAP).is(net.minecraft.world.level.block.Blocks.WATER)
                || com.stardew.craft.cutscene.runtime.EventPlayer.get().isRunning()) return;
        double bob = .09 * Math.sin((level.getGameTime() + event.getPartialTick().getGameTimeDeltaPartialTick(false)) * .20);
        var buf = Minecraft.getInstance().renderBuffers().bufferSource();
        var ps = event.getPoseStack();
        var cam = event.getCamera().getPosition();
        ps.pushPose();
        ps.translate(TIP.getX() + .5 - cam.x, TIP.getY() + 1.7 + bob - cam.y, TIP.getZ() + .5 - cam.z);
        ps.mulPose(event.getCamera().rotation());
        var pose = ps.last().pose();
        var vertices = buf.getBuffer(ICON);
        vertex(vertices, pose, -.32F, .384F, 0, 0);
        vertex(vertices, pose, .32F, .384F, 1, 0);
        vertex(vertices, pose, .32F, -.384F, 1, 1);
        vertex(vertices, pose, -.32F, -.384F, 0, 1);
        ps.popPose();
        buf.endBatch(ICON);
    }

    private static void vertex(VertexConsumer v, Matrix4f pose, float x, float y, int u, int t) {
        v.addVertex(pose, x, y, 0).setColor(-1).setUv(u, t).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xf000f0).setNormal(0, 0, 1);
    }
}
