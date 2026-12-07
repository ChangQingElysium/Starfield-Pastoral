package com.stardew.craft.client.tool;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.item.tool.PanItem;
import com.stardew.craft.item.tool.WateringCanItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderHandEvent;

/** First-person palm and implement share a grip, while the wrist can turn independently of the forearm. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class FarmToolHands {
    private static ModelPart wideArms, slimArms;

    private FarmToolHands() {}

    @EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Models {
        @SubscribeEvent
        public static void bake(EntityRenderersEvent.AddLayers event) {
            wideArms = event.getEntityModels().bakeLayer(ModelLayers.PLAYER);
            slimArms = event.getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM);
        }
    }

    static boolean owns(ItemStack stack) {
        var item = stack.getItem();
        return FarmToolMotion.from(item) != null || item instanceof WateringCanItem || item instanceof PanItem;
    }

    // First-person Model cancels vanilla's event at normal priority even when an
    // activation handler suppresses its body pass. Claim only our stacks first.
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void draw(RenderHandEvent event) {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.getCameraEntity() != player || player.isScoping()) return;
        ItemStack stack = event.getItemStack();
        var hand = event.getHand();
        var kind = player.isHandsBusy() ? null : FarmToolKind.from(stack);
        if (!owns(stack)) return;
        var tool = FarmToolMotion.from(stack.getItem());
        boolean can = stack.getItem() instanceof WateringCanItem;

        boolean left = (hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite()) == HumanoidArm.LEFT;
        int side = left ? -1 : 1;
        var display = left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        var renderer = mc.getItemRenderer();
        var model = renderer.getModel(stack, player.level(), player, player.getId() + display.ordinal());
        var pose = event.getPoseStack();
        var animated = kind == null ? null : FarmToolCarry.hand(hand).render(player, hand, stack, event.getPartialTick(), side);
        event.setCanceled(true);
        pose.pushPose();
        try {
            // Keep the resting knuckles near the lower edge of the hand camera. The native
            // sleeve enters the frame as the arm reaches, and stays attached through the stroke.
            if (kind != null) {
                kind.place(pose, side);
            } else {
                pose.translate(side * .465f, -.445f - .60f * event.getEquipProgress(), -.99f);
            }
            if (can) {
                var motion = animated == null ? WateringCanMotion.sample(player, hand, stack, event.getPartialTick())
                        : new WateringCanMotion.Pose(animated.frame(), animated.tip());
                motion.arm().moveArmToPalm(pose, side);
                if (!player.isInvisible()) drawArm(event, player, left);
                motion.orientCan(pose, side);
            } else if (tool != null) {
                boolean selected = player.getItemInHand(hand).is(stack.getItem());
                var frame = animated != null ? animated.frame()
                        : selected ? FarmToolThirdPerson.strokeFrame(player, hand, event.getPartialTick()) : MiningStroke.REST;
                if (animated == null && tool == FarmToolMotion.HOE) HoeStroke.faceFurrow(pose, side);
                frame.moveArmToPalm(pose, side);
                if (!player.isInvisible()) drawArm(event, player, left);
                frame.orientHaft(pose, side);
                grip(tool).orient(pose, side);
            } else {
                var frame = animated != null ? animated.frame() : PanningMotion.sample(player, hand, event.getPartialTick());
                frame.moveArmToPalm(pose, side);
                if (!player.isInvisible()) drawArm(event, player, left);
                frame.orientHaft(pose, side);
                PanningMotion.seatRim(pose, side);
            }
            renderer.render(stack, ItemDisplayContext.NONE, left, pose, event.getMultiBufferSource(), event.getPackedLight(),
                    OverlayTexture.NO_OVERLAY, model);
            if (can) {
                WateringCanSpray.draw(player, hand, stack, ItemDisplayContext.NONE, left, event.getPartialTick(),
                        pose, event.getMultiBufferSource(), event.getPackedLight());
            } else if (stack.getItem() instanceof PanItem) {
                PanRinse.draw(player, hand, stack, ItemDisplayContext.NONE, left, event.getPartialTick(),
                        pose, event.getMultiBufferSource(), event.getPackedLight());
            }
        } finally {
            pose.popPose();
        }
    }

    // Grip centers on the shipping sprites in 16-unit item space. Rotate around the grip
    // instead of the icon center, then mirror the complete pose for a left-handed player.
    private record Grip(float x, float y, float pitch, float yaw, float roll, float scale, float palmInset) {
        Grip(float x, float y, float pitch, float yaw, float roll, float scale) {
            this(x, y, pitch, yaw, roll, scale, 0);
        }

        void orient(PoseStack pose, int side) {
            if (palmInset != 0) pose.translate(-side * palmInset / 16, 0, 0);
            pose.mulPose(Axis.YP.rotationDegrees(yaw * side));
            pose.mulPose(Axis.XP.rotationDegrees(pitch));
            pose.mulPose(Axis.ZP.rotationDegrees(roll * side));
            if (side < 0) pose.mulPose(Axis.YP.rotationDegrees(180));
            pose.scale(scale, scale, scale);
            pose.translate((8 - x) / 16, (y - 8) / 16, 0);
        }
    }

    private static final Grip AXE_GRIP = new Grip(12.5f, 12.5f, -12, -24, -40, .66f, .55f);
    // Grip the lower haft and set the working point ahead of the hand.
    private static final Grip PICK_GRIP = new Grip(4.5f, 11.5f, -5, 114, 16, .63f, .80f);
    // The blade extends down-left from the sprite's socket. Seat the same diagonal haft with
    // its blade leading into the furrow as the wrist pitches down.
    private static final Grip HOE_GRIP = new Grip(12.5f, 12.5f, 4, -58, -4, .65f, .85f);
    private static final Grip SCYTHE_GRIP = new Grip(13, 12.5f, -16, 6, -23, .74f, .75f);

    private static Grip grip(FarmToolMotion tool) {
        return switch (tool) {
            case AXE -> AXE_GRIP;
            case PICKAXE -> PICK_GRIP;
            case HOE -> HOE_GRIP;
            case SCYTHE -> SCYTHE_GRIP;
        };
    }

    private static void drawArm(RenderHandEvent event, LocalPlayer player, boolean left) {
        boolean slim = com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.of(player).model() == PlayerSkin.Model.SLIM;
        var root = slim ? slimArms : wideArms;
        if (root == null) return;
        var arm = root.getChild(left ? "left_arm" : "right_arm");
        var sleeve = root.getChild(left ? "left_sleeve" : "right_sleeve");
        int side = left ? -1 : 1;
        var pose = event.getPoseStack();
        pose.pushPose();
        // Native arm geometry runs from the shoulder to y=10. The grip crosses the palm at y=8.
        float centerX = side * (slim ? -.5f : -1f);
        pose.translate(-(arm.x + centerX) / 16, -(arm.y + 8) / 16, 0);
        var buffers = event.getMultiBufferSource();
        var texture = com.stardew.craft.port.net.minecraft.client.resources.PlayerSkin.of(player).texture();
        arm.render(pose, buffers.getBuffer(RenderType.entitySolid(texture)), event.getPackedLight(), OverlayTexture.NO_OVERLAY);
        if (player.isModelPartShown(left ? PlayerModelPart.LEFT_SLEEVE : PlayerModelPart.RIGHT_SLEEVE)) {
            sleeve.render(pose, buffers.getBuffer(RenderType.entityTranslucent(texture)), event.getPackedLight(), OverlayTexture.NO_OVERLAY);
        }
        pose.popPose();
    }
}
