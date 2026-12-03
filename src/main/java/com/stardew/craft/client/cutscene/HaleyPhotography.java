package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventActorEntity;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.cutscene.runtime.EventPlayerActorEntity;
import com.stardew.craft.cutscene.runtime.EventScreenFade;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class HaleyPhotography implements EventCommand {
    public enum Cue { HOLD, SHUTTER, PLACING, STAND, ALBUM }
    private static final ModelResourceLocation BODY = ModelResourceLocation.standalone(id("event/haley/hand_camera"));
    private static final ModelResourceLocation TRIPOD = ModelResourceLocation.standalone(id("event/haley/box_camera"));
    private static final float SCALE = .72f;
    private static EventActorEntity photographer;
    private static Vec3 grip, stand;
    private static float yaw;
    private static int placedAt, flashAt, albumAt;
    private static Cue state;
    private final Cue cue;
    private int elapsed;

    public HaleyPhotography(Cue cue) { this.cue = cue; }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, path);
    }

    public static void clear() {
        photographer = null;
        grip = stand = null;
        state = null;
        flashAt = -100;
        HaleyRanchAlbum.clear();
    }

    @Override public void start(EventPlayer scene) {
        if (!(scene.getActor("haley") instanceof EventActorEntity actor)) return;
        if (cue == Cue.HOLD) {
            clear();
            photographer = actor;
            grip = actor.position().add(0,1,0);
        }
        if (actor != photographer) return;
        int now = scene.presentationTick();
        if (cue == Cue.SHUTTER) {
            flashAt = now;
            shutter();
            return;
        }
        state = cue;
        if (cue == Cue.PLACING) {
            placedAt = now;
            stand = actor.position().add(0,0,.72);
        } else if (cue == Cue.ALBUM) {
            albumAt = now;
            EventScreenFade.clear();
            HaleyRanchAlbum.start();
        }
    }

    @Override public void tick(EventPlayer scene) {
        if (cue != Cue.ALBUM || HaleyRanchAlbum.waitingForShutter()) return;
        HaleyRanchAlbum.tick(++elapsed);
        if (elapsed == 20 || elapsed == 120 || elapsed == 220 || elapsed == 320) shutter();
    }

    @Override public boolean isComplete() { return cue != Cue.ALBUM || elapsed >= 520; }

    private static void shutter() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.CAMERA_NOISE.get(),1));
    }

    public static void sampleHands(EventActorEntity actor, NativeNpcPose pose, float facing, float ground, float partial) {
        if (actor != photographer || state == Cue.STAND || state == Cue.ALBUM) return;
        Vector3f left = handCenter(pose);
        yaw = 180-facing;
        grip = actor.getPosition(partial).add(new Vec3(left.x/16,(left.y+ground)/16,left.z/16)
                .yRot(yaw*Mth.DEG_TO_RAD));
    }

    private static Vector3f handCenter(NativeNpcPose pose) {
        Vector3f left = pose.boneMatrix("forearm_left").transformPosition(new Vector3f(5.4f,12.5f,-.7f));
        Vector3f right = pose.boneMatrix("forearm_right").transformPosition(new Vector3f(-5.4f,12.5f,-.7f));
        return left.lerp(right,.5f);
    }

    public static void renderScheduleCamera(PoseStack stack, MultiBufferSource buffers, int light,
                                            NativeNpcPose pose, float bodyYaw, float ground) {
        Vector3f grip = handCenter(pose);
        Vector3f direction = pose.boneMatrix("body").transformDirection(new Vector3f(0, 0, -1));
        stack.pushPose();
        stack.mulPose(Axis.YP.rotationDegrees(180 - bodyYaw));
        stack.translate(grip.x / 16, (grip.y + ground) / 16 + .048, grip.z / 16);
        stack.mulPose(Axis.YP.rotation((float) Math.atan2(-direction.x, -direction.z)));
        renderModel(stack, buffers, light, BODY);
        stack.popPose();
    }

    private static void renderModel(PoseStack stack, MultiBufferSource buffers, int light, ModelResourceLocation model) {
        stack.scale(SCALE, SCALE, SCALE);
        stack.translate(-.5, -17.5 / 16, -.5);
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(model), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
    }

    @SubscribeEvent public static void world(RenderLevelStageEvent event) {
        if (event.getStage()!=RenderLevelStageEvent.Stage.AFTER_ENTITIES || photographer==null || state==Cue.ALBUM) return;
        var mc = Minecraft.getInstance();
        var scene = EventPlayer.get();
        if (!scene.isRunning() || scene.getActor("haley")!=photographer) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float weight = state == Cue.STAND ? 1 : state == Cue.PLACING
                ? Mth.clamp((scene.presentationTick()+partial-placedAt)/10,0,1) : 0;
        weight *= weight*(3-2*weight);
        // The center of the body is 17.5 model pixels high; the rotated foot pads bottom at 1.70.
        Vec3 center = grip.add(0,.048,0);
        if (weight>0) center = center.lerp(stand.add(0,(17.5-1.70)*SCALE/16,0),weight);
        Vec3 pos = center.subtract(event.getCamera().getPosition());
        PoseStack stack = event.getPoseStack();
        stack.pushPose();
        stack.translate(pos.x,pos.y,pos.z);
        stack.mulPose(Axis.YP.rotationDegrees(Mth.rotLerp(weight,yaw,0)));
        var buffers = mc.renderBuffers().bufferSource();
        int light = LevelRenderer.getLightColor(photographer.level(),BlockPos.containing(center));
        renderModel(stack, buffers, light, state == Cue.STAND ? TRIPOD : BODY);
        stack.popPose();
        buffers.endBatch(Sheets.cutoutBlockSheet());
    }

    @SubscribeEvent public static void overlay(RenderGuiEvent.Post event) {
        if (photographer == null) return;
        var scene = EventPlayer.get();
        if (!scene.isRunning() || scene.getActor("haley") != photographer) return;
        GuiGraphics g = event.getGuiGraphics();
        int now = scene.presentationTick();
        if (state != Cue.ALBUM) {
            int age = now-flashAt;
            if (age>=0 && age<6) g.fill(0,0,g.guiWidth(),g.guiHeight(),((6-age)*23<<24)|0xffffff);
            return;
        }
        HaleyRanchAlbum.draw(g);
    }

    public static void poseForPrint(PlayerModel<EventPlayerActorEntity> model) {
        HaleyRanchAlbum.poseFarmer(model);
    }
}
