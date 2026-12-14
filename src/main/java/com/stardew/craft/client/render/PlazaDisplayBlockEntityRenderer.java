package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.block.decor.PlazaDisplayBlock;
import com.stardew.craft.blockentity.PlazaDisplayBlockEntity;
import com.stardew.craft.client.model.PlazaDisplayModels;
import com.stardew.craft.client.model.terrain.TerrainSeasonTextures;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;

import com.stardew.craft.port.PortVertex;
public final class PlazaDisplayBlockEntityRenderer implements LargeDecorBlockEntityRenderer<PlazaDisplayBlockEntity> {
    public PlazaDisplayBlockEntityRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public AABB getRenderBoundingBox(PlazaDisplayBlockEntity entity) { return entity.getRenderBoundingBox(); }
    @Override public void render(PlazaDisplayBlockEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        if (entity.getLevel() == null) return;
        pose.pushPose(); pose.translate(.5, 0, .5);
        int yaw = switch (entity.getBlockState().getValue(PlazaDisplayBlock.FACING)) {
            case EAST -> -90; case SOUTH -> -180; case WEST -> -270; default -> 0;
        };
        pose.mulPose(Axis.YP.rotationDegrees(yaw)); pose.translate(-.5, 0, -.5);
        // Leaf cards already have matching front/back UVs; retain alpha cutout and back-face culling.
        var consumer = buffer.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        for (var part : PlazaDisplayModels.parts(TerrainSeasonTextures.at(entity))) {
            pose.pushPose(); pose.translate(part.x() / 16, part.y() / 16, part.z() / 16);
            for (var quad : part.quads()) PortVertex.putBulkData(consumer, pose.last(), quad, 1, 1, 1, 1,
                    part.emissive() ? LightTexture.FULL_BRIGHT : light, overlay);
            pose.popPose();
        }
        pose.popPose();
    }
}
