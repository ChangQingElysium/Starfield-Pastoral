package com.stardew.craft.client.combat;

import com.mojang.math.Axis;
import com.stardew.craft.npc.runtime.CribInfant;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import com.stardew.craft.port.net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid="stardewcraft",value=Dist.CLIENT)
public final class InfantPlayPose {
    private static final Map<AbstractClientPlayer,CribInfant> holders = new WeakHashMap<>();
    private InfantPlayPose() {}

    @SubscribeEvent public static void observe(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof CribInfant baby && baby.level().isClientSide && baby.holder() >= 0
                && baby.level().getEntity(baby.holder()) instanceof AbstractClientPlayer player) holders.put(player,baby);
    }

    private static CribInfant child(AbstractClientPlayer player) {
        var baby = holders.get(player);
        if (baby == null) return null;
        if (baby.isRemoved() || baby.level() != player.level() || baby.holder() != player.getId() || baby.progress(0) >= 1) {
            holders.remove(player);
            return null;
        }
        return baby;
    }

    @SubscribeEvent public static void movement(MovementInputUpdateEvent event) {
        if (!(event.getEntity() instanceof AbstractClientPlayer player) || child(player) == null) return;
        var input = event.getInput();
        input.forwardImpulse = input.leftImpulse = 0;
        input.jumping = false;
    }

    static CombatCollapsePose.Frame frame(AbstractClientPlayer player,float partial) {
        var baby = child(player);
        return baby == null ? null : CombatCollapsePose.toss(baby.progress(partial));
    }

    @SubscribeEvent public static void hands(RenderHandEvent event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        var baby = child(mc.player);
        if (baby == null) return;
        event.setCanceled(true);
        if (event.getHand() != InteractionHand.MAIN_HAND || mc.player.isInvisible()
                || !(mc.getEntityRenderDispatcher().getRenderer(mc.player) instanceof PlayerRenderer renderer)) return;
        float t = baby.progress(event.getPartialTick());
        float lift = (float)Math.sin(t*Math.PI);
        var pose = event.getPoseStack();
        for (int sign : new int[]{-1,1}) {
            pose.pushPose();
            pose.translate(sign*(.38-.08*lift),-.45+.12*lift,-.67);
            pose.scale(.58F,.58F,.58F);
            pose.mulPose(Axis.XP.rotationDegrees(-57+10*lift));
            pose.mulPose(Axis.ZP.rotationDegrees(sign*16));
            if (sign == 1) renderer.renderRightHand(pose,event.getMultiBufferSource(),event.getPackedLight(),mc.player);
            else renderer.renderLeftHand(pose,event.getMultiBufferSource(),event.getPackedLight(),mc.player);
            pose.popPose();
        }
    }
}
