package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.client.model.VaultSafeModels;
import com.stardew.craft.communitycenter.block.VaultSafeBlock;
import com.stardew.craft.communitycenter.block.VaultSafeBlockEntity;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;
import java.util.List;

import com.stardew.craft.port.PortVertex;
public final class VaultSafeRenderer implements LargeDecorBlockEntityRenderer<VaultSafeBlockEntity> {
    public VaultSafeRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public AABB getRenderBoundingBox(VaultSafeBlockEntity entity) { return entity.getRenderBoundingBox(); }
    /** The main cell is one corner deep inside the body; light the safe by the brightest cell just in front of it. */
    private static int frontLight(VaultSafeBlockEntity entity, int fallback) {
        var level = entity.getLevel(); var state = entity.getBlockState();
        if (level == null || state.getValue(VaultSafeBlock.LEGACY)) return fallback;
        var facing = state.getValue(VaultSafeBlock.FACING);
        int block = net.minecraft.client.renderer.LightTexture.block(fallback), sky = net.minecraft.client.renderer.LightTexture.sky(fallback);
        for (int x = 0; x < 4; x++) for (int y = 0; y < 3; y++) {
            var p = entity.getBlockPos().offset(VaultSafeBlock.rotateOffset(new net.minecraft.core.BlockPos(x, y, -1), facing));
            int packed = LevelRenderer.getLightColor(level, p);
            block = Math.max(block, net.minecraft.client.renderer.LightTexture.block(packed));
            sky = Math.max(sky, net.minecraft.client.renderer.LightTexture.sky(packed));
        }
        return net.minecraft.client.renderer.LightTexture.pack(block, sky);
    }
    @Override public void render(VaultSafeBlockEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        var state = entity.getBlockState();
        if (!(state.getBlock() instanceof VaultSafeBlock)) return;
        light = frontLight(entity, light);
        pose.pushPose(); pose.translate(.5, 0, .5);
        int yaw = switch (state.getValue(VaultSafeBlock.FACING)) { case EAST -> -90; case SOUTH -> -180; case WEST -> -270; default -> 0; };
        pose.mulPose(Axis.YP.rotationDegrees(yaw)); pose.translate(-.5, 0, -.5);
        for (String key : List.of(state.getValue(VaultSafeBlock.LEGACY) ? (state.is(com.stardew.craft.block.ModBlocks.BROKEN_SAFE_BOX.get()) ? "broken_safe_box" : "safe_box") : state.getValue(VaultSafeBlock.PHASE).getSerializedName())) {
            for (var part : VaultSafeModels.parts(key)) {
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
