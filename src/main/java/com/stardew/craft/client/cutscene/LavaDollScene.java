package com.stardew.craft.client.cutscene;

import com.stardew.craft.port.PortCamera;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.*;

@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class LavaDollScene {
    private static ClientLevel scene;
    private static long start;
    private static Vec3 hand, pool;
    public static void start(BlockPos site) {
        var mc=Minecraft.getInstance();
        if (mc.player==null || mc.level==null) return;
        scene=mc.level;start=scene.getGameTime();hand=mc.player.getEyePosition().add(mc.player.getLookAngle().scale(.35)).add(0,-.30,0);
        pool=Vec3.atBottomCenterOf(site).add(1.0,.90,0);
    }
    @SubscribeEvent public static void input(MovementInputUpdateEvent event) {
        if (scene==null || scene!=Minecraft.getInstance().level || scene.getGameTime()-start>=80) return;
        var input=event.getInput();input.forwardImpulse=input.leftImpulse=0;input.jumping=false;
    }
    @SubscribeEvent public static void tick(com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent.Post e) {
        if (scene==null) return;
        var mc=Minecraft.getInstance();
        if (scene!=mc.level || scene.getGameTime()-start>=80) { scene=null;return; }
        if(mc.isPaused()) return;
        long t=scene.getGameTime()-start;
        if(t==17 || t==37) {
            scene.playLocalSound(pool.x,pool.y,pool.z,t==17?ModSounds.DROP_ITEM_IN_WATER.get():ModSounds.TERRARIA_BONE_SERPENT.get(),
                    SoundSource.BLOCKS,1,1,false);
            for(int n=0;n<10;n++)scene.addParticle(ParticleTypes.LAVA,pool.x,pool.y,pool.z,0,.1,0);
        }
    }
    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if(scene==null || scene!=Minecraft.getInstance().level || event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES)return;
        var mc=Minecraft.getInstance();double t=scene.getGameTime()-start+event.getPartialTick();
        var pose=event.getPoseStack();var buffers=mc.renderBuffers().bufferSource();var camera=event.getCamera().getPosition();
        int light=LevelRenderer.getLightColor(scene,BlockPos.containing(pool));
        if(t<17 || t>=49 && t<79) {
            boolean stone=t>=49;double f=stone?(t-49)/30:t/17;
            var at=(stone?pool:hand).lerp(stone?hand:pool,f).add(0,(stone?1.1:.65)*Math.sin(Math.PI*f),0);
            pose.pushPose();pose.translate(at.x-camera.x,at.y-camera.y,at.z-camera.z);
            pose.mulPose(PortCamera.rotation(event.getCamera()));pose.mulPose(Axis.ZP.rotationDegrees((float)(stone?-f*20:f*85)));
            mc.getItemRenderer().renderStatic((stone?ModItems.FAR_AWAY_STONE.get():ModItems.ANCIENT_DOLL.get()).getDefaultInstance(),
                    ItemDisplayContext.FIXED,light,OverlayTexture.NO_OVERLAY,pose,buffers,scene,0);
            pose.popPose();buffers.endBatch();
        }
        if (t < 37 || t >= 78) return;
        double age = t - 37;
        drawSerpentPiece(event, camera, age, "bone_serpent", 1.62f);
        for (int segment = 0; segment < 13; segment++) {
            double elapsed = age - 4.4 - 1.6 * segment;
            if (elapsed >= 0) {
                String part = segment == 12 ? "bone_serpent_tail" : "bone_serpent_body";
                drawSerpentPiece(event, camera, elapsed, part, .54f);
            }
        }
        if (age < 28) {
            for (int i = 0; i < 2; i++) {
                pose.pushPose();
                pose.translate(pool.x-camera.x, pool.y-camera.y-.2, pool.z-camera.z + (i-.5)*.25);
                pose.mulPose(Axis.YP.rotationDegrees(-event.getCamera().getYRot()));
                if (i == 0) pose.scale(-1,1,1);
                String frame = "lava_" + (int)(age/(i==0 ? 1.4 : 1.2))%4;
                ForestPylonScene.billboard(pose,buffers,ForestPylonScene.texture(frame),1.6f,1.0f,LightTexture.FULL_BRIGHT);
                pose.popPose();
            }
        }
    }

    private static void drawSerpentPiece(RenderLevelStageEvent event, Vec3 camera, double age, String sprite, float height) {
        var pose = event.getPoseStack();
        var buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        double lift = age*.23;
        if (lift>5.5) return;
        double visible = Math.min(height, lift);
        if (visible <= .01) return;
        pose.pushPose();
        pose.translate(pool.x-camera.x, pool.y-camera.y+Math.max(0,lift-height), pool.z-camera.z);
        pose.mulPose(Axis.YP.rotationDegrees(-event.getCamera().getYRot()));
        pose.translate(.07*Math.sin(age*Math.PI/5),0,0);
        ForestPylonScene.billboard(pose,buffers,ForestPylonScene.texture(sprite),.88f,(float)visible,LightTexture.FULL_BRIGHT);
        pose.popPose();
    }
}
