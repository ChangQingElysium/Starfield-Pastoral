package com.stardew.craft.client.weapon;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.particles.ParticleTypes;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class InfinityDaggerMarkClientState {

    private record MarkData(long endTick, int durationTicks) {}

    private static final Map<Integer, MarkData> MARKS = new ConcurrentHashMap<>();

    private static net.minecraft.client.multiplayer.ClientLevel activeLevel;
    public static java.util.Set<Integer> markedEntityIds() {
        ensureLevel();
        return java.util.Set.copyOf(MARKS.keySet());
    }
    private static void ensureLevel() {
        var level = Minecraft.getInstance().level;
        if (level == activeLevel) return;
        activeLevel = level; MARKS.clear();
    }

    private InfinityDaggerMarkClientState() {}

    @SuppressWarnings("null")
    public static void apply(int entityId, int durationTicks) {
        ensureLevel();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        var level = mc.level;
        int clampedDuration = Math.max(0, durationTicks);
        long nowTick = level.getGameTime();
        com.stardew.craft.client.weapon.glow.InfinityDaggerFx.mark(entityId, clampedDuration, isMarked(entityId, nowTick));
        if (clampedDuration == 0) {
            MARKS.remove(entityId);
            return;
        }
        MARKS.put(entityId, new MarkData(nowTick + clampedDuration, clampedDuration));
    }

    public static boolean isMarked(int entityId, long nowTick) {
        MarkData data = MARKS.get(entityId);
        return data != null && nowTick < data.endTick;
    }

    public static float getRemainingRatio(int entityId, long nowTick) {
        MarkData data = MARKS.get(entityId);
        if (data == null) {
            return 0.0f;
        }
        float remaining = Math.max(0.0f, data.endTick - nowTick);
        return Math.min(1.0f, remaining / Math.max(1.0f, data.durationTicks));
    }

    @SuppressWarnings("null")
    public static void onClientTick(ClientTickEvent.Post event) {
        ensureLevel();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            MARKS.clear();
            return;
        }
        var level = mc.level;
        long nowTick = level.getGameTime();
        Iterator<Map.Entry<Integer, MarkData>> it = MARKS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, MarkData> entry = it.next();
            MarkData data = entry.getValue();
            if (nowTick >= data.endTick) {
                it.remove();
                continue;
            }
            // The mark is drawn by InfinityDaggerFx (a small black hole on an ∞ orbit); this only times it out.
        }
    }
}
