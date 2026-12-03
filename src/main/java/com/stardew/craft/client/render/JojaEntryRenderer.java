package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.model.JojaEntryModels;
import com.stardew.craft.block.decor.JojaEntryBlock;
import com.stardew.craft.blockentity.JojaEntryBlockEntity;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;
import java.util.List;

import com.stardew.craft.port.PortVertex;
public final class JojaEntryRenderer implements LargeDecorBlockEntityRenderer<JojaEntryBlockEntity> {
    public JojaEntryRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public AABB getRenderBoundingBox(JojaEntryBlockEntity entity) { return entity.getRenderBoundingBox(); }
    @Override public void render(JojaEntryBlockEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        var state = entity.getBlockState();
        if (!(state.getBlock() instanceof JojaEntryBlock)) return;
        pose.pushPose(); pose.translate(.5, 0, .5);
        int yaw = switch (state.getValue(JojaEntryBlock.FACING)) { case EAST -> -90; case SOUTH -> -180; case WEST -> -270; default -> 0; };
        pose.mulPose(Axis.YP.rotationDegrees(yaw)); pose.translate(-.5, 0, -.5);
        int season=com.stardew.craft.client.model.terrain.TerrainSeasonTextures.at(entity);
        String name=season==2?"fall":season==3?"winter":"spring";
        String condition=state.getValue(JojaEntryBlock.OPEN)?"open":"closed";
        for (String layer : List.of("frame","glass")) {
            String key=name+"_"+condition+"_"+layer;
            for (var part : JojaEntryModels.parts(key)) {
                pose.pushPose(); pose.translate(part.x() / 16, part.y() / 16, part.z() / 16);
                for (var quad : part.quads()) {
                    var consumer = buffer.getBuffer(layer.equals("glass")?RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS):RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
                    PortVertex.putBulkData(consumer, pose.last(), quad, 1, 1, 1, 1, light, overlay);
                }
                pose.popPose();
            }
        }
        pose.popPose();
    }
}
