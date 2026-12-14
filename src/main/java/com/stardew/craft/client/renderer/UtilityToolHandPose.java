package com.stardew.craft.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.item.ModItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import com.stardew.craft.port.net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** First-person grips for the tools whose normal interactions use the vanilla swing clock. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public enum UtilityToolHandPose implements IClientItemExtensions {
    MILK, SHEAR, PAINT, FLUTE, CAST, POINT, FIT, COMPASS;

    @SubscribeEvent
    public static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(MILK, ModItems.MILK_PAIL.get());
        event.registerItem(SHEAR, ModItems.SHEARS.get());
        event.registerItem(PAINT, ModItems.PAINTBRUSH.get());
        event.registerItem(FLUTE, ModItems.HORSE_FLUTE.get());
        event.registerItem(CAST, ModItems.WARP_WAND.get());
        event.registerItem(POINT, ModItems.ROUTE_EDITOR_WAND.get(), ModItems.POINT_PLAN_WAND.get(),
                ModItems.MAP_INTERACTION_POINT_WAND.get());
        event.registerItem(FIT, ModItems.AUTOFEED_TROUGH_UPGRADER.get(), ModItems.STAIRCASE.get());
        event.registerItem(COMPASS, ModItems.WIZARD_TOWER_COMPASS.get());
    }

    public static boolean owns(ItemStack stack) {
        return IClientItemExtensions.of(stack) instanceof UtilityToolHandPose;
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm,
                                          ItemStack stack, float partialTick, float equip, float swing) {
        var hand = arm == player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        if (!ItemStack.isSameItem(player.getItemInHand(hand), stack)) return false;
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        if (this == FLUTE) {
            if (!player.isUsingItem() || player.getUsedItemHand() != hand) return false;
            float elapsed = player.getTicksUsingItem() + partialTick;
            float duration = stack.getUseDuration();
            float raised = ease(elapsed / 4) * ease((duration - elapsed) / 4);
            float breath = Mth.sin(elapsed * .62f) * raised;
            pose.translate(side * (.56 - .43 * raised), -.52 - .6 * equip + .24 * raised + .005 * breath,
                    -.72 + .16 * raised);
            pose.mulPose(Axis.ZP.rotationDegrees(side * (65 * raised + 1.2f * breath)));
            pose.mulPose(Axis.YP.rotationDegrees(side * 19 * raised));
            return true;
        }
        if (this == COMPASS) {
            // Turn the dial toward the player. The existing angle property still selects its needle sprite.
            float turn = Mth.sin(swing * Mth.PI);
            pose.translate(side * (.37 - .07 * turn), -.36 - .6 * equip + .035 * turn, -.87);
            pose.mulPose(Axis.YP.rotationDegrees(side * (66 - 11 * turn)));
            pose.mulPose(Axis.ZP.rotationDegrees(side * (-15 + 8 * turn)));
            return true;
        }
        if (swing <= 0) return false;
        float wind = wind(swing);
        float contact = contact(swing);
        float follow = follow(swing);
        pose.translate(side * .56, -.52 - .6 * equip, -.72);
        switch (this) {
            case MILK -> {
                // Reach under the animal, keep the pail level, then lift it away.
                pose.translate(side * (-.16 * contact - .07 * follow), -.12 * contact + .095 * follow, -.21 * contact);
                pose.mulPose(Axis.ZP.rotationDegrees(side * (6 * wind - 8 * contact + 5 * follow)));
            }
            case SHEAR -> {
                pose.translate(-side * .12 * contact, .04 * wind - .025 * follow, -.23 * contact);
                pose.mulPose(Axis.YP.rotationDegrees(side * (19 * wind - 22 * contact)));
                pose.mulPose(Axis.ZP.rotationDegrees(side * (-12 * wind + 19 * contact - 6 * follow)));
            }
            case PAINT -> {
                // Lay the bristles against the surface before dragging them across.
                pose.translate(side * (.10 * wind - .25 * follow), .075 * wind - .08 * follow, -.19 * contact);
                pose.mulPose(Axis.XP.rotationDegrees(15 * wind - 23 * contact));
                pose.mulPose(Axis.ZP.rotationDegrees(side * (18 * wind - 33 * follow)));
            }
            case CAST -> {
                pose.translate(side * (.075 * wind - .17 * contact), -.055 * wind + .21 * contact, -.12 * follow);
                pose.mulPose(Axis.ZP.rotationDegrees(side * (-28 * wind + 42 * contact + 6 * follow)));
            }
            case POINT -> {
                pose.translate(-side * .09 * contact, .045 * contact, -.24 * contact);
                pose.mulPose(Axis.XP.rotationDegrees(13 * wind - 26 * contact + 6 * follow));
            }
            case FIT -> {
                pose.translate(-side * .13 * contact, .04 * wind - .09 * contact, -.16 * contact);
                pose.mulPose(Axis.ZP.rotationDegrees(side * (-9 * wind + 24 * follow)));
            }
        }
        return true;
    }

    public static float wind(float swing) {
        return ease(swing / .19f) * (1 - ease((swing - .19f) / .18f));
    }

    public static float contact(float swing) {
        return ease((swing - .14f) / .24f) * (1 - ease((swing - .46f) / .54f));
    }

    public static float follow(float swing) {
        return ease((swing - .37f) / .21f) * (1 - ease((swing - .58f) / .42f));
    }

    private static float ease(float t) {
        t = Mth.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
