package com.stardew.craft.client.render;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stardew.craft.communitycenter.quarry.QuarryBridge;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import java.util.ArrayList;
import java.util.List;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class CommunityRepairArt {
    private record Sheet(RenderType layer, int width, int height) {}
    private static final Sheet ANIMATIONS = new Sheet(RenderType.entityTranslucentEmissive(
            new ResourceLocation("stardewcraft", "textures/gui/overnight/animations.png")), 640, 3328);
    private record Spark(BlockPos pos, int row, long birth) {}
    private static final List<Spark> sparks = new ArrayList<>();
    private static ClientLevel sparkLevel;
    private static final Vec3 BRIDGE = new Vec3(138.5, 81, -116.5);
    private static final List<BlockPos> WORK_LIGHTS = List.of(new BlockPos(133, 83, -117), new BlockPos(142, 83, -117));
    private static ClientLevel litLevel;
    private static final net.minecraft.world.level.block.state.BlockState LIGHT =
            net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState();

    private static void updateLight(ClientLevel level, boolean on) {
        if (litLevel != null && (!on || level != litLevel)) {
            for (BlockPos pos : WORK_LIGHTS) {
                if (litLevel.hasChunkAt(pos) && litLevel.getBlockState(pos) == LIGHT)
                    litLevel.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
            litLevel = null;
        }
        if (on) {
            for (BlockPos pos : WORK_LIGHTS) {
                if (level.hasChunkAt(pos) && level.isEmptyBlock(pos)) level.setBlock(pos, LIGHT, 3);
            }
            litLevel = level;
        }
    }
    private CommunityRepairArt() {}

    public static void star(BlockPos pos) {
        var level = Minecraft.getInstance().level;
        if (level != null) level.addAlwaysVisibleParticle(com.stardew.craft.weather.ModParticles.JUNIMO_PLAQUE_STAR.get(),
                pos.getX() + .5, pos.getY() + 1.2, pos.getZ() + .5, 0, 0, 0);
    }

    public static void appear(BlockPos pos, int row) {
        if (row == 5 || row == 46) remember(pos, row);
    }

    private static void remember(BlockPos pos, int row) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        if (sparkLevel != level) sparks.clear();
        sparkLevel = level;
        sparks.add(new Spark(pos, row, level.getGameTime()));
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level == null || level != sparkLevel) {
            sparks.clear();
            sparkLevel = null;
        } else {
            sparks.removeIf(s -> level.getGameTime() - s.birth() >= 16);
        }
        var scene = EventPlayer.get();
        boolean bridge = level != null && level.dimension() == ModDimensions.STARDEW_VALLEY
                && scene.currentEvent() != null && QuarryBridge.isScene(scene.currentEvent().id());
        updateLight(level, bridge);
        if (!bridge) return;
        String id = scene.currentEvent().id();
        int t = scene.presentationTick();
        if (QuarryBridge.JUNIMO.equals(id)) {
            MountainWorksite.workJunimo(scene, "bridge_west", 0x54b94a, 133.5, -116.4, t, 40, BRIDGE);
            MountainWorksite.workJunimo(scene, "bridge_east", 0xffdb36, 142.7, -116.4, t, 46, BRIDGE);
            if (t % 2 == 0) {
                var random = level.random;
                level.addParticle(ParticleTypes.END_ROD,
                        BRIDGE.x + (random.nextDouble() - .5) * 8, 81.12, BRIDGE.z + (random.nextDouble() - .5) * 3,
                        0, .035, 0);
            }
            if (t % 16 == 0) MountainWorksite.sound(ModSounds.JUNIMO_MEEP1.get(), BRIDGE, .8F);
        } else if (t % 23 == 12 || t % 23 == 18) {
            MountainWorksite.sound(ModSounds.HAMMER.get(), BRIDGE, .8F);
        }
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var level = Minecraft.getInstance().level;
        if (level == null || level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        var scene = EventPlayer.get();
        String id = scene.currentEvent() == null ? "" : scene.currentEvent().id();
        if (sparks.isEmpty() && !QuarryBridge.isScene(id)) return;
        var camera = event.getCamera().getPosition();
        var stack = event.getPoseStack();
        stack.pushPose();
        stack.translate(-camera.x, -camera.y, -camera.z);
        for (var spark : sparks) {
            int frame = (int) (level.getGameTime() - spark.birth()) / 2;
            if (frame >= 0 && frame < 8) sprite(stack, ANIMATIONS, spark.pos().getX() + .5,
                    spark.pos().getY() + .25, spark.pos().getZ() + .5, frame * 64, spark.row() * 64, 64, 64, 1F/64);
        }
        float t = scene.presentationTick() + event.getPartialTick();
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        if (QuarryBridge.JOJA.equals(id)) MountainWorksite.drawBridgeCrew(stack, buffers, t / 20);
        stack.popPose();
        buffers.endBatch(ANIMATIONS.layer());
    }

    private static void sprite(PoseStack stack, Sheet sheet, double x, double y, double z,
                               int u, int v, int w, int h, float scale) {
        stack.pushPose();
        stack.translate(x, y + h*scale*.5, z);
        stack.mulPose(PortCamera.cameraOrientation(Minecraft.getInstance().getEntityRenderDispatcher()));
        var buf = Minecraft.getInstance().renderBuffers().bufferSource().getBuffer(sheet.layer());
        for (int i = 0; i < 4; i++) {
            int right = i >= 2 ? 1 : 0, bottom = i == 1 || i == 2 ? 1 : 0;
            PortVertex.of(buf).addVertex(stack.last(), (right-.5F)*w*scale, (.5F-bottom)*h*scale, 0)
                    .setColor(-1).setUv((float)(u+right*w)/sheet.width(), (float)(v+bottom*h)/sheet.height())
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(stack.last(),0,0,1).endVertex();
        }
        stack.popPose();
    }
}
