package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.model.CommunityBoilerModels;
import com.stardew.craft.communitycenter.block.CommunityBoilerBlock;
import com.stardew.craft.communitycenter.block.CommunityBoilerBlockEntity;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;
import java.util.List;

import com.stardew.craft.port.PortVertex;
public final class CommunityBoilerRenderer implements LargeDecorBlockEntityRenderer<CommunityBoilerBlockEntity> {
    public CommunityBoilerRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public AABB getRenderBoundingBox(CommunityBoilerBlockEntity entity) { return entity.getRenderBoundingBox(); }
    @Override public void render(CommunityBoilerBlockEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        var state = entity.getBlockState();
        if (!(state.getBlock() instanceof CommunityBoilerBlock)) return;
        pose.pushPose(); pose.translate(.5, 0, .5);
        int yaw = switch (state.getValue(CommunityBoilerBlock.FACING)) { case EAST -> -90; case SOUTH -> -180; case WEST -> -270; default -> 0; };
        pose.mulPose(Axis.YP.rotationDegrees(yaw)); pose.translate(-.5, 0, -.5);
        for (String key : List.of(state.getValue(CommunityBoilerBlock.LEGACY) ? (state.is(com.stardew.craft.block.ModBlocks.BROKEN_BOILER.get()) ? "broken_boiler" : "boiler_decor") : state.getValue(CommunityBoilerBlock.PHASE).getSerializedName())) {
            for (var part : CommunityBoilerModels.parts(key)) {
                pose.pushPose(); pose.translate(part.x() / 16, part.y() / 16, part.z() / 16);
                for (var quad : part.quads()) {
                    var consumer = buffer.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
                    PortVertex.putBulkData(consumer, pose.last(), quad, 1, 1, 1, 1, light, overlay);
                }
                pose.popPose();
            }
        }
        pose.popPose();
    }
}
