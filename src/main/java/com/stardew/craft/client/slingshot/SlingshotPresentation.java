package com.stardew.craft.client.slingshot;

import com.stardew.craft.StardewCraft;
import com.stardew.craft.item.weapon.SlingshotItem;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;

/** Remembers the drawing hand and slot briefly after release, including the last shot in a stack. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class SlingshotPresentation {
    private static final Map<UUID, State> STATES = new HashMap<>();
    private static ClientLevel level;

    private static final class State {
        InteractionHand hand;
        int slot;
        Item item;
        int ticksDrawn;
        long released = -1;

        boolean matches(LivingEntity entity, ItemStack rendered, InteractionHand hand) {
            return hand == this.hand && item == rendered.getItem()
                    && ItemStack.isSameItem(rendered, entity.getItemInHand(hand))
                    && (hand == InteractionHand.OFF_HAND || !(entity instanceof Player player)
                            || player.getInventory().selected == slot);
        }
    }

    static boolean isDrawing(LivingEntity entity, ItemStack rendered, InteractionHand hand) {
        return entity.isUsingItem() && entity.getUsedItemHand() == hand && rendered.getItem() instanceof SlingshotItem
                && ItemStack.isSameItem(rendered, entity.getUseItem());
    }

    static SlingshotPose pose(LivingEntity entity, ItemStack rendered, InteractionHand hand, float partial) {
        if (isDrawing(entity, rendered, hand)) {
            return SlingshotPose.drawing(entity.getTicksUsingItem() + partial);
        }
        State state = STATES.get(entity.getUUID());
        if (entity.level() != level || state == null || !state.matches(entity, rendered, hand)) return SlingshotPose.REST;
        float elapsed = state.released < 0 ? 0 : entity.level().getGameTime() - state.released + partial;
        return SlingshotPose.released(state.ticksDrawn, elapsed);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var current = Minecraft.getInstance().level;
        if (level != current) {
            STATES.clear();
            level = current;
        }
        if (current == null) return;
        STATES.keySet().removeIf(id -> current.getPlayerByUUID(id) == null);
        for (var player : current.players()) {
            var id = player.getUUID();
            if (player.isUsingItem() && player.getUseItem().getItem() instanceof SlingshotItem) {
                State state = STATES.computeIfAbsent(id, ignored -> new State());
                state.item = player.getUseItem().getItem();
                state.ticksDrawn = player.getTicksUsingItem();
                state.hand = player.getUsedItemHand();
                state.slot = player.getInventory().selected;
                state.released = -1;
            } else {
                State state = STATES.get(id);
                if (state == null) continue;
                if (!state.matches(player, player.getItemInHand(state.hand), state.hand)
                        || state.released >= 0 && current.getGameTime() - state.released >= SlingshotPose.RECOVERY_TICKS) {
                    STATES.remove(id);
                } else if (state.released < 0) {
                    state.released = current.getGameTime();
                }
            }
        }
    }
}
