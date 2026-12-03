package com.stardew.craft.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.tool.WateringCanItem;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import com.stardew.craft.port.net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Keep the spout visible while holding, then tip it forward on a successful pour. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class WateringCanHandPose implements IClientItemExtensions {
    @SubscribeEvent
    public static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(new WateringCanHandPose(), ModItems.WATERING_CAN.get(), ModItems.COPPER_WATERING_CAN.get(),
                ModItems.STEEL_WATERING_CAN.get(), ModItems.GOLD_WATERING_CAN.get(), ModItems.IRIDIUM_WATERING_CAN.get());
    }

    @Override
    public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack,
                                           float partialTick, float equip, float swing) {
        var can = (WateringCanItem) stack.getItem();
        boolean main = arm == player.getMainArm();
        boolean holding = player.isUsingItem() && main == (player.getUsedItemHand() == net.minecraft.world.InteractionHand.MAIN_HAND);
        float cooldown = player.getCooldowns().getCooldownPercent(can, partialTick);
        if (!holding && cooldown <= 0) return false;
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        pose.translate(side * .56, -.52 - equip * .6, -.72);
        if (holding && !WateringCanItem.isRefilling(stack)) {
            float ticks = player.getTicksUsingItem() + partialTick;
            int power = can.getChargeLevel(stack, (int) ticks);
            float lift = Mth.clamp(ticks / 4, 0, 1);
            double tremor = Math.sin(ticks * 2) * (.001 + power * power * .00045);
            pose.translate(-side * .08 * lift, .065 * lift + tremor, -.035 * lift);
            pose.mulPose(Axis.YP.rotationDegrees(side * 18 * lift));
        } else {
            float tip = holding ? Mth.clamp((player.getTicksUsingItem() + partialTick) / 4, 0, 1)
                    : Mth.sin((1 - cooldown) * Mth.PI);
            pose.mulPose(Axis.XP.rotationDegrees(-27 * tip));
        }
        return true;
    }
}
