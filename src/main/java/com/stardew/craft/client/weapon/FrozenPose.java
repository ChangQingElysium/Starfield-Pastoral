package com.stardew.craft.client.weapon;

import com.stardew.craft.StardewCraft;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLivingEvent;

/**
 * A frozen entity is drawn as it stood when the ice took it: body, head, swing and idle clock held,
 * whatever its AI still turns. Only the drawing is held; the entity itself is put back right after.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class FrozenPose {
    private record Held(float body, float head, float pitch, float attack, int age) {
        static Held of(LivingEntity e) {
            return new Held(e.yBodyRot, e.yHeadRot, e.getXRot(), e.attackAnim, e.tickCount);
        }
    }

    /** The pose each frozen entity is held in, keyed by id. */
    private static final Map<Integer, Held> HELD = new HashMap<>();
    /** The entity's own values while it is drawn held. */
    private static final Map<Integer, Held> REAL = new HashMap<>();

    private FrozenPose() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void pre(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity e = event.getEntity();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || e.level() != mc.level) return;
        if (!YetiFreezeClientState.isFrozen(e.getId(), mc.level.getGameTime())) {
            HELD.remove(e.getId());
            return;
        }
        if (HELD.size() > 128) HELD.keySet().retainAll(YetiFreezeClientState.all().keySet());
        Held held = HELD.computeIfAbsent(e.getId(), id -> Held.of(e));
        REAL.put(e.getId(), Held.of(e));
        set(e, held);
        e.yBodyRotO = held.body;
        e.yHeadRotO = held.head;
        e.xRotO = held.pitch;
        e.oAttackAnim = held.attack;
    }

    @SubscribeEvent
    public static void post(RenderLivingEvent.Post<?, ?> event) {
        LivingEntity e = event.getEntity();
        Held real = REAL.remove(e.getId());
        if (real != null) set(e, real);
    }

    private static void set(LivingEntity e, Held h) {
        e.yBodyRot = h.body;
        e.yHeadRot = h.head;
        e.setXRot(h.pitch);
        e.attackAnim = h.attack;
        e.tickCount = h.age;
    }
}
