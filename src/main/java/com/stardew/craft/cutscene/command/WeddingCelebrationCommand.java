package com.stardew.craft.cutscene.command;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.stardew.craft.cutscene.runtime.EventPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.stardew.craft.port.PortVertex;
/** Guests throw the original white wedding confetti into the aisle. */
@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class WeddingCelebrationCommand implements EventCommand {
    private static final RenderType PAPER = RenderType.entityCutoutNoCull(
            new ResourceLocation("stardewcraft", "textures/event/wedding_confetti.png"));
    private static final List<String> THROWERS = List.of("evelyn", "caroline", "robin", "pierre", "pam", "emily");
    private record Piece(Vec3 hand, Vec3 drift, int delay, float lift, float phase, float spin, float size) {}
    private static WeddingCelebrationCommand active;
    private final List<Piece> pieces = new ArrayList<>(150);
    private int elapsed;

    @Override public void start(EventPlayer story) {
        var couple = story.getActor("spouse");
        if (couple == null) return;
        var wedding = story.wedding();
        // Every viewer sees the same throws even when the two render frame rates differ.
        var random = wedding == null ? new Random() : new Random(java.util.Objects.hash(
                wedding.farmer().profile().getId(), wedding.spouse(), wedding.season(), wedding.day()));
        pieces.clear();
        for (String name : THROWERS) {
            var guest = story.getActor(name);
            if (guest == null) continue;
            var inward = couple.position().subtract(guest.position()).multiply(1, 0, 1).normalize();
            var hand = guest.position().add(inward.scale(.31)).add(0, 1.35, 0);
            int delay = random.nextInt(8);
            for (int n = 0; n < 25; n++) {
                var drift = inward.scale(1 + random.nextDouble() * 1.7)
                        .add(random.nextGaussian() * .48, 0, random.nextGaussian() * .56);
                pieces.add(new Piece(hand, drift, delay + random.nextInt(9), .18f + random.nextFloat() * .12f,
                        random.nextFloat() * 360, 4 + random.nextFloat() * 6, .14f + random.nextFloat() * .075f));
            }
        }
        elapsed = 0;
        active = this;
    }

    @Override public void tick(EventPlayer story) {
        if (++elapsed >= 80) clear();
    }

    @Override public boolean isComplete() { return elapsed >= 80; }
    public static void clear() { active = null; }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (active == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        var buffers = mc.renderBuffers().bufferSource();
        var out = buffers.getBuffer(PAPER);
        var pose = event.getPoseStack();
        var eye = event.getCamera().getPosition();
        float time = active.elapsed + event.getPartialTick();
        for (var piece : active.pieces) {
            float age = time - piece.delay;
            if (age < 0) continue;
            // The initial throw decelerates; after the apex the paper flutters down at terminal speed.
            double rise = (piece.lift + .072) * 14 * (1 - Math.exp(-age / 14)) - .072 * age;
            if (rise < -1.33) continue;
            double progress = 1 - Math.exp(-age / 18);
            double phase = Math.toRadians(piece.phase) + age * .16;
            var pos = piece.hand.add(piece.drift.scale(progress))
                    .add(Math.sin(phase) * .18 * progress, rise, Math.cos(phase) * .12 * progress);
            pose.pushPose();
            pose.translate(pos.x - eye.x, pos.y - eye.y, pos.z - eye.z);
            pose.mulPose(Axis.YP.rotationDegrees(piece.phase + age * piece.spin));
            pose.mulPose(Axis.XP.rotationDegrees(28 + (float)Math.sin(phase) * 62));
            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(pos));
            float u = ((int)(age / 2 + piece.phase) % 7) / 7f;
            float size = piece.size;
            vertex(out, pose.last(), -size, -size, u, 1, light);
            vertex(out, pose.last(), size, -size, u + 1 / 7f, 1, light);
            vertex(out, pose.last(), size, size, u + 1 / 7f, 0, light);
            vertex(out, pose.last(), -size, size, u, 0, light);
            pose.popPose();
        }
        buffers.endBatch(PAPER);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float u, float v, int light) {
        PortVertex.of(out).addVertex(pose, x, y, 0).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, 0, 0, 1).endVertex();
    }
}
