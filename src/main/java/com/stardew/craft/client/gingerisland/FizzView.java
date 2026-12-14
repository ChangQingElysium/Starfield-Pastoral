package com.stardew.craft.client.gingerisland;

import com.stardew.craft.port.PortCamera;
import com.mojang.math.Axis;
import com.stardew.craft.client.emote.EmoteBubbleWorldRenderer;
import com.stardew.craft.client.gui.common.StardewConfirmDialogScreen;
import com.stardew.craft.client.gui.common.StardewNpcDialogueScreen;
import com.stardew.craft.client.gui.common.StardewQuestionDialogSpec;
import com.stardew.craft.client.npcnative.NativeNpcAssets;
import com.stardew.craft.client.npcnative.NativeNpcModel;
import com.stardew.craft.client.npcnative.NativeNpcPose;
import com.stardew.craft.client.render.CutsceneTextAboveHeadRenderer;
import com.stardew.craft.gingerisland.Fizz;
import com.stardew.craft.gingerisland.WillyDockNetwork;
import com.stardew.craft.sound.ModSounds;
import java.lang.ref.WeakReference;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class FizzView {
    private static WeakReference<ClientLevel> world = new WeakReference<>(null);
    private static long shakeEnd, bubbleEnd, purchaseSound = -1;
    private static boolean paid;
    private static NativeNpcModel model;
    private static NativeNpcPose pose;

    public static void receive(Fizz.Message message) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (message.reaction() == Fizz.Reaction.ABSENT) {
            world.clear();
            purchaseSound = -1;
            return;
        }
        if (world.get() != mc.level) {
            world = new WeakReference<>(mc.level);
            bubbleEnd = shakeEnd = 0;
            purchaseSound = -1;
        }
        long now = mc.level.getGameTime();
        switch (message.reaction()) {
            case ABSENT, PRESENT -> {}
            case INTRO, OFFER -> {
                boolean offer = message.reaction() == Fizz.Reaction.OFFER;
                var line = Component.translatable(offer ? "ginger.fizz.fizz_intro_2" : "ginger.fizz.fizz_intro_1");
                var screen = new StardewNpcDialogueScreen("fizz", line.getString(), 0);
                if (offer) screen.withAfterClose(() -> mc.setScreen(StardewConfirmDialogScreen.createQuestionDialog(
                        StardewQuestionDialogSpec.of(Component.empty(), List.of(Component.translatable("ginger.fizz.fizz_yes"),
                                Component.translatable("gui.no")), choice -> {
                            if (choice == 0) PacketDistributor.sendToServer(new WillyDockNetwork.Accept(message.nonce()));
                        }, -1))));
                mc.setScreen(screen);
            }
            case PAID, COMPLETE -> {
                paid = message.reaction() == Fizz.Reaction.PAID;
                shakeEnd = now + (paid ? 10 : 5);
                bubbleEnd = now + (paid ? 40 : 32);
                if (paid) purchaseSound = now + 10;
            }
        }
    }

    /** Fizz's stand in the viewer's island copy; the translation is zero outside the instance dimension. */
    private static net.minecraft.core.BlockPos stand() {
        var player = Minecraft.getInstance().player;
        return player == null ? Fizz.STAND : Fizz.STAND.offset(
                com.stardew.craft.gingerisland.IslandInstanceSlots.translation(player.level(), player.blockPosition()));
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var level = Minecraft.getInstance().level;
        if (level != null && world.get() == level && purchaseSound >= 0 && level.getGameTime() >= purchaseSound) {
            level.playLocalSound(stand(), ModSounds.QI_SHOP_PURCHASE.get(), SoundSource.NEUTRAL, 1, 1, false);
            purchaseSound = -1;
        }
    }

    @SubscribeEvent public static void interact(InputEvent.InteractionKeyMappingTriggered event) {
        var mc = Minecraft.getInstance();
        if (event.isUseItem() && event.getHand() == InteractionHand.MAIN_HAND && mc.player != null
                && mc.level != null && world.get() == mc.level && Fizz.aims(mc.player)) {
            event.setCanceled(true);
            event.setSwingHand(false);
            PacketDistributor.sendToServer(new Fizz.Talk());
        }
    }

    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || world.get() != mc.level) return;
        var loaded = NativeNpcAssets.model("fizz");
        if (loaded == null) return;
        if (loaded != model) { model = loaded; pose = new NativeNpcPose(loaded); }
        double time = mc.level.getGameTime() + event.getPartialTick();
        var camera = event.getCamera().getPosition();
        var stack = event.getPoseStack();
        var buffers = mc.renderBuffers().bufferSource();
        var stand = stand();
        stack.pushPose();
        stack.translate(stand.getX() + .5 - camera.x, stand.getY() - camera.y, stand.getZ() + .5 - camera.z);
        stack.pushPose();
        if (time < shakeEnd) stack.translate(.045 * Math.sin((shakeEnd - time) * 3), 0, 0);
        stack.mulPose(Axis.YP.rotationDegrees(180));
        stack.scale(1/16F, 1/16F, 1/16F);
        HutActors.geometry.renderGeometry(stack, buffers, LevelRenderer.getLightColor(mc.level, stand.above()), model, pose);
        stack.popPose();
        if (time < bubbleEnd) {
            stack.translate(0, 2.35, 0);
            stack.mulPose(PortCamera.rotation(event.getCamera()));
            if (paid) {
                stack.scale(.0125F, -.0125F, .0125F);
                CutsceneTextAboveHeadRenderer.renderBubble(stack, buffers, Component.translatable("ginger.fizz.fizz_sweet"), 1);
            } else {
                stack.scale(.6F, .6F, .6F);
                EmoteBubbleWorldRenderer.renderFrame(stack, buffers, 56 + ((int)time / 4) % 4);
            }
        }
        stack.popPose();
        buffers.endBatch();
    }

    private FizzView() {}
}
