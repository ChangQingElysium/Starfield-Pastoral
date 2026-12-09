package com.stardew.craft.client.weapon;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Who the server has frozen, and since and until when. An entry is kept a few ticks past its end
 * so the ice can be seen to break.
 */
public final class YetiFreezeClientState {
    /** Ticks an ended freeze is still remembered, for the shatter. */
    public static final int LINGER_TICKS = 8;

    /** Game ticks the freeze began and ends. */
    public record Freeze(long start, long end) {}

    private static final Map<Integer, Freeze> FROZEN = new ConcurrentHashMap<>();
    /** When a dragontooth shiv stab last landed on each entity: a freeze it starts is the dragon's. */
    private static final Map<Integer, Long> DRAGON = new ConcurrentHashMap<>();
    /** Entities whose freeze an infinity dagger backstab started: time stops round them, no ice. */
    private static final Map<Integer, Long> INFINITY = new ConcurrentHashMap<>();
    /** How far apart, in ticks, the stab and the start of the freeze it caused may arrive. */
    private static final int DRAGON_WINDOW = 4;
    private static ClientLevel activeLevel;

    private YetiFreezeClientState() {}

    public static void apply(int entityId, int durationTicks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        ensureLevel(mc.level);
        long now = mc.level.getGameTime();
        Freeze prior = FROZEN.get(entityId);
        // A freeze that is still on keeps its start, so the ice does not grow again.
        long start = prior != null && now < prior.end ? prior.start : now;
        FROZEN.put(entityId, new Freeze(start, now + Math.max(0, durationTicks)));
    }

    /** A dragontooth shiv stab landed on {@code entityId}: the freeze it causes shows the fang, not ice. */
    public static void markDragon(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        ensureLevel(mc.level);
        DRAGON.put(entityId, mc.level.getGameTime());
    }

    /** An infinity dagger backstab landed on {@code entityId}: the freeze it causes is drawn as stopped time, not ice. */
    public static void markInfinity(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        ensureLevel(mc.level);
        INFINITY.put(entityId, mc.level.getGameTime());
    }

    /** True when {@code entityId}'s freeze was started by an infinity dagger backstab. */
    public static boolean isInfinity(int entityId) {
        Freeze freeze = FROZEN.get(entityId);
        Long stab = INFINITY.get(entityId);
        return freeze != null && stab != null && Math.abs(stab - freeze.start) <= DRAGON_WINDOW;
    }

    /** True when {@code entityId}'s freeze was started by a shiv stab. */
    public static boolean isDragon(int entityId) {
        Freeze freeze = FROZEN.get(entityId);
        Long stab = DRAGON.get(entityId);
        return freeze != null && stab != null && Math.abs(stab - freeze.start) <= DRAGON_WINDOW;
    }

    public static boolean isFrozen(int entityId, long nowTick) {
        Freeze freeze = FROZEN.get(entityId);
        return freeze != null && nowTick >= freeze.start && nowTick < freeze.end;
    }

    /** Every freeze on, or ended less than {@link #LINGER_TICKS} ago. */
    public static Map<Integer, Freeze> all() {
        ensureLevel(Minecraft.getInstance().level);
        return Map.copyOf(FROZEN);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null) return;
        long now = mc.level.getGameTime();
        FROZEN.values().removeIf(freeze -> now >= freeze.end + LINGER_TICKS);
        DRAGON.entrySet().removeIf(e -> now > e.getValue() + 200 && !FROZEN.containsKey(e.getKey()));
        INFINITY.entrySet().removeIf(e -> now > e.getValue() + 200 && !FROZEN.containsKey(e.getKey()));
    }

    private static void ensureLevel(ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        FROZEN.clear();
        DRAGON.clear();
        INFINITY.clear();
    }
}
