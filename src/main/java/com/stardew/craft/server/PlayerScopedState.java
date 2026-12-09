package com.stardew.craft.server;

import com.stardew.craft.StardewCraft;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.entity.player.PlayerEvent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Static per-player state that only lives for one connection.
 *
 * <p>Owners register a player-UUID keyed map or set where it is declared:
 *
 * <pre>{@code private static final Map<UUID, Offer> OFFERS = PlayerScopedState.track("Owner.OFFERS", new HashMap<>());}</pre>
 *
 * <p>The player's entry is removed when they log out, after every other logout handler has run, so those handlers can
 * still read it. The collection is also {@linkplain ServerScopedState server scoped}, so it is empty after a stop.
 *
 * <p>Only register state that must not survive a reconnect. Same-day choices that a player keeps across reconnects
 * (Flower Dance partners, Winter Star resume flags) stay in their owners' own maps.
 */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class PlayerScopedState {
    private static final Registry PLAYERS = new Registry();

    private PlayerScopedState() {
    }

    public static <M extends Map<UUID, ?>> M track(String owner, M state) {
        ServerScopedState.track(owner, state);
        return PLAYERS.track(owner, state);
    }

    public static <S extends Set<UUID>> S track(String owner, S state) {
        ServerScopedState.track(owner, state);
        return PLAYERS.track(owner, state);
    }

    /** Owners registered so far, in registration order. */
    public static java.util.List<String> owners() {
        return PLAYERS.owners();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        PLAYERS.forget(event.getEntity().getUUID());
    }

    /** One set of registered collections; the server-wide instance above, or a private one in tests. */
    public static final class Registry {
        private final Map<String, Object> entries = new LinkedHashMap<>();

        public synchronized <M extends Map<UUID, ?>> M track(String owner, M state) {
            register(owner, state);
            return state;
        }

        public synchronized <S extends Set<UUID>> S track(String owner, S state) {
            register(owner, state);
            return state;
        }

        private void register(String owner, Object state) {
            if (owner == null || owner.isBlank() || state == null)
                throw new IllegalArgumentException("Player-scoped state needs an owner and a collection");
            Object previous = entries.putIfAbsent(owner, state);
            if (previous != null && previous != state)
                throw new IllegalStateException("Player-scoped state registered twice: " + owner);
        }

        public synchronized java.util.List<String> owners() {
            return java.util.List.copyOf(entries.keySet());
        }

        public synchronized void forget(UUID player) {
            if (player == null) return;
            for (Object state : entries.values()) {
                if (state instanceof Map<?, ?> map) map.remove(player);
                else ((Set<?>) state).remove(player);
            }
        }
    }
}
