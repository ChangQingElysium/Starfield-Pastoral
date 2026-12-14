package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.MeowmereHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.MeowFx;
import com.stardew.craft.client.weapon.glow.MeowHitBurst;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import com.stardew.craft.entity.projectile.MeowmereProjectileEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * The meowmere's shots, symphony and hits. Presentation only: the server owns the cats, where they fly, what they hit
 * and how they bounce. The cats themselves (a 3D cat, its ribbon and everything round it) are {@link MeowFx}'s; the
 * hit boards are {@link MeowHitBurst}'s; the projectile renderer draws nothing of its own.
 *
 * <p>Where a cat is drawn can be off its real path for its first ticks: in one's own first person a shot comes out of
 * the blade tip, and a symphony cat waits inside the big cat until it breaks and then comes off the break point; either
 * eases onto its real path over {@link #EMERGE_TICKS}.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class MeowmereVisuals {
    private static final float EMERGE_TICKS = 5;
    @Nullable private static ClientLevel activeLevel;
    /** Cats drawn off their path: where they really were when first seen. */
    private static final Map<Integer, Vec3> SPAWN = new HashMap<>();
    /** Those cats: the age, in ticks, at which each was let go and began to ease out. */
    private static final Map<Integer, Float> RELEASE = new HashMap<>();
    /** Those cats: the point they come off (the break point, or null for the blade tip). */
    private static final Map<Integer, Vec3> FROM = new HashMap<>();

    private MeowmereVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** A shot or the symphony began. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || !MeowmereHands.isSkillId(payload.skillId())) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        boolean own = payload.casterEntityId() == mc.player.getId();
        if (own) MeowmereHands.skill(payload.skillId());
        if (!MeowmereHands.SYMPHONY.equals(payload.skillId())) return;
        Entity caster = mc.level.getEntity(payload.casterEntityId());
        if (caster == null) return;
        boolean fp = own && mc.options.getCameraType().isFirstPerson();
        MeowFx.symphony(caster.getId(), caster.getEyePosition(), caster.getLookAngle(), fp, now(mc));
    }

    /** A blade hit: the cat's swipe. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        double now = now(mc);
        ThirdPersonBlade.hit(payload.casterId());
        MeowmereHands.Contact contact = own ? MeowmereHands.contact("", payload.critical()) : null;
        double at = now + (contact != null ? contact.delay() : 0);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        MeowHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId(), own, payload.critical(), MeowHitBurst.Kind.CLAW);
        if (payload.critical()) {
            Vec3 along = new Vec3(cut.x, cut.y, cut.z);
            MeowFx.clawShards(point, along.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : along, payload.gameTick() * 31L + payload.targetId(), at);
        }
    }

    /** A cat hit: it pounces, a prism star with a paw print at its heart. */
    static void projectileHit(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        double now = now(mc);
        long seed = payload.gameTick() * 31 + payload.targetId();
        MeowHitBurst.spawn(point, now, new Vector3f(1, 0, 0), seed, false, payload.critical(), MeowHitBurst.Kind.POUNCE);
        MeowFx.hit(point, now);
    }

    private static float emergence(int id, float age) {
        Float from = RELEASE.get(id);
        if (from == null) return 1;
        float k = Math.max(0, Math.min(1, (age - from) / EMERGE_TICKS));
        return 1 - (1 - k) * (1 - k);
    }

    /** Where the drawn path is off the real one at {@code age} ticks. */
    private static Vec3 shift(MeowmereProjectileEntity cat, float age) {
        Vec3 spawn = SPAWN.get(cat.getId());
        if (spawn == null) return Vec3.ZERO;
        float k = emergence(cat.getId(), age);
        if (k >= 1) return Vec3.ZERO;
        Vec3 from = FROM.get(cat.getId());
        if (from == null) from = tipWorld();
        if (from == null) return Vec3.ZERO;
        return from.subtract(spawn).scale(1 - k);
    }

    @Nullable
    private static Vec3 tipWorld() {
        var mc = Minecraft.getInstance();
        if (!mc.options.getCameraType().isFirstPerson()) return null;
        Vector3f tip = MeowmereHands.tipView(now(mc));
        if (tip == null) return null;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f r = new Vector3f(camera.getLeftVector()).negate(), u = new Vector3f(camera.getUpVector()), f = camera.getLookVector();
        return camera.getPosition().add(r.x * tip.x + u.x * tip.y - f.x * tip.z, r.y * tip.x + u.y * tip.y - f.y * tip.z,
                r.z * tip.x + u.z * tip.y - f.z * tip.z);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        boolean full = Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get();
        MeowFx.setFull(full);
        float partial = event.getPartialTick();
        double now = (mc.level.getGameTime() + partial) * 50.0;
        var camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        boolean fp = mc.options.getCameraType().isFirstPerson();
        Set<Integer> seen = new HashSet<>();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof MeowmereProjectileEntity cat) || cat.isRemoved()) continue;
            Vec3 head = cat.getPosition(partial);
            if (head.distanceToSqr(cam) > 48 * 48) continue;
            seen.add(cat.getId());
            Entity owner = cat.getOwner();
            Vec3 eye = mc.player.getEyePosition();
            boolean own = owner == mc.player || (owner == null && cat.tickCount <= 2 && cat.position().distanceToSqr(eye) < 2.25);
            int ownerId = own ? mc.player.getId() : owner == null ? -1 : owner.getId();
            float age = cat.tickCount + partial;
            boolean fresh = MeowFx.known(cat.getId()) == null;
            if (fresh && full && cat.tickCount < 3 && !SPAWN.containsKey(cat.getId())) {
                Vec3 split = MeowFx.splitPoint(ownerId, now);
                if (split != null) {
                    SPAWN.put(cat.getId(), cat.position());
                    FROM.put(cat.getId(), split);
                } else if (own && fp) {
                    SPAWN.put(cat.getId(), eye.add(0, -0.1, 0));
                }
            }
            if (fresh && SPAWN.containsKey(cat.getId()) && !RELEASE.containsKey(cat.getId())) {
                // A symphony cat waits inside the big cat until it breaks; a shot waits for the blade's push
                if (MeowFx.holding(ownerId, now)) continue;
                if (!FROM.containsKey(cat.getId()) && !MeowmereHands.released() && age < 3) continue;
                RELEASE.put(cat.getId(), age);
            }
            Vec3 drawn = head.add(shift(cat, age));
            MeowFx.Cat c = MeowFx.cat(cat.getId(), ownerId, drawn, cat.getDeltaMovement(), now);
            MeowFx.bounce(c, cat.getBounceCount(), cat.position(), cat.getDeltaMovement(), now);
            // The ribbon: the head, then the trail newest first, each point eased as it was when it was laid
            List<Vec3> pts = new ArrayList<>();
            List<Float> tex = new ArrayList<>();
            var trail = new ArrayList<>(cat.getTrailPoints());
            float headTex = 0;
            if (!trail.isEmpty()) {
                var last = com.stardew.craft.port.PortJava.getLast(trail);
                headTex = last.texcoord + (float) last.position.distanceTo(head);
            }
            pts.add(drawn);
            tex.add(headTex);
            for (int i = trail.size() - 1; i >= 0; i--) {
                var tp = trail.get(i);
                if (tp.age < 1) continue;
                pts.add(tp.position.add(shift(cat, age - tp.age)));
                tex.add(tp.texcoord);
            }
            MeowFx.ribbon(c, pts, tex);
        }
        MeowFx.sweep(seen, now);
        SPAWN.keySet().retainAll(seen);
        RELEASE.keySet().retainAll(seen);
        FROM.keySet().retainAll(seen);
        var buffers = mc.renderBuffers().bufferSource();
        MeowFx.render(event.getPoseStack(), buffers, camera, now);
        if (full) MeowHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, MeowmereHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        MeowFx.clear();
        MeowHitBurst.clear();
        SPAWN.clear();
        RELEASE.clear();
        FROM.clear();
    }
}
