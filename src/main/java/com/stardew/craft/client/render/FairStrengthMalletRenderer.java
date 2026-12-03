package com.stardew.craft.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ModelEvent;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

final class FairStrengthMalletRenderer {
    private static final ModelResourceLocation MALLET = new ModelResourceLocation(
            new ResourceLocation("stardewcraft", "block/fair_strength_mallet"), "standalone");
    private final PlayerModel<AbstractClientPlayer> regular;
    private final PlayerModel<AbstractClientPlayer> slim;

    FairStrengthMalletRenderer(BlockEntityRendererProvider.Context context) {
        regular = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false);
        slim = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
    }

    @EventBusSubscriber(modid = "stardewcraft", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Models {
        @SubscribeEvent public static void register(ModelEvent.RegisterAdditional event) { event.register(MALLET); }
    }

    void draw(AbstractClientPlayer player, FairStrengthSwing swing, PoseStack stack, MultiBufferSource buffers,
              int light, int overlay) {
        var mc = Minecraft.getInstance();
        if (player == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson()) {
            var model = com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.of(player).model() == PlayerSkin.Model.SLIM ? slim : regular;
            boolean leftHand = player.getMainArm() == HumanoidArm.LEFT;
            var arm = leftHand ? model.leftArm : model.rightArm;
            var sleeve = leftHand ? model.leftSleeve : model.rightSleeve;
            arm.setPos(0, 0, 0);
            swing.poseArm(model, leftHand);
            stack.pushPose();
            translate(stack, swing.shoulder());
            stack.mulPose(basis(swing.left(), new Vec3(0, -1, 0)));
            float scale = (float)FairStrengthSwing.SKIN_SCALE;
            stack.scale(scale, scale, scale);
            var skin = buffers.getBuffer(RenderType.entityCutoutNoCull(com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.of(player).texture()));
            arm.render(stack, skin, light, overlay);
            if (player.isModelPartShown(leftHand ? PlayerModelPart.LEFT_SLEEVE : PlayerModelPart.RIGHT_SLEEVE)) {
                sleeve.render(stack, skin, light, overlay);
            }
            stack.popPose();
        }
        double sin = Math.sin(swing.toolAngle()), cos = Math.cos(swing.toolAngle());
        Vec3 x = swing.forward().scale(-cos).add(0, sin, 0);
        Vec3 y = swing.forward().scale(sin).add(0, cos, 0);
        stack.pushPose();
        translate(stack, swing.palm());
        stack.mulPose(basis(x, y));
        stack.translate(-.5, -swing.gripHeight() / 16, -.5);
        mc.getItemRenderer().renderModelLists(mc.getModelManager().getModel(MALLET), ItemStack.EMPTY, light, overlay,
                stack, buffers.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)));
        stack.popPose();
    }

    private static Quaternionf basis(Vec3 x, Vec3 y) {
        var matrix = new Matrix3f().setColumn(0, x.toVector3f()).setColumn(1, y.toVector3f())
                .setColumn(2, x.cross(y).toVector3f());
        return new Quaternionf().setFromNormalized(matrix);
    }

    private static void translate(PoseStack stack, Vec3 position) {
        stack.translate(position.x, position.y, position.z);
    }
}
