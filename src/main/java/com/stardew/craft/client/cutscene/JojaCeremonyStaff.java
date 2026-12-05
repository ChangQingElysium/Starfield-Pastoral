package com.stardew.craft.client.cutscene;

import com.mojang.math.Axis;
import com.stardew.craft.client.npcnative.NativeNpcAssets;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.npcnative.NativeNpcPoseRenderer;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public record JojaCeremonyStaff(boolean presenting) implements EventCommand {
    private static final NativeNpcPoseRenderer RENDERER = new NativeNpcPoseRenderer();
    private static final NativeNpcModel[] UNIFORMS = new NativeNpcModel[6];
    private static final double[] POSITIONS = {50.9, 52.05, 53.18, 55.82, 56.95, 58.1};
    private static final float[] HEIGHTS = {1.01f, .96f, 1.02f, .99f, .965f, 1.03f};
    private static NativeNpcPose pose;
    private static long session;
    private static int attention, applause;

    public void start(EventPlayer player) {
        if (presenting) applause = player.presentationTick();
        else {
            session = player.sessionId();
            attention = player.presentationTick();
            applause = -1;
        }
    }
    public void tick(EventPlayer player) {}
    public boolean isComplete() { return true; }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var scene = EventPlayer.get();
        var camera = event.getCamera().getPosition();
        if (!scene.isRunning() || scene.sessionId() != session || camera.distanceToSqr(54.5,66,-46.5) > 4096) return;
        var base = NativeNpcAssets.model("joja_ceremony_staff");
        if (base == null) return;
        if (base != UNIFORMS[0]) {
            UNIFORMS[0] = base;
            pose = new NativeNpcPose(base);
            for (int i = 1; i < UNIFORMS.length; i++)
                UNIFORMS[i] = new NativeNpcModel(base.version(), "stardewcraft:textures/event/community_ceremony/staff_" + i + ".png",
                        base.bones(), base.quads(), base.clips(), base.profile());
        }
        var stack = event.getPoseStack();
        var mc = Minecraft.getInstance();
        var buffers = mc.renderBuffers().bufferSource();
        double tick = scene.presentationTick() + event.getPartialTick();
        for (int i = 0; i < POSITIONS.length; i++) {
            var x = POSITIONS[i];
            double direction = i < 3 ? -1 : 1;
            double settle = 1 - com.stardew.craft.port.PortJava.clamp((tick - attention - 5*i) / 19, 0, 1);
            pose.reset();
            pose.setOpacity("short_beard", i == 3 ? 1 : 0);
            pose.setOpacity("tied_hair", i == 2 || i == 4 ? 1 : 0);
            pose.setOpacity("counter_apron", i == 2 || i == 4 ? 1 : 0);
            pose.addRotation("body", 4*settle, 4*direction*settle, Math.sin(tick*.044 + i)*.9);
            pose.addRotation("head", 2*Math.sin(tick*.053+i), direction*(14+8*settle), 0);
            if (applause >= 0) {
                double age = Math.max(0, tick - applause - (i*7)%13);
                clap(pose, age, i);
            }
            stack.pushPose();
            stack.translate(x-camera.x,66-camera.y,-46.65-camera.z);
            stack.mulPose(Axis.YP.rotationDegrees((float)(180-direction*9)));
            float scale = HEIGHTS[i]/16;
            stack.scale(scale,scale,scale);
            RENDERER.renderGeometry(stack,buffers,LevelRenderer.getLightColor(mc.level,BlockPos.containing(x,67,-46.65)),UNIFORMS[i],pose);
            stack.popPose();
        }
    }

    static void clap(NativeNpcPose pose, double age, int employee) {
        double lift = com.stardew.craft.port.PortJava.clamp(age / 10, 0, 1);
        double close = (1-Math.cos(age*(.52 + .015 * employee)))*.5;
        // Positive pitch lifts the arms towards the model's -Z front.
        // Turn the palms inward as the elbows close so their inner faces meet.
        for (int side : new int[]{1, -1}) {
            String arm = side > 0 ? "left" : "right";
            pose.addRotation("arm_" + arm, 49 * lift, side * (-6 + 35.70 * close) * lift, 0);
            pose.addRotation("forearm_" + arm, 54 * lift, side * 25 * close * lift, 0);
            pose.addRotation("palm_" + arm, -8.66 * close * lift,
                    -side * 8.74 * close * lift, side * 49.60 * close * lift);
        }
    }
}
