package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.block.decor.BooksellerDecorBlock;
import com.stardew.craft.blockentity.BooksellerDecorBlockEntity;
import com.stardew.craft.client.model.BooksellerDecorModels;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

import com.stardew.craft.port.PortVertex;
public final class BooksellerDecorBlockEntityRenderer implements LargeDecorBlockEntityRenderer<BooksellerDecorBlockEntity> {
    public BooksellerDecorBlockEntityRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public AABB getRenderBoundingBox(BooksellerDecorBlockEntity entity) { return entity.getRenderBoundingBox(); }
    @Override public void render(BooksellerDecorBlockEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        if (entity.getLevel() == null) return;
        var state = entity.getBlockState();
        pose.pushPose(); pose.translate(.5, 0, .5);
        int yaw = switch (state.getValue(BooksellerDecorBlock.FACING)) {
            case EAST -> -90; case SOUTH -> -180; case WEST -> -270; default -> 0;
        };
        pose.mulPose(Axis.YP.rotationDegrees(yaw)); pose.translate(-.5, 0, -.5);
        drawParts(((BooksellerDecorBlock) state.getBlock()).assetId(), pose, buffer, light, overlay);
        pose.popPose();
    }

    public static void drawParts(String asset, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        drawParts(asset, pose, buffer, light, overlay, 0);
    }

    public static void drawParts(String asset, PoseStack pose, MultiBufferSource buffer, int light, int overlay, float gateAngle) {
        // Back-face culling is necessary for both the inverted hulls and double-sided cloth panels.
        var consumer = buffer.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        for (var part : BooksellerDecorModels.parts(asset)) {
            pose.pushPose();
            if (part.gate() && gateAngle != 0) {
                // Pivot of the entire door in the master, before each part's local offset.
                pose.translate(18 / 16d, 0, 26 / 16d);
                pose.mulPose(Axis.YP.rotationDegrees(gateAngle));
                pose.translate(-18 / 16d, 0, -26 / 16d);
            }
            pose.translate(part.x() / 16, part.y() / 16, part.z() / 16);
            for (var quad : part.quads()) PortVertex.putBulkData(consumer, pose.last(), quad, 1, 1, 1, 1,
                    part.emissive() ? LightTexture.FULL_BRIGHT : light, overlay);
            pose.popPose();
        }
    }
}
