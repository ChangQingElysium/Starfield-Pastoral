package com.stardew.craft.client.render;

import com.stardew.craft.core.ModDimensions;
import com.stardew.craft.festival.nightmarket.NightMarketSubmarineService;
import com.stardew.craft.festival.nightmarket.SubmarineVoyage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import com.stardew.craft.port.PortVertex;
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class SubmarineHatchRenderer {
    private static final ModelResourceLocation PORT = model("shutter_port");
    private static final ModelResourceLocation STARBOARD = model("shutter_starboard");

    private static final ModelResourceLocation FRAME = model("pilot_frame");
    private static final ModelResourceLocation MARKER = model("pilot_marker");
    private static final ModelResourceLocation LAMP_OFF = model("pilot_lamp_off");
    private static final ModelResourceLocation LAMP_RED = model("pilot_lamp_red");
    private static final ModelResourceLocation LAMP_GREEN = model("pilot_lamp_green");

    private static ModelResourceLocation model(String name) {
        return new ModelResourceLocation(new ResourceLocation("stardewcraft:festival/night_market/" + name), "standalone");
    }

    private static final ModelResourceLocation[] FITTINGS = {model("cabin_window"), model("cabin_console"), model("cabin_rim"), model("cabin_coral")};
    private static boolean market;
    private static long diveStart = -1;
    private static SubmarineVoyage voyage = SubmarineVoyage.DOCKED;

    public static void update(boolean open, SubmarineVoyage state) {
        if (!open || state.docked()) diveStart = -1;
        else if (!state.returning()) diveStart = state.startedAt();
        market = open;
        voyage = state;
    }

    public static SubmarineVoyage voyage() { return voyage; }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        update(false, SubmarineVoyage.DOCKED);
        SubmarineWindowRenderer.reset();
        com.stardew.craft.client.sound.StardewMusicManager.setNightMarketFestivalOpen(false);
    }

    @SubscribeEvent
    public static void draw(RenderLevelStageEvent event) {
        if (!market || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        var level = mc.level;
        var start = NightMarketSubmarineService.POOL_MIN;
        var eye = event.getCamera().getPosition();
        if (level == null || level.dimension() != ModDimensions.STARDEW_VALLEY || !start.closerToCenterThan(eye, 28)
                || !NightMarketSubmarineService.installed(level)) return;
        double time = level.getGameTime() + event.getPartialTick();
        double aperture = voyage.aperture(time);

        var pose = event.getPoseStack();
        var buffer = mc.renderBuffers().bufferSource();
        if (NightMarketSubmarineService.isInsideSubmarineBounds(net.minecraft.core.BlockPos.containing(eye))
                || com.stardew.craft.client.interior.TownDoorRenderContext.isRendering() && Math.abs(eye.y-46)<4) {
            SubmarineWindowRenderer.draw(pose, buffer, eye, voyage, diveStart, time);
        }
        var sheet = Sheets.cutoutBlockSheet();
        var out = buffer.getBuffer(sheet);
        pose.pushPose();
        pose.translate(13 - eye.x, 43 - eye.y, 147 - eye.z);
        int cabinLight = LevelRenderer.getLightColor(level, start.above(2));
        for (var fitting : FITTINGS) {
            mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), out, null,
                    mc.getModelManager().getModel(fitting), 1, 1, 1, cabinLight, OverlayTexture.NO_OVERLAY);
        }
        pose.popPose();
        pose.pushPose();
        var lamp = NightMarketSubmarineService.PILOT_LIGHT;
        pose.translate(18.5625 - eye.x, 44 - eye.y, 153.875 - eye.z);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180));
        int instrumentLight = LevelRenderer.getLightColor(level, lamp);
        var signal = voyage.signal(level.getGameTime());
        drawInstrument(mc, FRAME, pose, out, instrumentLight);
        drawInstrument(mc, switch (signal) {
            case OFF -> LAMP_OFF;
            case RED -> LAMP_RED;
            case GREEN -> LAMP_GREEN;
        }, pose, out, signal == SubmarineVoyage.Signal.OFF ? instrumentLight : net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
        pose.translate(0, -26 * voyage.depth(time) / 16.0, 0);
        drawInstrument(mc, MARKER, pose, out, instrumentLight);
        pose.popPose();
        if (aperture < 1) {
            pose.pushPose();
            pose.translate(start.getX() - eye.x, start.getY() + 3.0/16 - eye.y, start.getZ() - eye.z);
            int light = LevelRenderer.getLightColor(level, start.offset(4, 1, 2));
            float travel = (float)(aperture * 100 / 16);
            drawLeaf(mc, PORT, -travel, pose.last(), out, light);
            drawLeaf(mc, STARBOARD, travel, pose.last(), out, light);
            pose.popPose();
        }
        buffer.endBatch(sheet);

    }

    private static void drawInstrument(Minecraft mc, ModelResourceLocation model, PoseStack pose,
                                       VertexConsumer out, int light) {
        // Source units are halved on export to keep the tall dial within Java block model limits.
        pose.pushPose();
        pose.scale(2, 2, 2);
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), out, null,
                mc.getModelManager().getModel(model), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    private static void drawLeaf(Minecraft mc, ModelResourceLocation model, float travel,
                                 PoseStack.Pose pose, VertexConsumer out, int light) {
        var baked = mc.getModelManager().getModel(model);
        var random = RandomSource.create(0);
        for (var quad : baked.getQuads(null, null, random)) {
            drawClipped(quad, travel, pose, out, light);
        }
    }

    /** Axis-aligned plate faces stay rectangles when they pass under either deck lip.
     * Slide their UVs with the plate, trimming just the portion hidden by the deck. */
    private static void drawClipped(BakedQuad quad, float travel, PoseStack.Pose pose, VertexConsumer out, int light) {
        int[] data = quad.getVertices();
        int stride = data.length / 4;
        float min = Float.POSITIVE_INFINITY, max = Float.NEGATIVE_INFINITY;
        for (int offset = 0; offset < data.length; offset += stride) {
            float x = coordinate(data,offset) + travel;
            min = Math.min(min, x);
            max = Math.max(max, x);
        }
        int width = NightMarketSubmarineService.POOL_WIDTH;
        if (max <= 0 || min >= width) return;
        var facing = quad.getDirection();
        for (int i=0; i<4; i++) {
            int at = i*stride;
            float x = coordinate(data,at) + travel;
            float u = Float.intBitsToFloat(data[at+4]), v = Float.intBitsToFloat(data[at+5]);
            float visibleX = Mth.clamp(x, 0, width);
            if (visibleX != x) {
                int other = ((i+1)%4)*stride;
                if (data[other]==data[at]) other = ((i+3)%4)*stride;
                float distance = coordinate(data,other) - coordinate(data,at);
                float fraction = (visibleX-x)/distance;
                u = Mth.lerp(fraction,u,Float.intBitsToFloat(data[other+4]));
                v = Mth.lerp(fraction,v,Float.intBitsToFloat(data[other+5]));
            }
            PortVertex.of(out).addVertex(pose,visibleX,coordinate(data,at+1),coordinate(data,at+2))
                    .setColor(-1).setUv(u,v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                    .setNormal(pose,facing.getStepX(),facing.getStepY(),facing.getStepZ()).endVertex();
        }
    }

    private static float coordinate(int[] data, int offset) {
        return 8 * Float.intBitsToFloat(data[offset]);
    }
}
