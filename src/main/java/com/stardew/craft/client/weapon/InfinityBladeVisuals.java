package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.InfinityBladeHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.GalaxyShockPost;
import com.stardew.craft.client.weapon.glow.InfinityCollapseFx;
import com.stardew.craft.client.weapon.glow.InfinityDaggerFx;
import com.stardew.craft.client.weapon.glow.InfinityLensPost;
import com.stardew.craft.client.weapon.glow.InfinityEvolveFx;
import com.stardew.craft.client.weapon.glow.InfinityFx;
import com.stardew.craft.client.weapon.glow.InfinityHitBurst;
import com.stardew.craft.combat.network.InfinityPhasePayload;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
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
 * Hits and skills of the infinity blade. Presentation only: the server decides every hit, the dash
 * and when the collapse strikes. Hits are marks of infinity ({@link InfinityHitBurst}); the evolve
 * and the collapse are drawn by {@link InfinityEvolveFx} and {@link InfinityCollapseFx}; the stack
 * tiers by {@link InfinityBladeHands}. Sounds stay with {@link InfinityWeaponVisuals}.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class InfinityBladeVisuals {
    @Nullable private static ClientLevel activeLevel;
    private static List<GalaxyShockPost.Shock> shocks = List.of();

    private InfinityBladeVisuals() {}

    private static double now() {
        var mc = Minecraft.getInstance();
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** A skill animation of the blade began for {@code payload}'s caster. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        if (!MeleeWeaponVisuals.INFINITY_RELEASE.equals(payload.skillId())) {
            ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
            if (payload.casterEntityId() == mc.player.getId()) InfinityBladeHands.skill(payload.skillId());
        }
        InfinityWeaponVisuals.start(payload);
    }

    /** A stage of a blade skill from the server: the evolve and the collapse start and end here. */
    static void phase(InfinityPhasePayload p) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        boolean own = p.casterId() == mc.player.getId();
        Entity caster = mc.level.getEntity(p.casterId());
        switch (p.phase()) {
            case EVOLVE -> {
                if (caster != null && caster.distanceToSqr(mc.player) < 64 * 64) InfinityEvolveFx.begin(caster, now(), p.evolved(), own);
            }
            case COLLAPSE -> {
                Vec3 eye = caster != null ? caster.getEyePosition() : p.from().add(0, 1.6, 2);
                int stacks = own ? SingularityClientState.recentStacks(3000) : 0;
                float yaw = caster != null ? caster.getYRot() : 0;
                InfinityCollapseFx.begin(p.casterId(), Math.min(now(), p.castTick() * 50.0), p.from(), eye, yaw, stacks, own);
            }
            case FINISH -> InfinityCollapseFx.finale(p.casterId());
            default -> {}
        }
    }

    /** A confirmed hit of the blade: a basic cut, or one of its skills'. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        ThirdPersonBlade.hit(payload.casterId());
        boolean skill = payload.kind() != MeleeImpactPayload.Kind.SWORD;
        String clip = payload.kind() == MeleeImpactPayload.Kind.INFINITY_EVOLVE ? InfinityBladeHands.EVOLVE_CLIP
                : payload.kind() == MeleeImpactPayload.Kind.INFINITY_COLLAPSE ? InfinityBladeHands.COLLAPSE_CLIP : "";
        boolean own = payload.casterId() == mc.player.getId();
        InfinityBladeHands.Contact contact = own && payload.kind() != MeleeImpactPayload.Kind.INFINITY_RIFT
                ? InfinityBladeHands.contact(clip, payload.critical()) : null;
        if (own && !skill) InfinityBladeHands.hit(point);
        double at = now() + (contact == null ? 0 : contact.delay());
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        InfinityHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId(), own, payload.critical(), skill);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        boolean shock = event.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES && !shock) return;
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        double now = (mc.level.getGameTime() + event.getPartialTick()) * 50.0;
        Camera camera = event.getCamera();
        if (shock) {
            if (Config.ENABLE_WEAPON_POST_EFFECTS.get() && !shocks.isEmpty())
                GalaxyShockPost.render(camera, new org.joml.Matrix4f(event.getPoseStack().last().pose()), event.getProjectionMatrix(), shocks);
            return;
        }
        var buffers = mc.renderBuffers().bufferSource();
        var m = event.getPoseStack().last().pose();
        Vec3 eye = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        if (Config.ENABLE_WEAPON_POST_EFFECTS.get())
            InfinityLensPost.render(camera, new org.joml.Matrix4f(event.getPoseStack().last().pose()), event.getProjectionMatrix(), InfinityCollapseFx.lenses(now));
        List<GalaxyShockPost.Shock> next = new ArrayList<>();
        InfinityCollapseFx.render(buffers, m, eye, right, up, now, next);
        int self = mc.player == null ? -1 : mc.player.getId();
        InfinityEvolveFx.render(buffers, m, eye, right, up, now,
                (id, start) -> {
                    Float t = id == self ? InfinityBladeHands.clipTime(InfinityBladeHands.EVOLVE_CLIP, now) : null;
                    return t != null ? t : (float) (now - start);
                },
                id -> view(id, camera),
                next);
        InfinityDaggerFx.render(buffers, m, eye, right, up, now, event.getPartialTick(), next);
        next.sort((a, b) -> Float.compare(a.age(), b.age()));
        shocks = next;
        InfinityHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, InfinityBladeHands.drawsHand());
    }

    /** How a caster's view maps to the world: the local player's own camera in first person, else a level view from the eyes. */
    @Nullable
    private static InfinityEvolveFx.View view(int casterId, Camera camera) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        Entity caster = mc.level.getEntity(casterId);
        if (caster == null) return null;
        boolean own = mc.player != null && casterId == mc.player.getId() && InfinityBladeHands.drawsHand();
        Vec3 eye = own ? camera.getPosition() : caster.getEyePosition(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
        Vector3f r, u, b;
        if (own) {
            r = new Vector3f(camera.getLeftVector()).negate();
            u = new Vector3f(camera.getUpVector());
            b = new Vector3f(camera.getLookVector()).negate();
        } else {
            double a = Math.toRadians(caster.getYRot());
            Vector3f f = new Vector3f((float) -Math.sin(a), 0, (float) Math.cos(a));
            r = new Vector3f(-f.z, 0, f.x);
            u = new Vector3f(0, 1, 0);
            b = new Vector3f(f).negate();
        }
        Vector3f rr = r, uu = u, bb = b;
        return new InfinityEvolveFx.View() {
            @Override
            public Vec3 tip(float t) {
                if (!own) return null;
                Vector3f v = InfinityBladeHands.viewTip(InfinityBladeHands.EVOLVE_CLIP, t, 0.14f);
                return v == null ? null : at(v.x, v.y, v.z);
            }

            @Override
            public Vec3 at(float x, float y, float z) {
                return eye.add(rr.x * x + uu.x * y + bb.x * z, rr.y * x + uu.y * y + bb.y * z, rr.z * x + uu.z * y + bb.z * z);
            }
        };
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        InfinityCollapseFx.clear();
        InfinityDaggerFx.clear();
        InfinityEvolveFx.clear();
        InfinityHitBurst.clear();
        InfinityFx.reload();
        com.stardew.craft.client.weapon.glow.FxMesh.reloadAll();
        com.stardew.craft.client.weapon.glow.InfinityDaggerFx.reload();
        shocks = List.of();
    }
}
