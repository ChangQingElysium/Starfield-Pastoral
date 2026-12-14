package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.ShadowDaggerHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.EclipseHitBurst;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * The shadow dagger's hits and its shadow execute. Presentation only: the server owns the target, the damage and
 * whether the execute lands. The swing is {@link ShadowDaggerHands}'; the eclipses are {@link EclipseHitBurst}'s. The
 * execute's bonus hit ({@code SHADOW_FINISH}) comes in the same tick as the stab ({@code SHADOW_EXECUTE}), in either
 * order; whichever comes second turns the stab's eclipse total.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class ShadowDaggerVisuals {
    private record Key(int target, long tick) {}

    @Nullable private static ClientLevel activeLevel;
    /** Stabs whose eclipse stands behind their target, and finishes that came before their stab, by target and tick. */
    private static final Map<Key, Vec3> ECLIPSES = new HashMap<>();
    private static final Map<Key, Boolean> EARLY_FINISH = new HashMap<>();

    private ShadowDaggerVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || !ShadowDaggerHands.isSkillId(payload.skillId())) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) ShadowDaggerHands.skill(payload.skillId());
    }

    /** Where the eclipse stands: behind the target's upper body as seen from here, so the target is in front of it. */
    private static Vec3 behind(Minecraft mc, int targetId, Vec3 fallback) {
        Entity target = mc.level == null ? null : mc.level.getEntity(targetId);
        Vec3 mid = target == null ? fallback : target.position().add(0, target.getBbHeight() * 0.62, 0);
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        Vec3 away = new Vec3(mid.x - eye.x, 0, mid.z - eye.z);
        if (away.lengthSqr() < 1e-4) return mid;
        double back = (target == null ? 0.3 : target.getBbWidth() * 0.5) + 0.15;
        return mid.add(away.normalize().scale(back));
    }

    /** A confirmed hit: a blade hit, the execute's stab, or its bonus hit. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        ThirdPersonBlade.hit(payload.casterId());
        boolean fx = Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get();
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Key key = new Key(payload.targetId(), payload.gameTick());
        long seed = payload.gameTick() * 31 + payload.targetId();
        switch (payload.kind()) {
            case SHADOW_EXECUTE -> {
                Vec3 at = behind(mc, payload.targetId(), point);
                ECLIPSES.put(key, at);
                // The dark disc comes in from the blade's side
                Vector3f from = new Vector3f(right).mul(0.95f).add(new Vector3f(up).mul(0.3f)).normalize();
                if (fx) EclipseHitBurst.spawn(at, now(mc), from, seed, false, EclipseHitBurst.Kind.ECLIPSE);
                if (EARLY_FINISH.remove(key) != null) total(mc, at);
                else mc.level.playLocalSound(at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.7f, 0.6f, false);
            }
            case SHADOW_FINISH -> {
                Vec3 at = ECLIPSES.get(key);
                if (at != null) total(mc, at);
                else EARLY_FINISH.put(key, true);
            }
            default -> {
                ShadowDaggerHands.Contact contact = own ? ShadowDaggerHands.contact("", payload.critical()) : null;
                double when = now(mc) + (contact != null ? contact.delay() : 0);
                if (!fx) return;
                Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, -0.6f);
                Vector3f cut = new Vector3f(right).mul(screen.x).add(new Vector3f(up).mul(screen.y)).normalize();
                EclipseHitBurst.spawn(point, when, cut, seed, own,
                        payload.critical() ? EclipseHitBurst.Kind.CRIT : EclipseHitBurst.Kind.HIT);
            }
        }
    }

    /** Totality: the light goes out. */
    private static void total(Minecraft mc, Vec3 at) {
        EclipseHitBurst.execute(at, 1.5);
        if (mc.level == null) return;
        mc.level.playLocalSound(at.x, at.y, at.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.8f, 1.5f, false);
        mc.level.playLocalSound(at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 0.5f, false);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null) return;
        long now = mc.level.getGameTime();
        ECLIPSES.keySet().removeIf(k -> now - k.tick > 20);
        EARLY_FINISH.keySet().removeIf(k -> now - k.tick > 20);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        float partial = event.getPartialTick();
        double now = (mc.level.getGameTime() + partial) * 50.0;
        EclipseHitBurst.renderWorld(event.getPoseStack(), mc.renderBuffers().bufferSource(), event.getCamera(), now, ShadowDaggerHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        EclipseHitBurst.clear();
        ECLIPSES.clear();
        EARLY_FINISH.clear();
    }
}
