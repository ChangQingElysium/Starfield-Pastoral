package com.stardew.craft.client.render;

import com.stardew.craft.blockentity.FairStrengthTesterBlockEntity;
import com.stardew.craft.network.payload.FairStrengthStrikePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.InputEvent;
import com.stardew.craft.port.net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = "stardewcraft", value = Dist.CLIENT)
public final class FairStrengthInput {
    private FairStrengthInput() {}

    public static FairStrengthTesterBlockEntity machineFor(Player player) {
        BlockPos feet = player.blockPosition();
        if (player.level().getBlockEntity(feet) instanceof FairStrengthTesterBlockEntity same &&
                player.getUUID().equals(same.operator())) return same;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (player.level().getBlockEntity(feet.relative(dir)) instanceof FairStrengthTesterBlockEntity machine &&
                    player.getUUID().equals(machine.operator())) return machine;
        }
        return null;
    }

    @SubscribeEvent
    public static void renderHand(net.minecraftforge.client.event.RenderHandEvent event) {
        var player = Minecraft.getInstance().player;
        if (player != null && machineFor(player) != null) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void interact(InputEvent.InteractionKeyMappingTriggered event) {
        var mc = Minecraft.getInstance();
        if (!(event.isAttack() || event.isUseItem()) || mc.screen != null || mc.player == null) return;
        var machine = machineFor(mc.player);
        if (machine == null) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        if (event.isAttack() && machine.aiming()) {
            PacketDistributor.sendToServer(new FairStrengthStrikePayload(machine.getBlockPos(), machine.started()));
        }
    }
}
