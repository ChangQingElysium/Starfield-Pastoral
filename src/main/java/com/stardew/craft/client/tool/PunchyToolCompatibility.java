package com.stardew.craft.client.tool;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.festival.FairGalleryInput;
import com.stardew.craft.client.fishing.FishingPresentationClient;
import com.stardew.craft.client.renderer.UtilityToolHandPose;
import com.stardew.craft.item.tool.FishingRodItem;
import com.stardew.craft.item.weapon.IStardewWeapon;
import com.stardew.craft.item.weapon.SlingshotItem;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class PunchyToolCompatibility {
    private PunchyToolCompatibility() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        if (ModList.get().isLoaded("punchy")) {
            event.enqueueWork(PunchyToolCompatibility::register);
        }
    }

    private static void register() {
        try {
            Class<?> api = Class.forName("punchy.api.PunchyApi");
            Predicate<Object> tools = value -> value instanceof ItemStack stack && ownsItem(stack);
            api.getMethod("leaveItemsToMinecraft", String.class, Predicate.class)
                    .invoke(null, StardewCraft.MODID + "/tools", tools);
            api.getMethod("disable", String.class, BooleanSupplier.class)
                    .invoke(null, StardewCraft.MODID + "/two_handed_tools", (BooleanSupplier) PunchyToolCompatibility::ownsBothHands);
        } catch (ClassNotFoundException ex) {
            // Older releases use the same handoff through PunchyToolConfigMixin.
        } catch (ReflectiveOperationException | LinkageError | IllegalArgumentException ex) {
            StardewCraft.LOGGER.warn("Could not register optional Punchy callbacks", ex);
        }
    }

    public static boolean ownsArm(Player player, HumanoidArm arm) {
        if (player == null) return false;
        return ownsHand(player, arm == player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
    }

    public static boolean ownsHand(Player player, InteractionHand hand) {
        var mc = Minecraft.getInstance();
        if (mc == null || player == null || player != mc.player) return false;
        var slot = hand == null ? InteractionHand.MAIN_HAND : hand;
        // The renderer can still be lowering the previous item after the slot changes.
        return ownsItem(player.getItemInHand(slot)) || ownsItem(FarmToolCarry.displayed(mc, slot)) || ownsBothHands();
    }

    public static boolean ownsItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        var item = stack.getItem();
        return FarmToolHands.owns(stack)
                || item instanceof FishingRodItem || item instanceof SlingshotItem || item instanceof IStardewWeapon
                || UtilityToolHandPose.owns(stack);
    }

    public static boolean ownsBothHands() {
        var mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.getCameraEntity() != mc.player || !mc.options.getCameraType().isFirstPerson()) {
            return false;
        }
        var player = mc.player;
        return FishingPresentationClient.ownsHandView(player) || FairGalleryInput.holding(player)
                || (player.getMainHandItem().getItem() instanceof SlingshotItem && player.getOffhandItem().isEmpty())
                || (player.getOffhandItem().getItem() instanceof SlingshotItem && player.getMainHandItem().isEmpty());
    }
}
