package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class GeorgeGiftParcels {
    // JoshHouse 5837189. Offsets from George, with clearance around his wheel rims.
    private record Parcel(double dx, double dz, float size, int yaw) {}
    private static final Parcel[] CREAM = {
            new Parcel(-1,-2,.92f,0), new Parcel(1.5,-.5,.92f,6),
            new Parcel(-1.5,-1,.9f,-8), new Parcel(2,-2,.9f,4),
            new Parcel(1,-2,.91f,-4), new Parcel(.81,.81,.64f,0),
            new Parcel(-.75,1.48,.65f,-4), new Parcel(-1.11,2.04,.62f,0),
            new Parcel(-.43,2.04,.62f,4), new Parcel(-3,-1,.64f,0)
    };
    private static final Parcel RED = new Parcel(-1,0,.84f,0);
    private static final ModelResourceLocation CREAM_BODY = model("event/george_gifts/cream_body");
    private static final ModelResourceLocation CREAM_LID = model("event/george_gifts/cream_lid");
    private static final ModelResourceLocation RED_BODY = model("event/george_gifts/red_body");
    private static final ModelResourceLocation RED_LID = model("event/george_gifts/red_lid");
    private static final ModelResourceLocation LEEK = model("block/crop3d/forage_leek/mature");
    private static int opened = -1;
    private GeorgeGiftParcels() {}
    private static ModelResourceLocation model(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(StardewCraft.MODID, name));
    }

    public record Cue(boolean open) implements EventCommand {
        @Override public void start(EventPlayer player) { opened = open ? player.presentationTick() : -1; }
        @Override public void tick(EventPlayer player) {}
        @Override public boolean isComplete() { return true; }
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        var story = EventPlayer.get();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || !story.isRunning()
                || !"special_order_george_gifts".equals(story.currentEvent().id()) || story.getActor("george") == null) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var pose = event.getPoseStack();
        var camera = event.getCamera().getPosition();
        var buffers = mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(58.45-camera.x, 22-camera.y, -.68-camera.z);
        for (Parcel p : CREAM) parcel(p, CREAM_BODY, CREAM_LID, 0, pose, buffers);
        float t = opened < 0 ? 0 : Mth.clamp((story.presentationTick()
                + event.getPartialTick().getGameTimeDeltaPartialTick(false) - opened) / 12, 0, 1);
        parcel(RED, RED_BODY, RED_LID, t, pose, buffers);
        pose.popPose();
        buffers.endBatch(Sheets.cutoutBlockSheet());
    }

    private static void parcel(Parcel p, ModelResourceLocation body, ModelResourceLocation lid, float t,
                               PoseStack pose, MultiBufferSource buffers) {
        var level = Minecraft.getInstance().level;
        int light = LevelRenderer.getLightColor(level, BlockPos.containing(58.45+p.dx,22,-.68+p.dz));
        pose.pushPose();
        pose.translate(p.dx,0,p.dz);
        pose.mulPose(Axis.YP.rotationDegrees(p.yaw));
        pose.scale(p.size,p.size,p.size);
        pose.translate(-.5,0,-.5);
        drawParcel(body, lid, t, pose, buffers, light);
        pose.popPose();
    }

    static void drawRed(float progress, PoseStack pose, MultiBufferSource buffers, int light) {
        drawParcel(RED_BODY, RED_LID, progress, pose, buffers, light);
    }

    private static void drawParcel(ModelResourceLocation body, ModelResourceLocation lid, float t,
                                   PoseStack pose, MultiBufferSource buffers, int light) {
        draw(body,pose,buffers,light);
        pose.pushPose();
        // The ribboned lid tips over the near corner and lands beside the open box.
        double slide = Mth.smoothstep(t);
        pose.translate(.38*slide, .18*Math.sin(t*Math.PI)-.685*slide, .87*slide);
        pose.translate(.5,.69,.5);
        pose.mulPose(Axis.XP.rotationDegrees((float)(-42*Math.sin(t*Math.PI))));
        pose.mulPose(Axis.YP.rotationDegrees((float)(16*slide)));
        pose.translate(-.5,-.69,-.5);
        draw(lid,pose,buffers,light);
        pose.popPose();
    }

    public static void leekInLap(NativeNpcPose george, float yaw, float groundOffset, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        var palm = george.boneMatrix("forearm_right").transformPosition(new Vector3f(-5.5f,10.8f,1));
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180-yaw));
        pose.translate(palm.x/16, (palm.y+groundOffset)/16, palm.z/16);
        pose.mulPose(Axis.ZP.rotationDegrees(-54));
        pose.scale(.54f,.54f,.54f);
        pose.translate(-.5,-.16,-.5);
        draw(LEEK,pose,buffers,light);
        pose.popPose();
    }

    private static void draw(ModelResourceLocation key, PoseStack pose, MultiBufferSource buffers, int light) {
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null,mc.getModelManager().getModel(key),1,1,1,light,OverlayTexture.NO_OVERLAY);
    }
}
