package com.stardew.craft.client;

import com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension;

import com.stardew.craft.port.PortCamera;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.blockentity.BirdHouseVisitor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

import com.stardew.craft.port.PortVertex;
/** Perched birds use 32-pixel frames in the project's existing critter sheet. */
public final class BirdHouseRenderer implements BlockEntityRenderer<BirdHouseVisitor>, IBlockEntityRendererExtension<BirdHouseVisitor> {
    private static final ResourceLocation SHEET = new ResourceLocation(StardewCraft.MODID, "textures/entity/mastery/critters.png");
    private static final int[] FLAP = {6, 7, 8, 7};
    private static final int[] REST = {0, 0, 0, 2, 3, 4, 1, 0, 5, 5, 0, 0};

    @Override public AABB getRenderBoundingBox(BirdHouseVisitor visitor) {
        return new AABB(visitor.getBlockPos()).inflate(7);
    }

    @Override public void render(BirdHouseVisitor visitor, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        var level = visitor.getLevel();
        if (level == null || visitor.frame() == 0) return;
        long ticks = level.getGameTime();
        float age = visitor.takeoff() < 0 ? 0 : ticks - visitor.takeoff() + partial;
        if (age >= BirdHouseVisitor.FLIGHT_TICKS) return;
        int index = visitor.frame() + (age > 0 ? FLAP[((int)age / 2) % FLAP.length]
                : REST[Math.floorMod((ticks + visitor.getBlockPos().getX()) / 6, REST.length)]);
        float u = (index % 10) / 10f, v = (index / 10) / 20f;
        float left = visitor.flightDirection() > 0 ? u+.1f : u;
        float right = visitor.flightDirection() > 0 ? u : u+.1f;
        pose.pushPose();
        pose.translate(.5 + visitor.flightDirection() * age * .14, 42/16.0 + age*.065, .5);
        pose.mulPose(PortCamera.cameraOrientation(Minecraft.getInstance().getEntityRenderDispatcher()));
        int skyLight = LevelRenderer.getLightColor(level, visitor.getBlockPos().above(3));
        var out = buffers.getBuffer(RenderType.entityCutoutNoCull(SHEET));
        vertex(out,pose,-.56f,-.035f,left,v+.05f,skyLight,overlay);
        vertex(out,pose,.56f,-.035f,right,v+.05f,skyLight,overlay);
        vertex(out,pose,.56f,1.085f,right,v,skyLight,overlay);
        vertex(out,pose,-.56f,1.085f,left,v,skyLight,overlay);
        pose.popPose();
    }

    private static void vertex(VertexConsumer out, PoseStack pose, float x, float y, float u, float v, int light, int overlay) {
        PortVertex.of(out).addVertex(pose.last().pose(),x,y,0).setColor(-1).setUv(u,v).setOverlay(overlay).setLight(light)
                .setNormal(pose.last(),0,0,1).endVertex();
    }
}
