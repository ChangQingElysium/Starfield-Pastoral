package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.gingerisland.IslandHopperBlock;
import com.stardew.craft.blockentity.IslandHopperBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.client.model.data.ModelData;

/** The closed machine is baked. While the lid moves, rotate it about the authored rear hinge. */
public final class IslandHopperRenderer implements BlockEntityRenderer<IslandHopperBlockEntity> , com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension<IslandHopperBlockEntity> {
    private static final ModelResourceLocation LID = new ModelResourceLocation(
            new ResourceLocation(StardewCraft.MODID, "block/ginger_island/hopper_lid"), "standalone");

    public IslandHopperRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public AABB getRenderBoundingBox(IslandHopperBlockEntity hopper) {
        return new AABB(hopper.getBlockPos()).expandTowards(0, 1, 0).inflate(1, 0, 1);
    }

    @Override
    public void render(IslandHopperBlockEntity hopper, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int light, int overlay) {
        if (hopper.getLevel() == null) return;
        if (!hopper.getBlockState().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN)) return;
        pose.pushPose();
        pose.translate(.5, 0, .5);
        int yaw = switch (hopper.getBlockState().getValue(IslandHopperBlock.FACING)) {
            case EAST -> -90;
            case SOUTH -> -180;
            case WEST -> -270;
            default -> 0;
        };
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(-.5, 0, -.5);
        pose.translate(.5, 26.0 / 16, 1);
        pose.mulPose(Axis.XP.rotationDegrees(hopper.lidAngle(partialTick)));
        pose.translate(-.5, -26.0 / 16, -1);
        var minecraft = Minecraft.getInstance();
        minecraft.getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffer.getBuffer(Sheets.cutoutBlockSheet()), hopper.getBlockState(),
                minecraft.getModelManager().getModel(LID), 1, 1, 1, light, overlay,
                ModelData.EMPTY, RenderType.cutout());
        pose.popPose();
    }
}
