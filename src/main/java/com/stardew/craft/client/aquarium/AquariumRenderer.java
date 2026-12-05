package com.stardew.craft.client.aquarium;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.aquarium.AquariumMotion;
import com.stardew.craft.aquarium.AquariumRules;
import com.stardew.craft.block.decor.MapDecorStaticBlock;
import com.stardew.craft.block.decor.LargeFishTankBlock;
import com.stardew.craft.blockentity.AquariumBlockEntity;
import com.stardew.craft.client.fishpond.ClientFishPondFishRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;

@net.minecraftforge.api.distmarker.OnlyIn(net.minecraftforge.api.distmarker.Dist.CLIENT)
public final class AquariumRenderer implements BlockEntityRenderer<AquariumBlockEntity>, com.stardew.craft.port.net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension<AquariumBlockEntity> {
    private final AquariumSpecialCreatures special;
    public AquariumRenderer(BlockEntityRendererProvider.Context context) { special = new AquariumSpecialCreatures(context); }
    @Override public AABB getRenderBoundingBox(AquariumBlockEntity tank) {
        return tank.getBlockState().getShape(tank.getLevel(), tank.getBlockPos()).bounds().move(tank.getBlockPos()).inflate(.04);
    }
    @Override public int getViewDistance() { return 64; }
    @Override public void render(AquariumBlockEntity tank, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose(); pose.translate(.5, 0, .5);
        float angle = switch (tank.getBlockState().getValue(MapDecorStaticBlock.FACING)) {
            case EAST -> -90; case SOUTH -> -180; case WEST -> -270; default -> 0;
        };
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        var design = ((LargeFishTankBlock) tank.getBlockState().getBlock()).design;
        int finish = tank.getBlockState().getOptionalValue(com.stardew.craft.block.utility.UpholsteredChairBlock.UPHOLSTERY).orElse(0);
        pose.translate((design.width - 1) * .5, 0, (design.depth - 1) * .5); pose.scale(1/16f, 1/16f, 1/16f);
        AquariumModels.renderTank(design.model, finish, false, pose, buffers, light);
        double seconds = tank.getLevel() == null ? 0 : (tank.getLevel().getGameTime() + partial) / 20.0;
        pose.pushPose();
        if (design == LargeFishTankBlock.Design.MODERN) {
            // Centre the compact layout behind the round window and land its sand line at y=9.
            pose.translate(0, 9 - 7 * .75, .65);
            pose.scale(.75f, .75f, .75f);
        }
        renderContents(tank, seconds, pose, buffers, light);
        pose.popPose();
        AquariumModels.renderTank(design.model, finish, true, pose, buffers, light);
        pose.popPose();
    }
    private void renderContents(AquariumBlockEntity tank, double seconds, PoseStack pose, MultiBufferSource buffers, int light) {
        int capacity = AquariumRules.capacity(tank);
        int ground = AquariumRules.groundCapacity(tank);
        int firstHat = capacity + ground;
        int decorations = firstHat + ground;
        boolean jungle = tank.getContainerSize() == AquariumRules.JUNGLE_SIZE;
        boolean compact = capacity == 1;
        boolean sanctuary = capacity == 6;
        double span = compact ? .42 : capacity == 4 ? 37.8 / 28.8 : sanctuary ? 51.8 / 28.8 : 1;
        double bedRise = capacity == 4 ? 2 : sanctuary ? 3 : 0;
        for (int slot = decorations; slot < tank.getContainerSize(); slot++) {
            var stack = tank.getItem(slot); if (stack.isEmpty()) continue;
            String id = AquariumRules.decoration(stack);
            String planted = switch (id) { case "152" -> "seaweed"; case "390" -> "stone"; case "393" -> "coral"; default -> ""; };
            if (!planted.isEmpty()) {
                pose.pushPose();
                double offset = sanctuary ? switch (planted) { case "seaweed" -> -18; case "coral" -> 18; default -> 0; } : 0;
                if (compact) {
                    // The planted models include their original offsets inside the large tank.
                    switch (planted) {
                        case "seaweed" -> { pose.translate(0, 4.2, -5); pose.scale(.4f, .4f, .4f); }
                        case "stone" -> { pose.translate(2, 3.5, 0); pose.scale(.5f, .5f, .5f); }
                        case "coral" -> pose.translate(33, 0, 1);
                    }
                } else if (jungle) {
                    // Keep removable decorations clear of the hollow log, rocks and foreground leaves.
                    switch (planted) {
                        case "seaweed" -> { pose.translate(0, 3.5, -7.5); pose.scale(.55f, .5f, .5f); }
                        case "stone" -> { pose.translate(-12, 4.9, 5.8); pose.scale(.3f, .3f, .3f); }
                        case "coral" -> pose.translate(0, .1, 3);
                    }
                } else pose.translate(offset, bedRise, 0);
                AquariumModels.render(planted, false, pose, buffers, light);
                pose.popPose();
                continue;
            }
            // Original item art/models are also used for the small treasure-like floor decorations.
            int place = switch (id) { case "117" -> 0; case "166" -> 1; case "832" -> 2; case "109" -> 3;
                case "709" -> 4; case "392" -> 5; case "394" -> 6; case "167" -> 7; case "789" -> 8; case "330" -> 9; default -> 10; };
            pose.pushPose();
            if (compact) pose.translate(8, 9, 1);
            else if (jungle) pose.translate(-16 + place * 3.2, 8.4, 10.5);
            else pose.translate((-19 + place % 6 * 7.6) * span, 9.1 + bedRise, place < 6 ? 8 : 1);
            pose.mulPose(Axis.YP.rotationDegrees((float) Math.floorMod(tank.layoutSeed() + place * 137, 35) - 17));
            float displaySize = jungle ? 2.7f : 4;
            pose.scale(displaySize, displaySize, displaySize);
            Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light,
                    OverlayTexture.NO_OVERLAY, pose, buffers, tank.getLevel(), slot);
            pose.popPose();
        }
        int hat = firstHat;
        for (int slot = 0; slot < firstHat; slot++) {
            var stack = tank.getItem(slot); if (stack.isEmpty()) continue;
            var size = ClientFishPondFishRenderer.modelSize(stack);
            float originalDiameter = size.length();
            float factor = originalDiameter == 0 ? 1 : Math.min(.72f, 14 / originalDiameter);
            if (AquariumRules.hatWearer(stack)) size.set(10.24f, 5.22f, 10.24f);
            if (AquariumRules.frog(stack)) size.set(12, 7, 12);
            boolean specialBody = AquariumRules.hatWearer(stack) || AquariumRules.frog(stack);
            if (compact) factor = specialBody ? .6f : originalDiameter == 0 ? 1 : Math.min(.72f, 9.5f / originalDiameter);
            if (jungle) factor = specialBody ? .65f : originalDiameter == 0 ? 1 : Math.min(.72f, 9 / originalDiameter);
            size.mul(factor);
            var motion = AquariumMotion.sample(AquariumRules.movement(stack), slot, tank.layoutSeed(), seconds, size.x, size.y, size.z, capacity, ground);
            pose.pushPose(); pose.translate(motion.x(), motion.y(), motion.z());
            if ((compact || jungle) && specialBody) pose.scale(factor, factor, factor);
            if (AquariumRules.hatWearer(stack)) {
                special.urchin(pose, buffers, light);
                while (hat < decorations && tank.getItem(hat).isEmpty()) hat++;
                if (hat < decorations) special.hat(tank.getItem(hat++), pose, buffers, light);
            } else if (AquariumRules.frog(stack)) {
                special.frog(stack, seconds, motion.yaw(), (float)Math.max(0, motion.y() - (compact || jungle ? 9.25 : 10.85 + bedRise)), pose, buffers, light);
            } else ClientFishPondFishRenderer.renderFish(stack, pose, buffers,
                    Minecraft.getInstance().level, light, motion.yaw(), 0, motion.roll(), originalDiameter * factor);
            pose.popPose();
        }
        if (!tank.isEmpty()) special.bubbles(tank.layoutSeed(), seconds, span, bedRise, compact, pose, buffers, light);
    }
}
