package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.ModBlocks;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.network.ShrineCandlesPayload;
import com.stardew.craft.cutscene.runtime.CutsceneAnchorRegistry;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.farm.GrandpaEvaluation;
import com.stardew.craft.sound.ModSounds;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

import com.stardew.craft.port.PortVertex;
/** Original seven-frame flames on the four authored cups, in Farm.addGrandpaCandles order. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class GrandpaCandles implements EventCommand {
    private record Display(int count, long start) {}
    private static final Map<BlockPos, Display> visible = new HashMap<>();
    private static final RenderType FLAME = RenderType.entityTranslucentEmissive(
            new ResourceLocation(StardewCraft.MODID, "textures/gui/cursors.png"));
    private static final int[][] CUPS = {{20,14,4},{19,23,20},{-3,23,20},{-4,14,4}};
    private static long session;
    private static int sceneStart;

    private static BlockPos sceneSite() {
        var story = EventPlayer.get();
        if (!story.isRunning() || !GrandpaEvaluation.LIGHT_CANDLES.equals(story.currentEvent().id())) return null;
        var site = CutsceneAnchorRegistry.get("grandpa_shrine");
        return site == null ? null : BlockPos.containing(site).below();
    }

    @Override public void start(EventPlayer player) {
        session = player.sessionId();
        sceneStart = player.presentationTick();
        var tier = CutsceneAnchorRegistry.get("grandpa_tier");
        if (tier != null && sceneSite() != null) playIgnition(sceneSite(), (int)tier.x);
        player.sendServerAction("light_grandpa_candles", "");
    }
    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }

    public static void update(ShrineCandlesPayload packet) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        if (packet.candles() <= 0) visible.remove(packet.site());
        else {
            visible.put(packet.site(), new Display(Math.min(4,packet.candles()), packet.ignition()
                    ? mc.level.getGameTime() : -20));
            if (packet.ignition() && !packet.site().equals(sceneSite())) playIgnition(packet.site(), packet.candles());
        }
    }

    private static void playIgnition(BlockPos site, int count) {
        var sounds = Minecraft.getInstance().getSoundManager();
        for (int i=0; i<count; i++) {
            var sound = new SimpleSoundInstance(ModSounds.FIREBALL.get(), SoundSource.BLOCKS, 1, 1,
                    SoundInstance.createUnseededRandom(), site.above());
            if (i == 0) sounds.play(sound); else sounds.playDelayed(sound, i*2);
        }
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { visible.clear(); session = 0; }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != ModDimensions.STARDEW_VALLEY) return;
        var scene = sceneSite();
        long now = mc.level.getGameTime();
        visible.forEach((site, display) -> {
            if (!site.equals(scene)) render(event, site, display.count, now - display.start);
        });
        var story = EventPlayer.get();
        if (scene != null && session == story.sessionId()) {
            var tier = CutsceneAnchorRegistry.get("grandpa_tier");
            if (tier != null) render(event, scene, (int)tier.x, story.presentationTick() - sceneStart);
        }
    }

    private static void render(RenderLevelStageEvent event, BlockPos site, int count, long elapsed) {
        var mc = Minecraft.getInstance();
        var camera = event.getCamera();
        if (!site.closerToCenterThan(camera.getPosition(), 40) || !mc.level.hasChunkAt(site)) return;
        var state = mc.level.getBlockState(site);
        if (!state.is(ModBlocks.SHRINE.get()) || state.getValue(MapDecorStaticBlock.PART) != MapDecorStaticBlock.Part.MAIN) return;
        var pose = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        float rotation = 180 - state.getValue(MapDecorStaticBlock.FACING).toYRot();
        var origin = site.getCenter().subtract(camera.getPosition());
        pose.pushPose();
        pose.translate(origin.x, origin.y-.5, origin.z);
        pose.mulPose(Axis.YP.rotationDegrees(rotation));
        for (int i=0; i<count; i++) {
            int[] cup = CUPS[i];
            pose.pushPose();
            pose.translate((cup[0]-8)/16.0, cup[1]/16.0, (cup[2]-8)/16.0);
            pose.pushPose();
            pose.scale(1, .8333333f, 1);
            pose.translate(-.5, 0, -.5);
            mc.getBlockRenderer().renderSingleBlock(Blocks.CANDLE.defaultBlockState(), pose, buffers,
                    LevelRenderer.getLightColor(mc.level,site.above()), OverlayTexture.NO_OVERLAY);
            pose.popPose();
            if (elapsed >= i) {
                pose.translate(0,5.0/16,0);
                pose.mulPose(Axis.YP.rotationDegrees(-rotation));
                pose.mulPose(camera.rotation());
                var vertices = buffers.getBuffer(FLAME);
                int u = 536 + 8 * (int)Math.floorMod(elapsed-i,7);
                var matrix = pose.last().pose();
                vertex(vertices,matrix,-.1875f,-.035f,u,1953);
                vertex(vertices,matrix,.1875f,-.035f,u+8,1953);
                vertex(vertices,matrix,.1875f,.34f,u+8,1945);
                vertex(vertices,matrix,-.1875f,.34f,u,1945);
            }
            pose.popPose();
        }
        pose.popPose();
        buffers.endBatch(FLAME);
    }

    private static void vertex(VertexConsumer out, Matrix4f pose, float x, float y, int u, int v) {
        PortVertex.of(out).addVertex(pose,x,y,0).setColor(-1).setUv(u/704f,v/2256f).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(0,0,1).endVertex();
    }
}
