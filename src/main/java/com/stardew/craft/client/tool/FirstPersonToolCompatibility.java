package com.stardew.craft.client.tool;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.fishing.FishingPresentationClient;
import com.stardew.craft.item.weapon.IStardewWeapon;
import com.stardew.craft.item.weapon.SlingshotItem;
import java.lang.reflect.Proxy;
import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = StardewCraft.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class FirstPersonToolCompatibility {
    private FirstPersonToolCompatibility() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            if (ModList.get().isLoaded("firstperson")) {
                registerFirstPersonModel(FirstPersonToolCompatibility::ownsToolView);
            }
        });
    }

    /** First-person Model asks us from inside its Player.getItemBySlot hook; re-entering it overflows the stack. */
    private static boolean checking;

    private static boolean ownsToolView() {
        if (checking) return false;
        checking = true;
        try {
            var client = Minecraft.getInstance();
            if (!localView(client)) return false;
            var player = client.player;
            return hasMeleeWeapon(client) || FishingPresentationClient.ownsHandView(player)
                    || FarmToolHands.owns(mainHand(player)) || FarmToolHands.owns(offHand(player))
                    || FarmToolCarry.isDisplayed(client, InteractionHand.MAIN_HAND)
                    || FarmToolCarry.isDisplayed(client, InteractionHand.OFF_HAND);
        } finally {
            checking = false;
        }
    }

    public static boolean ownsMeleeView() {
        if (checking) return false;
        checking = true;
        try {
            var client = Minecraft.getInstance();
            return localView(client) && hasMeleeWeapon(client);
        } finally {
            checking = false;
        }
    }

    // Read the inventory directly: getMainHandItem/getOffhandItem go through First-person Model's getItemBySlot hook.
    private static ItemStack mainHand(Player player) {
        return player.getInventory().getSelected();
    }

    private static ItemStack offHand(Player player) {
        return player.getInventory().offhand.get(0);
    }

    private static boolean localView(Minecraft client) {
        if (client == null || client.level == null) return false;
        var player = client.player;
        return player != null && client.getCameraEntity() == player && client.options.getCameraType().isFirstPerson()
                && !player.isSpectator() && !player.isScoping();
    }

    private static boolean hasMeleeWeapon(Minecraft client) {
        return isMeleeWeapon(mainHand(client.player)) || isMeleeWeapon(offHand(client.player))
                || isMeleeWeapon(FarmToolCarry.displayed(client, InteractionHand.MAIN_HAND))
                || isMeleeWeapon(FarmToolCarry.displayed(client, InteractionHand.OFF_HAND));
    }

    private static boolean isMeleeWeapon(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof IStardewWeapon
                && !(stack.getItem() instanceof SlingshotItem);
    }

    private static void registerFirstPersonModel(BooleanSupplier ownsPose) {
        try {
            // The optional API supplies its own interface. Keep it off the compile and server classpaths.
            Class<?> activationHandler = Class.forName("dev.tr7zw.firstperson.api.ActivationHandler");
            Class<?> api = Class.forName("dev.tr7zw.firstperson.api.FirstPersonAPI");
            Object hook = Proxy.newProxyInstance(activationHandler.getClassLoader(), new Class<?>[]{activationHandler},
                    (proxy, method, args) -> switch (method.getName()) {
                        case "preventFirstperson" -> ownsPose.getAsBoolean();
                        case "hashCode" -> System.identityHashCode(proxy);
                        case "equals" -> proxy == args[0];
                        case "toString" -> "Starfield Pastoral tool view";
                        default -> throw new UnsupportedOperationException(method.toString());
                    });
            api.getMethod("registerPlayerHandler", Object.class).invoke(null, hook);
        } catch (ReflectiveOperationException | LinkageError | IllegalArgumentException exception) {
            StardewCraft.LOGGER.warn("Could not register the First-person Model tool compatibility", exception);
        }
    }
}
