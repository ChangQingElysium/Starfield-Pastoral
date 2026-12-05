package com.stardew.craft.client;

import com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.decor.ButterflyHutchBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.stardew.craft.port.PortVertex;
/** Ambient critters only. Position and world time give visitors the same flight without spawning mobs. */
public final class ButterflyHutchRenderer implements BlockEntityRenderer<ButterflyHutchBlock.Flight>, IBlockEntityRendererExtension<ButterflyHutchBlock.Flight> {
    private static final ResourceLocation SHEET = new ResourceLocation(
            StardewCraft.MODID, "textures/entity/mastery/critters.png");
    private static final int[] SPECIES = {128, 132, 136, 148, 152, 156};
    private static final int[] FLAP = {0, 1, 2, 3, 2, 1, 0, 0};

    @Override public AABB getRenderBoundingBox(ButterflyHutchBlock.Flight flight) {
        return new AABB(flight.getBlockPos()).inflate(5);
    }

    @Override public void render(ButterflyHutchBlock.Flight flight, float partial, PoseStack pose,
                                 MultiBufferSource buffers, int light, int overlay) {
        var level = flight.getLevel();
        if (level == null) return;
        BlockPos pos = flight.getBlockPos();
        var across = flight.getBlockState().getValue(ButterflyHutchBlock.FACING).getClockWise();
        Vec3 origin = Vec3.atBottomCenterOf(pos).add(across.getStepX() * .5, 2.02, across.getStepZ() * .5);
        long day = level.getDayTime() / 24000;
        long seed = net.minecraft.util.Mth.getSeed(pos) ^ (day * 0x9e3779b97f4a7c15L);
        // Original hutch rolls another butterfly on each successful coin flip.
        int count = 1 + Math.min(7, Long.numberOfTrailingZeros(seed >>> 12));
        double ticks = level.getGameTime() + partial;
        var vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(SHEET));
        for (int i = 0; i < count; i++) {
            double phase = (seed & 1023) + i * 2.4;
            double t = ticks * (.018 + .002 * i) + phase;
            double radius = 1.65 + 1.05 * Math.sin(t * .61 + phase);
            Vec3 target = origin.add(radius * Math.cos(t), .18 + .54 * Math.sin(1.7 * t)
                    + .08 * Math.sin(7 * t), radius * Math.sin(t));
            var hit = level.clip(new ClipContext(origin, target, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, null));
            double distance = origin.distanceTo(hit.getLocation());
            Vec3 point = origin.add(target.subtract(origin).normalize().scale(Math.max(0, distance - .19)));
            int frame = SPECIES[Math.floorMod((int)(seed >>> 24) + i, SPECIES.length)]
                    + FLAP[((int)(ticks / 2) + i) & 7];
            float u = (frame % 20) / 20f, v = (frame / 20) / 40f;
            pose.pushPose();
            pose.translate(point.x - pos.getX(), point.y - pos.getY(), point.z - pos.getZ());
            pose.mulPose(PortCamera.cameraOrientation(Minecraft.getInstance().getEntityRenderDispatcher()));
            vertex(vertices, pose, -.32f, -.32f, u, v + .025f, light, overlay);
            vertex(vertices, pose, .32f, -.32f, u + .05f, v + .025f, light, overlay);
            vertex(vertices, pose, .32f, .32f, u + .05f, v, light, overlay);
            vertex(vertices, pose, -.32f, .32f, u, v, light, overlay);
            pose.popPose();
        }
    }

    private static void vertex(VertexConsumer out, PoseStack pose, float x, float y, float u, float v,
                               int light, int overlay) {
        PortVertex.of(out).addVertex(pose.last().pose(), x, y, 0).setColor(-1).setUv(u, v)
                .setOverlay(overlay).setLight(light).setNormal(pose.last(), 0, 0, 1).endVertex();
    }
}
