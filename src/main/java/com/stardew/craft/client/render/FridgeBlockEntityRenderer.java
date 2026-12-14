package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.block.utility.FridgeBlock;
import com.stardew.craft.blockentity.FridgeBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;

/** Only the lower door moves; the cabinet is a normal baked block model. */
public final class FridgeBlockEntityRenderer implements BlockEntityRenderer<FridgeBlockEntity>, com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension<FridgeBlockEntity> {
    private static final ModelResourceLocation DOOR = new ModelResourceLocation(
            new ResourceLocation(StardewCraft.MODID, "block/utility/fridge_door"), "standalone");

    public FridgeBlockEntityRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public AABB getRenderBoundingBox(FridgeBlockEntity fridge) {
        return new AABB(fridge.getBlockPos()).expandTowards(0, 1, 0).inflate(1, 0, 1);
    }

    @Override
    public void render(FridgeBlockEntity fridge, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int light, int overlay) {
        if (fridge.getLevel() == null) return;
        BlockState state = fridge.getBlockState();
        int tint = Minecraft.getInstance().getBlockColors().getColor(state, fridge.getLevel(), fridge.getBlockPos(), 1);
        renderDoor(state, tint, fridge.getDoorOpenness(partialTick), pose, buffer, light, overlay);
    }

    public static void renderDoor(BlockState state, int color, float openness, PoseStack pose,
                                  MultiBufferSource buffer, int light, int overlay) {
        pose.pushPose();
        pose.translate(.5, 0, .5);
        int yaw = switch (state.getValue(FridgeBlock.FACING)) {
            case EAST -> -90;
            case SOUTH -> -180;
            case WEST -> -270;
            default -> 0;
        };
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(-.5, 0, -.5);
        // Authoring model is already open 90 degrees. Rotate back around its actual hinge to close it.
        pose.translate(15.0 / 16, 0, 2.0 / 16);
        pose.mulPose(Axis.YP.rotationDegrees(90 * (1 - openness)));
        pose.translate(-15.0 / 16, 0, -2.0 / 16);
        var minecraft = Minecraft.getInstance();
        float red = (color >> 16 & 255) / 255f;
        float green = (color >> 8 & 255) / 255f;
        float blue = (color & 255) / 255f;
        minecraft.getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffer.getBuffer(Sheets.cutoutBlockSheet()), state,
                minecraft.getModelManager().getModel(DOOR), red, green, blue, light, overlay,
                ModelData.EMPTY, RenderType.cutout());
        pose.popPose();
    }
}
