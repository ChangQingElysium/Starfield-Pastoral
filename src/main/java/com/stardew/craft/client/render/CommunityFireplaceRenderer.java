package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.model.CommunityFireplaceModels;
import com.stardew.craft.communitycenter.block.CommunityFireplaceBlock;
import com.stardew.craft.communitycenter.block.CommunityFireplaceBlockEntity;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;
import java.util.List;

import com.stardew.craft.port.PortVertex;
public final class CommunityFireplaceRenderer implements LargeDecorBlockEntityRenderer<CommunityFireplaceBlockEntity> {
    public CommunityFireplaceRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public AABB getRenderBoundingBox(CommunityFireplaceBlockEntity entity) { return entity.getRenderBoundingBox(); }
    @Override public void render(CommunityFireplaceBlockEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        var state = entity.getBlockState();
        if (!(state.getBlock() instanceof CommunityFireplaceBlock)) return;
        var consumer = buffer.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        pose.pushPose(); pose.translate(.5, 0, .5);
        int yaw = switch (state.getValue(CommunityFireplaceBlock.FACING)) { case EAST -> -90; case SOUTH -> -180; case WEST -> -270; default -> 0; };
        pose.mulPose(Axis.YP.rotationDegrees(yaw)); pose.translate(-.5, 0, -.5);
        for (String key : List.of(state.getValue(CommunityFireplaceBlock.LIT) ? "lit" : "unlit", "stars" + entity.getNumberOfStars())) {
            for (var part : CommunityFireplaceModels.parts(key)) {
                pose.pushPose(); pose.translate(part.x() / 16, part.y() / 16, part.z() / 16);
                for (var quad : part.quads()) {
                    boolean flame = quad.getSprite().contents().name().getPath().endsWith("/cc_fireplace_flame");
                    PortVertex.putBulkData(consumer, pose.last(), quad, 1, 1, 1, 1, flame ? LightTexture.FULL_BRIGHT : light, overlay);
                }
                pose.popPose();
            }
        }
        pose.popPose();
    }
}
