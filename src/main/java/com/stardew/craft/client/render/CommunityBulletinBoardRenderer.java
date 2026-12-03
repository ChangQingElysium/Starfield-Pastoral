package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.model.CommunityBulletinBoardModels;
import com.stardew.craft.communitycenter.block.CommunityBulletinBoardBlock;
import com.stardew.craft.communitycenter.block.CommunityBulletinBoardBlockEntity;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;
import java.util.List;

import com.stardew.craft.port.PortVertex;
public final class CommunityBulletinBoardRenderer implements LargeDecorBlockEntityRenderer<CommunityBulletinBoardBlockEntity> {
    public CommunityBulletinBoardRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public AABB getRenderBoundingBox(CommunityBulletinBoardBlockEntity entity) { return entity.getRenderBoundingBox(); }
    @Override public void render(CommunityBulletinBoardBlockEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        var state = entity.getBlockState();
        if (!(state.getBlock() instanceof CommunityBulletinBoardBlock)) return;
        pose.pushPose(); pose.translate(.5, 0, .5);
        int yaw = switch (state.getValue(CommunityBulletinBoardBlock.FACING)) { case EAST -> -90; case SOUTH -> -180; case WEST -> -270; default -> 0; };
        pose.mulPose(Axis.YP.rotationDegrees(yaw)); pose.translate(-.5, 0, -.5);
        for (String key : List.of(state.getValue(CommunityBulletinBoardBlock.PHASE).getSerializedName())) {
            for (var part : CommunityBulletinBoardModels.parts(key)) {
                pose.pushPose(); pose.translate(part.x() / 16, part.y() / 16, part.z() / 16);
                for (var quad : part.quads()) {
                    boolean marker = quad.getSprite().contents().name().getPath().endsWith("/cc_bulletin_note_animated");
                    var consumer = buffer.getBuffer(marker ? RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS)
                            : RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
                    PortVertex.putBulkData(consumer, pose.last(), quad, 1, 1, 1, 1, light, overlay);
                }
                pose.popPose();
            }
        }
        pose.popPose();
    }
}
