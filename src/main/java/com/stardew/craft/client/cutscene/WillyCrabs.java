package com.stardew.craft.client.cutscene;

import com.google.gson.Gson;
import com.mojang.math.Axis;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

/** The thirteen temporary sprites in Event.willyCrabExperiment, fitted to the fish shop. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public record WillyCrabs(int removeGroup) implements EventCommand {
    private record Crab(int group, double x, double z, int frameMs, int yaw, int travelMs) {}
    private static final Crab[] CRABS = {
            new Crab(11, 62.5, 143.5, 250, 180, 0), new Crab(1, 62.3, 145.4, 200, -22, 8000),
            new Crab(11, 61.45, 145.9, 100, 161, 0), new Crab(11, 65.4, 142.5, 100, 186, 0),
            new Crab(22, 64.45, 145.55, 140, 153, 0), new Crab(22, 68.8, 144.5, 140, 190, 0),
            new Crab(222, 66.5, 142.85, 170, -24, 0), new Crab(222, 66.4, 145.6, 190, 12, 0),
            new Crab(222, 68.3, 143.45, 150, 27, 0), new Crab(2, 64.55, 146.55, 200, -14, 0),
            new Crab(3, 68.6, 145.85, 180, 168, 10000), new Crab(33, 69.8, 146, 220, -35, 0),
            new Crab(33, 70.55, 144.65, 150, 26, 0)
    };
    private static final Set<Integer> caught = new HashSet<>();
    private static final NativeNpcPoseRenderer renderer = new NativeNpcPoseRenderer();
    private static Rig rig;
    private static long startTick = -1;

    @Override public void start(EventPlayer player) {
        if (removeGroup == 0) {
            caught.clear();
            startTick = Minecraft.getInstance().level.getGameTime();
        } else caught.add(removeGroup);
    }
    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }
    public static void clear() { startTick = -1; caught.clear(); }

    @EventBusSubscriber(modid = "stardewcraft", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Resources {
        @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((ResourceManagerReloadListener) resources -> {
                var id = ResourceLocation.parse("stardewcraft:pond_fish/crab.json");
                try (var reader = resources.openAsReader(id)) {
                    rig = rig(new Gson().fromJson(reader, NativeNpcModel.class));
                } catch (java.io.IOException e) { throw new IllegalStateException("Cannot read the fish shop crab", e); }
            });
        }
    }

    private record Rig(NativeNpcModel model, NativeNpcPose pose) {}
    // Keep the pond artwork intact. Only the event rig moves its pincers and the eight leg planes.
    private static Rig rig(NativeNpcModel source) {
        var bones = new ArrayList<>(source.bones());
        int first = bones.size();
        for (int side : new int[]{-1, 1}) {
            String name = side < 0 ? "left" : "right";
            bones.add(new NativeNpcModel.Bone("pincer_" + name, 0, new float[]{side * 2.5f, 5, -2}, new float[3]));
            for (int leg = 0; leg < 4; leg++)
                bones.add(new NativeNpcModel.Bone("foot_" + name + leg, 0,
                        new float[]{side * 3, 3.5f, -2 + leg * 1.5f}, new float[3]));
        }
        var quads = new ArrayList<NativeNpcModel.Quad>();
        for (var q : source.quads()) {
            String part = q.sourcePart();
            float x = 0, y = 0, z = 0;
            for (var vertex : q.vertices()) { x += vertex[0] / 4; y += vertex[1] / 4; z += vertex[2] / 4; }
            int pincer = first + (x < 0 ? 0 : 5), bone = q.bone();
            if (part.startsWith("claw_") || part.startsWith("outline_") && Math.abs(x) >= 2.7 && z < -1.7 && y > 3.8)
                bone = pincer;
            if (part.startsWith("leg_")) bone = pincer + 1 + Integer.parseInt(part.substring(part.lastIndexOf('_') + 1));
            quads.add(new NativeNpcModel.Quad(bone, q.vertices(), q.normal(), q.translucent(), part, q.cull(), q.skin()));
        }
        var model = new NativeNpcModel(source.version(), source.texture(), bones, quads, source.clips(), source.profile());
        return new Rig(model, new NativeNpcPose(model));
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (startTick < 0 || rig == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        double ms = (mc.level.getGameTime() - startTick + event.getPartialTick().getGameTimeDeltaPartialTick(false)) * 50;
        var camera = event.getCamera().getPosition();
        var stack = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        for (var crab : CRABS) {
            if (caught.contains(crab.group)) continue;
            double swipe = Math.sin(ms * Math.PI / (2 * crab.frameMs));
            double z = crab.z + (crab.travelMs == 0 ? 0 : .5 * Math.sin(ms * 2 * Math.PI / crab.travelMs));
            var pose = rig.pose;
            pose.reset();
            pose.addRotation("pincer_left", 7 + 12 * swipe, -7 * swipe, 0);
            pose.addRotation("pincer_right", 7 - 12 * swipe, -7 * swipe, 0);
            for (int i = 0; i < 4; i++) {
                double swing = (i % 2 == 0 ? 1 : -1) * swipe * 12;
                pose.addRotation("foot_left" + i, 0, swing, 0);
                pose.addRotation("foot_right" + i, 0, -swing, 0);
            }
            stack.pushPose();
            stack.translate(crab.x - camera.x, 31.015 - camera.y, z - camera.z);
            stack.mulPose(Axis.YP.rotationDegrees(crab.yaw));
            stack.scale(.074f, .074f, .074f);
            stack.translate(0, -2.72, 0);
            renderer.renderGeometry(stack, buffers, LevelRenderer.getLightColor(mc.level, BlockPos.containing(crab.x, 31, z)), rig.model, pose);
            stack.popPose();
        }
    }
}
