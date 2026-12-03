package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.model.JojaSignModels;
import com.stardew.craft.block.decor.JojaJoinSignBlock;
import com.stardew.craft.block.decor.JojaWallSignBlock;
import com.stardew.craft.blockentity.JojaSignBlockEntity;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;
import java.util.List;

import com.stardew.craft.port.PortVertex;
public final class JojaSignRenderer implements LargeDecorBlockEntityRenderer<JojaSignBlockEntity> {
    public JojaSignRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public AABB getRenderBoundingBox(JojaSignBlockEntity entity) { return entity.getRenderBoundingBox(); }
    @Override public void render(JojaSignBlockEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        var state = entity.getBlockState();
        if (!(state.getBlock() instanceof JojaJoinSignBlock)&&!(state.getBlock() instanceof JojaWallSignBlock)) return;
        pose.pushPose(); pose.translate(.5, 0, .5);
        int yaw = switch (state.getValue(JojaJoinSignBlock.FACING)) { case EAST -> -90; case SOUTH -> -180; case WEST -> -270; default -> 0; };
        pose.mulPose(Axis.YP.rotationDegrees(yaw)); pose.translate(-.5, 0, -.5);
        for (String key : List.of(state.getBlock() instanceof JojaWallSignBlock?state.getValue(JojaWallSignBlock.STYLE).getSerializedName():"join")) {
            for (var part : JojaSignModels.parts(key)) {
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
