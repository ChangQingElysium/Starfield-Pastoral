package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.combat.network.ForestBlessingPayload;
import com.stardew.craft.combat.network.ForestBlessingPayload.Phase;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import static com.stardew.craft.client.weapon.MeleeWeaponVisuals.*;

/** A quiet blessing silhouette; bright healing pulses come only from actual server healing. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class GroveWeaponVisuals {
    private static final Map<Integer, ForestBlessingPayload> FIELDS = new HashMap<>();
    private static final Map<Integer, Long> SEEN = new HashMap<>();
    private static final List<ForestBlessingPayload> HEALS = new ArrayList<>();
    private static ClientLevel activeLevel;
    private GroveWeaponVisuals() {}
    public static boolean isAction(String id) {
        return FOREST_READY.equals(id) || FOREST_RELEASE.equals(id) || ELF_CAST.equals(id) || ELF_SWING.equals(id);
    }
    public static void start(WeaponSkillAnimPayload p) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || FOREST_READY.equals(p.skillId())) return;
        Vec3 point = new Vec3(p.originX(), p.originY() + 0.8, p.originZ());
        if (mc.player.distanceToSqr(point) > 48 * 48) return;
        mc.level.playLocalSound(point.x, point.y, point.z,
                FOREST_RELEASE.equals(p.skillId()) ? SoundEvents.PLAYER_ATTACK_SWEEP : SoundEvents.AZALEA_LEAVES_PLACE,
                SoundSource.PLAYERS, 0.4f, FOREST_RELEASE.equals(p.skillId()) ? 0.9f : 1.35f, false);
    }
    static boolean newer(long incoming, Long seen) { return seen == null || incoming > seen; }
    static boolean matches(long incoming, ForestBlessingPayload field) { return field != null && field.castTick() == incoming; }
    static float fade(float age, int duration) {
        if (duration <= 0 || age < 0 || age >= duration) return 0;
        float f = 1 - age / duration; return f * f;
    }
    public static void phase(ForestBlessingPayload p) {
        var mc = Minecraft.getInstance(); ensureLevel(mc.level);
        if (mc.level == null) return;
        var field = FIELDS.get(p.casterId());
        boolean local = mc.player != null && mc.player.getId() == p.casterId();
        if (p.phase() == Phase.END) {
            if (matches(p.castTick(), field)) {
                FIELDS.remove(p.casterId());
                if (local) ForestBlessingClientState.clear();
            }
            // Matched on the cast, not on the field: the tick may already have pruned a field that ran its time.
            ForestSwordVisuals.blessing(p.casterId(), p.castTick(), ForestSwordVisuals.ForestBlessingPhase.END, false, 0);
            SEEN.merge(p.casterId(), p.castTick(), Math::max);
            return;
        }
        if (p.phase() == Phase.START) {
            if (!newer(p.castTick(), SEEN.get(p.casterId())) || mc.level.getGameTime() >= p.tick() + p.duration()) return;
            if (FIELDS.size() >= 64) FIELDS.remove(FIELDS.keySet().iterator().next());
            FIELDS.put(p.casterId(), p); SEEN.put(p.casterId(), p.castTick());
            if (local) ForestBlessingClientState.start(p.tick(), p.duration());
            ForestSwordVisuals.blessing(p.casterId(), p.castTick(), ForestSwordVisuals.ForestBlessingPhase.START, p.empowered(),
                    (int) Math.max(1, p.tick() + p.duration() - mc.level.getGameTime()));
            return;
        }
        // The client's clock can still be a tick behind the server's stamp: treat that as just now.
        if (!matches(p.castTick(), field) || fade(Math.max(0, mc.level.getGameTime() - p.tick()), p.duration()) <= 0
                || HEALS.stream().anyMatch(h -> h.casterId() == p.casterId() && h.tick() == p.tick())) return;
        if (HEALS.size() >= 48) com.stardew.craft.port.PortJava.removeFirst(HEALS);
        HEALS.add(p);
        // The leaf drawn in, its motes and its sound are the forest sword's own (ForestSkillFx).
        ForestSwordVisuals.blessing(p.casterId(), p.castTick(), ForestSwordVisuals.ForestBlessingPhase.HEAL, p.empowered(), 0);
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance(); ensureLevel(mc.level);
        if (mc.level == null || mc.isPaused()) return;
        long now = mc.level.getGameTime();
        FIELDS.entrySet().removeIf(e -> now >= e.getValue().tick() + e.getValue().duration()
                || !(mc.level.getEntity(e.getKey()) instanceof LivingEntity caster) || !caster.isAlive());
        SEEN.entrySet().removeIf(e -> now - e.getValue() > 200);
        HEALS.removeIf(p -> now >= p.tick() + p.duration());
    }
    private static void ensureLevel(ClientLevel level) {
        if (level == activeLevel) return;
        activeLevel = level; FIELDS.clear(); SEEN.clear(); HEALS.clear(); ForestBlessingClientState.clear();
    }
}
