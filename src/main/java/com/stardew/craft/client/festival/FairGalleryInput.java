package com.stardew.craft.client.festival;

import com.stardew.craft.client.slingshot.SlingshotRenderer;
import com.stardew.craft.item.ModItems;
import com.stardew.craft.client.slingshot.SlingshotPose;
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
    private static Shot local = Shot.REST;
    private FairGalleryInput() {}
    private static final Map<Integer, Shot> poses = new HashMap<>();
    private static int countdown;

    private record Shot(long start, long release) {
        static final Shot REST = new Shot(-1, -1);

        boolean drawing() {
            return start >= 0 && release < 0;
        }

        Shot released(long tick) {
            return drawing() ? new Shot(start, tick) : this;
        }

        SlingshotPose sample(long tick, float partial) {
            if (start < 0) return SlingshotPose.REST;
            if (drawing()) return SlingshotPose.drawing(tick - start + partial);
            return SlingshotPose.released(release - start, tick - release + partial);
        }
    }

    public static void pose(FairGalleryPosePayload data) {
        var level = Minecraft.getInstance().level;
        if (data.pose() == FairGalleryPosePayload.FINISHED || level == null) {
            poses.remove(data.playerId());
        } else if (data.pose() == FairGalleryPosePayload.DRAWING) {
            poses.put(data.playerId(), new Shot(level.getGameTime(), -1));
        } else {
            poses.put(data.playerId(), poses.getOrDefault(data.playerId(), Shot.REST).released(level.getGameTime()));
        }
    }

    public static boolean holding(LivingEntity player) {
        return player == Minecraft.getInstance().player ? active : poses.containsKey(player.getId());
    }

    private static Shot shot(LivingEntity player) {
        return player == Minecraft.getInstance().player ? local : poses.getOrDefault(player.getId(), Shot.REST);
    }

    public static boolean drawing(LivingEntity player) {
        return shot(player).drawing();
    }

    public static float drawAmount(LivingEntity player, float partial) {
        return shot(player).sample(player.level().getGameTime(), partial).draw();
    }

    public static void setActive(boolean value) {
        if (active && !value) StardewMusicManager.playForCutscene(ModSounds.MUSIC_FALL_FEST.get());
        active = value;
        local = Shot.REST;
        if (value) {
            countdown = 20;
            StardewMusicManager.stopForCutsceneSilence();
        }
    }
    private static void action(int action) {PacketDistributor.sendToServer(new FairSlingshotGameActionPayload(action));}

    @SubscribeEvent public static void interact(InputEvent.InteractionKeyMappingTriggered event) {
        if (!active || Minecraft.getInstance().player==null) return;
        event.setSwingHand(false);event.setCanceled(true);
        if (event.isUseItem() && !local.drawing()) {
            local = new Shot(Minecraft.getInstance().player.level().getGameTime(), -1);
            action(FairSlingshotGameActionPayload.DRAW);
        }
    }
    @SubscribeEvent public static void tick(com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent.Post event) {
        var mc=Minecraft.getInstance();
        if(!active || mc.player==null) return;
        if (countdown > 0 && --countdown == 0) StardewMusicManager.playForCutscene(ModSounds.MUSIC_TICK_TOCK.get());
        if(local.drawing() && !mc.options.keyUse.isDown()) {
            local = local.released(mc.player.level().getGameTime());
            action(FairSlingshotGameActionPayload.RELEASE);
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
        local = Shot.REST;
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
        var motion = local.sample(p.level().getGameTime(), event.getPartialTick());
        var pose=event.getPoseStack();pose.pushPose();
        pose.translate((left?-1:1)*.4,-.38,-.75);
        SlingshotRenderer.aim(pose, p.getMainArm(), motion);
        SlingshotRenderer.renderHeld(p,ModItems.SLINGSHOT.toStack(),left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                left,pose,event.getMultiBufferSource(),event.getPackedLight(),motion.draw(),local.drawing(),ModItems.STONE.toStack());
        pose.popPose();
    }
}
