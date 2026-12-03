package com.stardew.craft.client.gingerisland;

import com.stardew.craft.client.gui.common.StardewObjectDialogueScreen;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.sound.ModSounds;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;

/** Farmer.holdUpItemThenMessage for special items delivered directly to the backpack. */
@EventBusSubscriber(modid="stardewcraft", value=Dist.CLIENT)
public final class ParcelReceipt {
    private static LocalPlayer recipient;
    private static int started;
    private static ItemStack held;
    private static Component receipt;
    private static boolean sounded;
    private ParcelReceipt() {}
    public static void begin(int quantity) {
        begin(ModItems.TENT_KIT.get().getDefaultInstance(), Component.translatable("stardewcraft.gift.received_multiple", quantity, ModItems.TENT_KIT.get().getDescription()));
    }
    public static void begin(ItemStack item, Component message) {
        recipient = Minecraft.getInstance().player;
        if (recipient == null) return;
        started = recipient.tickCount;
        held = item;
        receipt = message;
        sounded = false;
        VolcanoShortcutInput.setLocked(true, 60);
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e) { recipient = null; }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (recipient == null) return;
        if (recipient != mc.player || !recipient.isAlive()) { recipient = null; return; }
        int age = recipient.tickCount - started;
        if (age >= 15 && !sounded) {
            recipient.playSound(ModSounds.GET_NEW_SPECIAL_ITEM.get(), 1, 1);
            sounded = true;
        }
        if (age >= 60 && mc.screen == null) {
            recipient = null;
            mc.setScreen(new StardewObjectDialogueScreen(List.of(receipt)));
        }
    }
    public static float holdUpAmount(Player player, float partial) {
        if (recipient != player) return 0;
        float age = player.tickCount - started + partial;
        return Mth.clamp(Math.min(age/5, (60-age)/4), 0, 1);
    }
    @SubscribeEvent public static void aboveHands(RenderPlayerEvent.Post e) {
        if (recipient == null || recipient != e.getEntity()) return;
        int age = recipient.tickCount - started;
        if (age < 50 || age >= 60) return;
        var mc = Minecraft.getInstance();
        var pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(0, recipient.getBbHeight() + .26, 0);
        pose.mulPose(mc.gameRenderer.getMainCamera().rotation());
        pose.scale(.52F, .52F, .52F);
        mc.getItemRenderer().renderStatic(held, ItemDisplayContext.FIXED,
                e.getPackedLight(), OverlayTexture.NO_OVERLAY, pose, e.getMultiBufferSource(), recipient.level(), recipient.getId());
        pose.popPose();
    }
}
