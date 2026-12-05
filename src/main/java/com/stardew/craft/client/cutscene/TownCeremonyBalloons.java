package com.stardew.craft.client.cutscene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.cutscene.command.EventCommand;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public record TownCeremonyBalloons(boolean joja) implements EventCommand {
    public static final List<String> COLORS = List.of("blue", "red", "gold", "green", "violet", "rose");
    private static final List<Block> RUBBER_COLORS = List.of(Blocks.LIGHT_BLUE_WOOL, Blocks.RED_WOOL,
            Blocks.YELLOW_WOOL, Blocks.GREEN_WOOL, Blocks.PURPLE_WOOL, Blocks.PINK_WOOL);
    private static final ModelResourceLocation CORD = model("cord");
    private static final List<ModelResourceLocation> HEADS = COLORS.stream().map(color -> model("balloon_" + color)).toList();
    private static final List<Balloon> balloons = new ArrayList<>();
    private static final Vec3 LAWN = new Vec3(54.5, 66, -45.5);
    private static long session;
    private static int startTick;
    private static boolean ownsCursor;
    private static float projectionX = 1, projectionY = 1;

    private record Balloon(Vec3 anchor, int release, int color, float scale, float phase, boolean tethered) {
        Vec3 knot(float time) {
            double sway = Math.sin(time * .053 + phase);
            double crosswind = Math.sin(time * .037 + phase * 1.6);
            if (tethered) return anchor.add(.13 * sway, 1.3 * scale - .018 * sway * sway, .08 * crosswind);
            double age = time - release;
            return anchor.add(.012 * age + .12 * sway, 1.28 + .025 * age + .00012 * age * age,
                    -.006 * age + .09 * crosswind);
        }
        boolean visible(float time) { return tethered || (time >= release && time <= release + 265); }
    }

    private static ModelResourceLocation model(String name) {
        return new ModelResourceLocation(new ResourceLocation(
                "stardewcraft", "event/community_ceremony/" + name), "standalone");
    }
    @Override public void start(EventPlayer player) {
        balloons.clear();
        startTick = player.presentationTick();
        session = player.sessionId();
        var random = new Random(session);
        if (joja) {
            for (double x : new double[]{49.2, 50.3, 58.7, 60.0})
                balloons.add(new Balloon(new Vec3(x, 66, -46.5), 0, 0, .72f, random.nextFloat() * 6, true));
        }
        for (int i = 0; i < (joja ? 16 : 32); i++) {
            // Families release from the two sides of the path; keep the central aisle open.
            double x = (i % 2 == 0 ? -1 : 1) * (2.8 + random.nextDouble() * 3.8);
            var foot = LAWN.add(x, 0, random.nextDouble() * 3.5);
            balloons.add(new Balloon(foot, 4 + i * (joja ? 11 : 5), joja ? 0 : i % COLORS.size(),
                    .53f + random.nextFloat() * .16f, random.nextFloat() * 6, false));
        }
    }
    @Override public void tick(EventPlayer player) {}
    @Override public boolean isComplete() { return true; }

    private static boolean inTown(EventPlayer story, Vec3 camera) {
        return session != 0 && story.isRunning() && story.sessionId() == session && camera.distanceToSqr(LAWN) < 64 * 64;
    }

    @SubscribeEvent public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var story = EventPlayer.get();
        Vec3 camera = event.getCamera().getPosition();
        if (!inTown(story, camera)) return;
        var mc = Minecraft.getInstance();
        projectionX = event.getProjectionMatrix().m00();
        projectionY = event.getProjectionMatrix().m11();
        var stack = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        float time = story.presentationTick() - startTick + event.getPartialTick();
        stack.pushPose();
        stack.translate(-camera.x, -camera.y, -camera.z);
        for (Balloon b : balloons) {
            if (!b.visible(time)) continue;
            var knot = b.knot(time);
            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(knot));
            stack.pushPose();
            stack.translate(knot.x, knot.y, knot.z);
            stack.mulPose(Axis.ZP.rotationDegrees((float)(4 * Math.sin(time * .045 + b.phase))));
            stack.mulPose(Axis.YP.rotationDegrees(b.phase * 40));
            stack.scale(b.scale, b.scale, b.scale);
            stack.translate(-8.5 / 16, 0, -8.5 / 16);
            renderModel(HEADS.get(b.color), stack, buffers, light);
            stack.popPose();
            var tail = b.tethered ? b.anchor : knot.add(-.16 + .10 * Math.sin(time * .060 + b.phase),
                    -1.13 * b.scale, .07 * Math.cos(time * .08 + b.phase));
            var bend = knot.lerp(tail, .52).add(b.tethered ? .025 : -.07, 0, .035 * Math.sin(time * .05 + b.phase));
            cord(stack, buffers, light, tail, bend, b.scale);
            cord(stack, buffers, light, bend, knot, b.scale);
        }
        stack.popPose();
        buffers.endBatch(Sheets.cutoutBlockSheet());
    }

    private static void cord(PoseStack stack, MultiBufferSource buffers, int light, Vec3 a, Vec3 b, float scale) {
        var delta = b.subtract(a);
        stack.pushPose();
        stack.translate(a.x, a.y, a.z);
        var direction = delta.normalize();
        stack.mulPose(new Quaternionf().rotationTo(0, 1, 0, (float)direction.x,
                (float)direction.y, (float)direction.z));
        stack.scale(scale * .62f, (float)delta.length() * 16 / 15, scale * .62f);
        stack.translate(-8.5 / 16, 0, -8.5 / 16);
        renderModel(CORD, stack, buffers, light);
        stack.popPose();
    }

    private static void renderModel(ModelResourceLocation model, PoseStack stack, MultiBufferSource buffers, int light) {
        var mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(stack.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                null, mc.getModelManager().getModel(model), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
    }

    /** Closing dialogue and clicking empty sky must leave the ceremony pointer in place. */
    public static boolean usesFreeCursor() {
        if (session == 0) return false;
        var mc = Minecraft.getInstance();
        return mc.player != null && mc.level != null
                && inTown(EventPlayer.get(), mc.gameRenderer.getMainCamera().getPosition());
    }

    @SubscribeEvent public static void cursor(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (usesFreeCursor()) {
            ownsCursor = true;
            if (mc.screen == null && mc.isWindowActive() && mc.mouseHandler.isMouseGrabbed())
                mc.mouseHandler.releaseMouse();
        } else if (ownsCursor) {
            ownsCursor = false;
            if (mc.player != null && mc.screen == null && mc.isWindowActive()) mc.mouseHandler.grabMouse();
        }
    }

    @SubscribeEvent public static void click(InputEvent.MouseButton.Pre event) {
        var mc = Minecraft.getInstance();
        if (mc.screen != null || mc.getOverlay() != null || !mc.isWindowActive()
                || event.getAction() != GLFW.GLFW_PRESS || !usesFreeCursor()) return;
        event.setCanceled(true);
        if (event.getButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT) return;
        var camera = mc.gameRenderer.getMainCamera();
        var eye = camera.getPosition();
        var player = EventPlayer.get();
        var window = mc.getWindow();
        double x = 2 * mc.mouseHandler.xpos() / window.getScreenWidth() - 1;
        double y = 1 - 2 * mc.mouseHandler.ypos() / window.getScreenHeight();
        Vec3 ray = new Vec3(camera.getLookVector())
                .subtract(new Vec3(camera.getLeftVector()).scale(x / projectionX))
                .add(new Vec3(camera.getUpVector()).scale(y / projectionY));
        var target = eye.add(ray.normalize().scale(48));
        var stop = mc.level.clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, mc.player)).getLocation();
        float age = player.presentationTick() - startTick;
        Balloon nearest = null;
        double distance = eye.distanceToSqr(stop);
        for (var b : balloons) {
            if (b.tethered || !b.visible(age)) continue;
            var knot = b.knot(age);
            var hit = AABB.ofSize(knot.add(0, .57 * b.scale, 0), .70 * b.scale, b.scale, .70 * b.scale).clip(eye, stop);
            if (hit.isPresent() && eye.distanceToSqr(hit.get()) < distance) {
                nearest = b;
                distance = eye.distanceToSqr(hit.get());
            }
        }
        if (nearest != null) {
            var b = nearest;
            balloons.remove(b);
            var knot = b.knot(age);
            var bits = new BlockParticleOption(ParticleTypes.BLOCK, RUBBER_COLORS.get(b.color).defaultBlockState());
            for (int i = 0; i < 3; i++)
                mc.level.addParticle(bits, knot.x, knot.y + .4, knot.z, (i-1)*.06, .13, (1-i)*.04);
            mc.level.playLocalSound(knot.x, knot.y, knot.z, ModSounds.COIN.get(), SoundSource.NEUTRAL, .8f, 1, false);
        }
    }
}
