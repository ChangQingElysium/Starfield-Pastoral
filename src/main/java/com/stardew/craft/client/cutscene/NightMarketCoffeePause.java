package com.stardew.craft.client.cutscene;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

/** The original five-second receiving pose leaves the camera in the player's hands. */
@EventBusSubscriber(modid="stardewcraft", value=Dist.CLIENT)
public final class NightMarketCoffeePause {
    private static ClientLevel room;
    private static long endsAt;
    public static void begin(long end) {
        room = Minecraft.getInstance().level;
        endsAt = end;
    }
    @SubscribeEvent public static void movement(MovementInputUpdateEvent event) {
        if (room == null) return;
        if (room != event.getEntity().level() || room.getGameTime() >= endsAt) {
            room = null;
            return;
        }
        var input = event.getInput();
        input.forwardImpulse = input.leftImpulse = 0;
        input.jumping = false;
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { room = null; }
}
