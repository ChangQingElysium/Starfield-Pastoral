package com.stardew.craft.server;

import com.stardew.craft.StardewCraft;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.event.server.ServerStoppedEvent;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Static collections that belong to one running server.
 *
 * <p>An integrated server restarts inside the same JVM when a player leaves one save and opens another, and
 * GameTests share one JVM too. A static map that is only filled at runtime therefore carries the previous save's
 * entries into the next one unless something clears it. Owners register such a collection where it is declared:
 *
 * <pre>{@code private static final Map<UUID, Pending> PENDING = ServerScopedState.track("Owner.PENDING", new HashMap<>());}</pre>
 *
 * <p>The field keeps its declared type, so callers and reflective tests are unaffected. Every registered collection
 * is cleared once the server has stopped, after the owners' own stop handlers (which may still read it) have run.
 * Owners may keep clearing their collections at other moments too; this is only the guaranteed last reset.
 *
 * <p>Registration happens when the owning class initializes, so a class that never loaded has nothing to clear.
 */
@EventBusSubscriber(modid = StardewCraft.MODID)
public final class ServerScopedState {
    private static final Registry SERVER = new Registry();

    private ServerScopedState() {
    }

    public static <M extends Map<?, ?>> M track(String owner, M state) {
        return SERVER.track(owner, state);
    }

    public static <C extends Collection<?>> C track(String owner, C state) {
        return SERVER.track(owner, state);
    }

    /**
     * Server-scoped state that is not one plain collection, such as collections other objects hold aliases to.
     * The reset runs with the collections, after the owners' own stop handlers, and must not touch the world.
     */
    public static void onStop(String owner, Runnable reset) {
        SERVER.onStop(owner, reset);
    }

    /** Owners registered so far, in registration order. */
    public static java.util.List<String> owners() {
        return SERVER.owners();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onServerStopped(ServerStoppedEvent event) {
        SERVER.clearAll();
    }

    /** One set of registered collections; the server-wide instance above, or a private one in tests. */
    public static final class Registry {
        private final Map<String, Object> entries = new LinkedHashMap<>();

        public synchronized <M extends Map<?, ?>> M track(String owner, M state) {
            register(owner, state);
            return state;
        }

        public synchronized <C extends Collection<?>> C track(String owner, C state) {
            register(owner, state);
            return state;
        }

        public synchronized void onStop(String owner, Runnable reset) {
            register(owner, reset);
        }

        private void register(String owner, Object state) {
            if (owner == null || owner.isBlank() || state == null)
                throw new IllegalArgumentException("Server-scoped state needs an owner and a collection or reset");
            Object previous = entries.putIfAbsent(owner, state);
            if (previous != null && previous != state)
                throw new IllegalStateException("Server-scoped state registered twice: " + owner);
        }

        public synchronized java.util.List<String> owners() {
            return java.util.List.copyOf(entries.keySet());
        }

        public synchronized void clearAll() {
            for (Object state : entries.values()) {
                if (state instanceof Map<?, ?> map) map.clear();
                else if (state instanceof Runnable reset) reset.run();
                else ((Collection<?>) state).clear();
            }
        }

        public synchronized int size(String owner) {
            Object state = entries.get(owner);
            if (state instanceof Map<?, ?> map) return map.size();
            return state instanceof Collection<?> collection ? collection.size() : -1;
        }
    }
}
