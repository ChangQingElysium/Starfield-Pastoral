package com.stardew.craft.item.tool;

import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;

/** Per-viewer visual clock, started by local use or a release from a tracked player. */
public record FarmToolRelease(Item item, int slot, int started, int duration, int heldTicks) {
    private static final Map<Player, EnumMap<InteractionHand, FarmToolRelease>> RECENT = new WeakHashMap<>();

    public static void start(Player player, InteractionHand hand, Item item, int duration, int heldTicks) {
        if (!player.level().isClientSide) return;
        RECENT.computeIfAbsent(player, ignored -> new EnumMap<>(InteractionHand.class))
                .put(hand, new FarmToolRelease(item, slot(player, hand), player.tickCount, duration, heldTicks));
    }

    public static FarmToolRelease current(Player player, InteractionHand hand, Item item) {
        var hands = RECENT.get(player);
        if (hands == null) return null;
        var release = hands.get(hand);
        if (release == null) return null;
        if (release.slot != slot(player, hand) || release.item != item || player.tickCount - release.started >= release.duration) {
            hands.remove(hand);
            return null;
        }
        return release;
    }

    public float progress(Player player, float partialTick) {
        return (player.tickCount - started + partialTick) / duration;
    }

    private static int slot(Player player, InteractionHand hand) {
        // Hotbar selections belong to the local player. Remote equipment packets synchronize each hand.
        return player.isLocalPlayer() && hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : -1;
    }
}
