package com.stardew.craft.client.festival;

import com.stardew.craft.client.slingshot.SlingshotRenderer;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.item.weapon.SlingshotItem;
import com.stardew.craft.network.payload.FairSlingshotGameActionPayload;
import com.stardew.craft.network.payload.FairGalleryPosePayload;
import com.stardew.craft.client.sound.StardewMusicManager;
import com.stardew.craft.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.*;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="stardewcraft",value=Dist.CLIENT)
public final class FairGalleryInput {
    private static boolean active;
    private static int start=-1;
    private FairGalleryInput() {}
    private static final Map<Integer, Long> poses = new HashMap<>();
    private static int countdown;

    public static void pose(FairGalleryPosePayload data) {
        var level = Minecraft.getInstance().level;
        if (data.pose() == FairGalleryPosePayload.FINISHED || level == null) poses.remove(data.playerId());
        else poses.put(data.playerId(), data.pose() == FairGalleryPosePayload.DRAWING ? level.getGameTime() : -1L);
    }

    public static boolean holding(LivingEntity player) {
        return player == Minecraft.getInstance().player ? active : poses.containsKey(player.getId());
    }

    public static boolean drawing(LivingEntity player) {
        return player == Minecraft.getInstance().player ? active && start >= 0 : poses.getOrDefault(player.getId(), -1L) >= 0;
    }

    public static float drawAmount(LivingEntity player, float partial) {
        if (!drawing(player)) return 0;
        long elapsed = player == Minecraft.getInstance().player ? player.tickCount - start
                : player.level().getGameTime() - poses.get(player.getId());
        return com.stardew.craft.port.PortJava.clamp((elapsed + partial) / SlingshotItem.CHARGE_TICKS, 0, 1);
    }

    public static void setActive(boolean value) {
        if (active && !value) StardewMusicManager.playForCutscene(ModSounds.MUSIC_FALL_FEST.get());
        active = value;
        start = -1;
        if (value) {
            countdown = 20;
            StardewMusicManager.stopForCutsceneSilence();
        }
    }
    private static void action(int action) {PacketDistributor.sendToServer(new FairSlingshotGameActionPayload(action));}

    @SubscribeEvent public static void interact(InputEvent.InteractionKeyMappingTriggered event) {
        if (!active || Minecraft.getInstance().player==null) return;
        event.setSwingHand(false);event.setCanceled(true);
        if (event.isUseItem() && start<0) {
            start=Minecraft.getInstance().player.tickCount;
            action(FairSlingshotGameActionPayload.DRAW);
        }
    }
    @SubscribeEvent public static void tick(com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(!active || mc.player==null) return;
        if (countdown > 0 && --countdown == 0) StardewMusicManager.playForCutscene(ModSounds.MUSIC_TICK_TOCK.get());
        if(start>=0 && !mc.options.keyUse.isDown()) {
            action(FairSlingshotGameActionPayload.RELEASE);start=-1;
        }
    }
    @SubscribeEvent public static void openScreen(ScreenEvent.Opening event) {
        if (!active || !(event.getNewScreen() instanceof net.minecraft.client.gui.screens.PauseScreen)) return;
        event.setCanceled(true);
        action(FairSlingshotGameActionPayload.EXIT);
        setActive(false);
    }

    @SubscribeEvent public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        active = false;
        start = -1;
        poses.clear();
    }
    @SubscribeEvent public static void leave(net.minecraftforge.event.entity.EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide()) poses.remove(event.getEntity().getId());
    }

    @SubscribeEvent public static void hand(RenderHandEvent event) {
        var p=Minecraft.getInstance().player;
        if(!active || p==null) return;
        event.setCanceled(true);
        if(event.getHand()!=InteractionHand.MAIN_HAND) return;
        boolean left=p.getMainArm()==HumanoidArm.LEFT;
        float draw = drawAmount(p, event.getPartialTick());
        var pose=event.getPoseStack();pose.pushPose();
        pose.translate((left?-1:1)*(.4-.12*draw),-.38+.06*draw,-.75);
        SlingshotRenderer.renderHeld(p,ModItems.SLINGSHOT.toStack(),left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                left,pose,event.getMultiBufferSource(),event.getPackedLight(),draw,start>=0,ModItems.STONE.toStack());
        pose.popPose();
    }
}
