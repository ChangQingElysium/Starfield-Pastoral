package com.stardew.craft.client.render;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.gingerisland.IslandMermaidRenderer;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.client.sound.StardewMusicManager;
import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.festival.nightmarket.NightMarketMermaidService;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid=StardewCraft.MODID, value=Dist.CLIENT)
public final class NightMarketMermaidStage {
    // MermaidHouse.mermaidFrames, 78 beats per minute. The last pose is held behind the closing curtain.
    private static final int[] SCORE = {
        1,0,2,0,1,0,2,0,3,3, 3,4,3,3,3,4,3,3,3,4, 3,3,3,4,3,3,3,4,3,3,
        4,4,3,3,3,3,0,0,0,0, 3,3,3,4,3,3,3,4,3,3, 3,4,3,3,3,4,3,3,3,4,
        3,3,4,4,3,3,3,3,0,0, 0,0,3,3,3,3,4,4,4,4, 3,3,3,3,0,0,5,6,5,6,
        7,8,8
    };
    private static final BlockPos SINGER = NightMarketMermaidService.CABIN.offset(4,2,3);
    private static final NativeNpcPoseRenderer GEOMETRY = new NativeNpcPoseRenderer();
    private static ClientLevel auditorium;
    private static long entered;
    private static MermaidSongEffects projection;
    private static final long[] flashes = new long[5];
    private static final int[] CLAM_COLORS = {0xff69b4,0xffa500,0xffff00,0x00ffff,0x00ff00};
    private static int lastBubble;
    private static boolean playing;
    private static NativeNpcModel model;
    private static NativeNpcPose pose, next;
    private NightMarketMermaidStage() {}

    public static void enter(long tick) {
        stop();
        auditorium = Minecraft.getInstance().level;
        entered = tick;
        projection = new MermaidSongEffects(tick);
        java.util.Arrays.fill(flashes, -1000);
        lastBubble = -1;
        StardewMusicManager.stopForCutsceneSilence();
    }

    private static void stop() {
        if (auditorium != null) {
            StardewMusicManager.stopForCutsceneSilence();
            StardewMusicManager.releaseCutsceneOverride();
        }
        auditorium = null;
        projection = null;
        playing = false;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (auditorium == null) return;
        if (mc.level != auditorium || mc.player == null || mc.level.dimension() != ModDimensions.STARDEW_VALLEY
                || !NightMarketMermaidService.inside(mc.player.blockPosition())) { stop(); return; }
        double t = (auditorium.getGameTime() - entered - 60) / 20.0;
        if (!playing && t >= 0) {
            playing = true;
            if (t < 2) StardewMusicManager.playForCutscene(ModSounds.MUSIC_MERMAID_SONG.get(), false);
        }
        int beat = (int)(t * 1.3);
        if (t >= 27.692 && t < 55.385 && beat != lastBubble) {
            lastBubble = beat;
            var r = auditorium.random;
            double x = SINGER.getX() - 2 + r.nextFloat()*5;
            auditorium.addParticle(ParticleTypes.BUBBLE_POP, x, SINGER.getY()+.65, SINGER.getZ()+.75, 0,.035,0);
            auditorium.addParticle(ParticleTypes.END_ROD, x, SINGER.getY()+.3, SINGER.getZ()+.75, 0,.035,0);
        }
        if (t >= 64.615 && t < 67.5 && (auditorium.getGameTime() & 1)==0) {
            var r = auditorium.random;
            auditorium.addParticle(ParticleTypes.FIREWORK, SINGER.getX()-2+r.nextFloat()*5,
                    SINGER.getY()+2.4+r.nextFloat(), SINGER.getZ()+r.nextFloat(), 0,-.025,0);
        }
    }

    public static void flash(int note) {
        if (auditorium != null && note >= 0 && note < flashes.length) flashes[note] = auditorium.getGameTime();
    }

    @SubscribeEvent public static void projection(net.minecraftforge.client.event.RenderGuiEvent.Post event) {
        if (auditorium == null || projection == null || Minecraft.getInstance().screen != null) return;
        double tick = auditorium.getGameTime()+event.getPartialTick();
        projection.render(event.getGuiGraphics(), (tick-entered-60)/20);
    }

    private static void drawFlashes(RenderLevelStageEvent event, double tick) {
        var eye = event.getCamera().getPosition();
        var pose = event.getPoseStack();
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        var sheet = net.minecraft.client.renderer.RenderType.entityTranslucentEmissive(MermaidSongEffects.SPRITES);
        boolean drew = false;
        for (int note=0; note<flashes.length; note++) {
            float alpha = (float)(1-(tick-flashes[note])*.09); // Original alphaFade is .03 per 60 Hz frame.
            if (alpha<=0) continue;
            drew = true;
            int color=(Math.round(255*Math.min(1,alpha))<<24) | CLAM_COLORS[note];
            var pos=NightMarketMermaidService.FIRST_SHELL.east(note);
            pose.pushPose();
            pose.translate(pos.getX()+.5-eye.x,pos.getY()+.29-eye.y,pos.getZ()+.5-eye.z);
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(-53));
            var out=buffers.getBuffer(sheet);
            flashVertex(pose,out,-.34f,.375f,125,126,color);
            flashVertex(pose,out,-.34f,-.375f,125,138,color);
            flashVertex(pose,out,.34f,-.375f,136,138,color);
            flashVertex(pose,out,.34f,.375f,136,126,color);
            pose.popPose();
        }
        if (drew) buffers.endBatch(sheet);
    }

    private static void flashVertex(com.mojang.blaze3d.vertex.PoseStack pose,com.mojang.blaze3d.vertex.VertexConsumer out,
                                    float x,float y,int u,int v,int color) {
        PortVertex.of(out).addVertex(pose.last().pose(),x,y,0).setColor(color).setUv(u/512f,v/640f)
                .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                .setLight(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT).setNormal(pose.last(),0,0,1).endVertex();
    }

    @SubscribeEvent public static void hideStageBoundary(net.minecraftforge.client.event.RenderHighlightEvent.Block event) {
        var pos = event.getTarget().getBlockPos();
        if (auditorium != null && pos.getZ() == NightMarketMermaidService.CABIN.getZ()+5
                && NightMarketMermaidService.inside(pos) && auditorium.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.BARRIER))
            event.setCanceled(true);
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (auditorium == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        if (mc.level != auditorium || mc.player == null || !NightMarketMermaidService.inside(mc.player.blockPosition())) return;
        double tick = auditorium.getGameTime()+event.getPartialTick();
        drawFlashes(event,tick);
        double time = (tick-entered-60)/20;
        var stack = event.getPoseStack();
        var eye = event.getCamera().getPosition();
        var lightPos = SINGER.south(1);
        stack.pushPose();
        stack.translate(lightPos.getX()+.5-eye.x, lightPos.getY()+.025-eye.y, lightPos.getZ()+.72-eye.z);
        MermaidStageCurtain.draw(mc, stack, LevelRenderer.getLightColor(auditorium, lightPos), time);
        stack.popPose();
        var current = IslandMermaidRenderer.performerModel();
        if (current == null) return;
        if (model != current) {
            model = current;
            pose = new NativeNpcPose(model);
            next = new NativeNpcPose(model);
        }
        double beat = Math.max(0,time * 1.3);
        int i = (int)Math.min(beat,SCORE.length-1);
        double phase = beat - Math.floor(beat);
        sample(pose, SCORE[i], time);
        sample(next, SCORE[Math.min(i+1,SCORE.length-1)], time);
        pose.blendFrom(next, phase*phase*(3-2*phase));
        var buffers = mc.renderBuffers().bufferSource();
        int light = LevelRenderer.getLightColor(auditorium, SINGER);
        stack.pushPose();
        stack.translate(SINGER.getX()+.5-eye.x,SINGER.getY()-eye.y,SINGER.getZ()+.5-eye.z);
        NativeNpcPoseRenderer.applyModelTransform(stack, model, 0);
        GEOMETRY.renderGeometry(stack,buffers,light,model,pose);
        stack.popPose();
    }

    private static void sample(NativeNpcPose target,int frame,double time) {
        target.reset();
        target.apply("source_idle", time);
        switch (frame) {
            case 1,2 -> target.apply("source_dance", frame==1 ? .35 : 1.07);
            case 3,4 -> {
                target.addRotation("head", frame==3 ? 2 : -4, frame==3 ? 0 : -8, frame==3 ? -2 : 2);
                target.addRotation("gesture_forearm", frame==3 ? 6 : 19,0,frame==3 ? 2 : -4);
            }
            case 5,6 -> target.apply("source_wave", frame==5 ? .22 : .72);
            case 7,8 -> target.apply("source_reward", frame==7 ? .52 : 1.51);
            default -> { }
        }
    }
}
