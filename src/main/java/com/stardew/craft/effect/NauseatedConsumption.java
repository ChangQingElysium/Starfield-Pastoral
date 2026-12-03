package com.stardew.craft.effect;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.network.GlobalHudMessagePayload;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;

@EventBusSubscriber(modid = StardewCraft.MODID)
public final class NauseatedConsumption {
    private static final TagKey<Item> GINGER = TagKey.create(Registries.ITEM,
            new ResourceLocation(StardewCraft.MODID, "ginger_remedies"));

    private NauseatedConsumption() {}

    static boolean blocked(ServerPlayer player, ItemStack stack) {
        if (!player.hasEffect(ModMobEffects.NAUSEATED.get()) || stack.is(GINGER)) return false;
        var animation = stack.getUseAnimation();
        return animation == UseAnim.EAT || animation == UseAnim.DRINK;
    }

    @SubscribeEvent public static void start(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof ServerPlayer player && blocked(player, event.getItem())) {
            GlobalHudMessagePayload.sendTo(player, Component.translatable("stardewcraft.nauseated.cannot_eat"));
            event.setCanceled(true);
        }
    }

    @SubscribeEvent public static void tick(LivingEntityUseItemEvent.Tick event) {
        if (event.getEntity() instanceof ServerPlayer player && blocked(player, event.getItem())) {
            player.stopUsingItem();
            GlobalHudMessagePayload.sendTo(player, Component.translatable("stardewcraft.nauseated.cannot_eat"));
            event.setCanceled(true);
        }
    }

    @SubscribeEvent public static void finish(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getItem().is(GINGER)) {
            player.removeEffect(ModMobEffects.NAUSEATED.get());
        }
    }
}
