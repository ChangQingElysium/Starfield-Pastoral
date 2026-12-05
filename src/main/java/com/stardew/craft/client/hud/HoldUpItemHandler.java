package com.stardew.craft.client.hud;

import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Client-side: plays a "hold up item" animation (SDV holdUpItemThenMessage parity).
 * SDV original: freezePause=4000ms, sprite frame 57, sound "getNewSpecialItem" at 750ms,
 * item floats above player at 2500ms.
 * MC adaptation: uses displayItemActivation (totem-like) + totem particles
 * (same approach as FishingCatchVisuals), with SDV-like "getNewSpecialItem" sound
 * mapped to ModSounds.NEW_ARTIFACT.
 */
public final class HoldUpItemHandler {

    private HoldUpItemHandler() {}

    @SuppressWarnings("null")
    public static void play(String itemId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) return;

        try {
            if (itemId.startsWith("stardewcraft:backpack_upgrade/")) {
                int tier = Integer.parseInt(itemId.substring(itemId.lastIndexOf('/') + 1));
                if (tier < 1 || tier > 3) return;
                ItemStack bag = com.stardew.craft.client.PierreBackpackDisplay.stack(tier);
                if (mc.options.getCameraType().isFirstPerson()) mc.gameRenderer.displayItemActivation(bag);
                com.stardew.craft.client.gingerisland.ParcelReceipt.begin(bag,
                        net.minecraft.network.chat.Component.translatable("stardewcraft.backpack.receipt", 9 * (tier + 1)));
                return;
            }
            ResourceLocation rl = ResourceLocation.parse(itemId);
            Item item = BuiltInRegistries.ITEM.get(rl);
            if (item == null || item == Items.AIR) return;
            ItemStack stack = new ItemStack(item);

            if (stack.is(com.stardew.craft.item.ModItems.MAGIC_INK.get())) {
                com.stardew.craft.client.gingerisland.ParcelReceipt.begin(stack,
                        net.minecraft.network.chat.Component.translatable("stardewcraft.witch_hut.magic_ink_received", stack.getHoverName()));
                return;
            }

            if (stack.is(com.stardew.craft.item.ModItems.STATUE_OF_PERFECTION.get())) {
                com.stardew.craft.client.gingerisland.ParcelReceipt.begin(stack,
                        net.minecraft.network.chat.Component.translatable("stardewcraft.grandpa.statue_found"));
                return;
            }

            if (stack.is(com.stardew.craft.item.ModItems.MERMAIDS_PENDANT.get())) {
                com.stardew.craft.client.gingerisland.ParcelReceipt.begin(stack,
                        net.minecraft.network.chat.Component.translatable("beach.mariner.received", stack.getHoverName()));
                return;
            }

            // Totem-like item activation animation (same as FishingCatchVisuals.start)
            mc.gameRenderer.displayItemActivation(stack);

            // Totem particles (same as fishing catch)
            if (mc.level != null) {
                var r = mc.level.getRandom();
                for (int i = 0; i < 28; i++) {
                    double dx = (r.nextDouble() - 0.5) * 0.6;
                    double dy = r.nextDouble() * 0.8 + 0.1;
                    double dz = (r.nextDouble() - 0.5) * 0.6;
                    mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.TOTEM_OF_UNDYING,
                            mc.player.getX(), mc.player.getY() + 1.0, mc.player.getZ(),
                            dx, dy, dz);
                }
            }

            // SDV: "getNewSpecialItem" at 750ms delay → we use NEW_ARTIFACT (closest equivalent)
            var sound = ModSounds.NEW_ARTIFACT.get();
            if (sound != null) {
                mc.player.playSound(sound, 1.0f, 1.0f);
            }
        } catch (Exception ignored) {}
    }
}
