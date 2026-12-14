package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.DragonCutlassHands;
import com.stardew.craft.client.weapon.glow.BreathFan;
import com.stardew.craft.client.weapon.glow.BreathRibbon;
import com.stardew.craft.client.weapon.glow.CutlassHitBurst;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import com.stardew.craft.combat.skill.handler.DragonBreathThrustSkillHandler;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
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
 * Hits and skills of the dragontooth cutlass. Presentation only: the server decides every hit, the
 * dash and the stacks spent. The thrust's breath is laid in the world from wherever the blade
 * really went, so a dash cut short by a wall leaves a short trail; the judgement's fan opens at the
 * cast with one fang per stack spent. Whoever draws the blade (the first-person hands or
 * {@code ThirdPersonBlade}) feeds both their clock.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class DragonCutlassVisuals {
    private static final float DASH_END_MS = DragonBreathThrustSkillHandler.DASH_DURATION_TICKS * 50f;
    private static final float FAN_RADIUS = 4, FAN_ANGLE = 120, FAN_DROP = 0.85f, FAN_END_MS = 175 + 600;
    private static final Map<Integer, BreathRibbon> RIBBONS = new HashMap<>();
    private static final Map<Integer, BreathFan> FANS = new HashMap<>();
    @Nullable private static ClientLevel activeLevel;
    /** The local player's breath stacks a tick ago, before a judgement spends them. */
    private static int stacksBefore;

    private DragonCutlassVisuals() {}

    /** A skill of the cutlass began for {@code payload}'s caster. */
    public static void start(WeaponSkillAnimPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        boolean judgement = MeleeWeaponVisuals.DRAGON_JUDGEMENT.equals(payload.skillId());
        Vec3 p = new Vec3(payload.originX(), payload.originY() + 0.9, payload.originZ());
        if (mc.player.distanceToSqr(p) > 48 * 48) return;
        mc.level.playLocalSound(p.x, p.y, p.z, judgement ? SoundEvents.PLAYER_ATTACK_SWEEP : SoundEvents.TRIDENT_THROW,
                SoundSource.PLAYERS, judgement ? 0.7f : 0.45f, judgement ? 0.65f : 0.85f, false);
        mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS,
                judgement ? 0.4f : 0.25f, judgement ? 0.6f : 1.0f, false);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        int caster = payload.casterEntityId();
        if (judgement) {
            float[][] sweep = DragonCutlassHands.sweep();
            if (sweep == null) return;
            Entity entity = mc.level.getEntity(caster);
            boolean own = caster == mc.player.getId();
            int stacks = own ? Math.max(stacksBefore, DragonBreathClientState.getStacks(mc.player)) : 15;
            int teeth = Math.max(15, Math.min(20, stacks));
            double waist = (entity == null ? 1.62 : entity.getEyeHeight()) - FAN_DROP;
            Vec3 forward = forward(payload.yaw());
            boolean left = entity instanceof net.minecraft.world.entity.LivingEntity living
                    && living.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT;
            BreathFan prior = FANS.put(caster, new BreathFan(new Vec3(payload.originX(), payload.originY() + waist,
                    payload.originZ()), forward, FAN_RADIUS, FAN_ANGLE, teeth, 6, sweep[0], sweep[1], FAN_END_MS, left));
            if (prior != null) prior.close();
        } else {
            BreathRibbon prior = RIBBONS.put(caster, new BreathRibbon(5, DASH_END_MS,
                    (float) DragonBreathThrustSkillHandler.DASH_DISTANCE));
            if (prior != null) prior.close();
        }
    }

    /** The thrust's blade at clip time {@code t}, in the world. */
    public static void feedThrust(int caster, float t, Vec3 tip, Vec3 dir, double nowMs) {
        BreathRibbon ribbon = RIBBONS.get(caster);
        if (ribbon != null) ribbon.feed(t, tip, dir, nowMs);
    }

    /** The judgement's clip time {@code t}. */
    public static void feedFan(int caster, float t, double nowMs) {
        BreathFan fan = FANS.get(caster);
        if (fan != null) fan.feed(t, nowMs);
    }

    /** A confirmed hit of the cutlass: a basic cut, or a target of the thrust or the judgement. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade.hit(payload.casterId());
        boolean own = payload.casterId() == mc.player.getId();
        boolean thrust = payload.kind() == MeleeImpactPayload.Kind.DRAGON_PIERCE;
        boolean judgement = payload.kind() == MeleeImpactPayload.Kind.DRAGON_JUDGEMENT;
        String clip = thrust ? DragonCutlassHands.THRUST_CLIP : judgement ? DragonCutlassHands.JUDGEMENT_CLIP : "";
        DragonCutlassHands.Contact contact = own ? DragonCutlassHands.contact(clip, payload.critical()) : null;
        double now = (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
        double at = now + (contact == null ? 0 : contact.delay());
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        // The flash lies along the blow as it crossed the screen; for others, a forehand diagonal,
        // the thrust's level stab or the judgement's sweep from right to left.
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : judgement ? new Vector2f(-1, 0)
                : thrust ? new Vector2f(-1, -0.15f).normalize() : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        CutlassHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId(), own, payload.critical(),
                judgement);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.player != null) stacksBefore = DragonBreathClientState.getStacks(mc.player);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        double now = (mc.level.getGameTime() + event.getPartialTick()) * 50.0;
        var buffers = mc.renderBuffers().bufferSource();
        var camera = event.getCamera();
        var pose = event.getPoseStack();
        RIBBONS.values().removeIf(r -> {
            boolean done = r.done(now);
            if (done) r.close();
            return done;
        });
        FANS.values().removeIf(f -> {
            boolean done = f.done(now);
            if (done) f.close();
            return done;
        });
        for (BreathFan fan : FANS.values()) fan.render(pose, buffers, camera, now);
        for (BreathRibbon ribbon : RIBBONS.values()) ribbon.render(pose, buffers, camera, now);
        CutlassHitBurst.renderWorld(pose, buffers, camera, now, DragonCutlassHands.drawsHand());
    }

    /** Horizontal unit facing for a yaw in degrees. */
    static Vec3 forward(float yaw) {
        double angle = Math.toRadians(yaw);
        return new Vec3(-Math.sin(angle), 0, Math.cos(angle));
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        RIBBONS.values().forEach(BreathRibbon::close);
        RIBBONS.clear();
        FANS.values().forEach(BreathFan::close);
        FANS.clear();
        CutlassHitBurst.clear();
        activeLevel = level;
    }
}
