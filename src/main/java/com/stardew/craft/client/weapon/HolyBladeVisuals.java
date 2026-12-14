package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.HolyBladeHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.HolyHitBurst;
import com.stardew.craft.client.weapon.glow.HolySkillFx;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * Hits and the two skills of the holy blade. Presentation only: the server decides every hit, heal,
 * dodge and pulse. Blade hits open a vertical cut of light ({@link HolyHitBurst}); the smite's light
 * sword and the sanctuary's square are {@link HolySkillFx}'s.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class HolyBladeVisuals {
    /** The light sword falls this long when nothing says when the blade comes down. */
    private static final double SMITE_LAND_MS = 120;
    @Nullable private static ClientLevel activeLevel;

    private HolyBladeVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** A skill began: the clip plays; the sanctuary waits for its first pulse to plant the swords. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) HolyBladeHands.skill(payload.skillId());
        Vec3 p = new Vec3(payload.originX(), payload.originY() + 1, payload.originZ());
        if (mc.player.distanceToSqr(p) > 48 * 48) return;
        if (HolyBladeHands.DOMAIN.equals(payload.skillId())) {
            HolySkillFx.domainCast(payload.casterEntityId(), now(mc));
            mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.6f, 1.1f, false);
        } else {
            // The blade raised to the sky, calling the light down
            mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8f, 1.6f, false);
            mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.TRIDENT_RIPTIDE_1, SoundSource.PLAYERS, 0.3f, 1.7f, false);
        }
    }

    /** A sanctuary pulse the server settled. */
    public static void ring(double x, double y, double z, float radius) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || mc.player.distanceToSqr(x, y, z) > 48 * 48) return;
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        HolySkillFx.pulse(mc.level, new Vec3(x, y, z), radius, now(mc));
    }

    /** A confirmed hit of the holy blade: a basic cut, the smite or a sanctuary pulse. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        double now = now(mc);
        Entity target = mc.level.getEntity(payload.targetId());
        var kind = payload.kind();
        HolyHitBurst.Kind board;
        double at;
        HolyBladeHands.Contact contact = null;
        if (kind == MeleeImpactPayload.Kind.HOLY_PULSE) {
            board = HolyHitBurst.Kind.PULSE;
            at = HolySkillFx.pulseLand(payload.casterId(), now);
        } else {
            ThirdPersonBlade.hit(payload.casterId());
            boolean smite = kind == MeleeImpactPayload.Kind.HOLY_SMITE;
            contact = own ? HolyBladeHands.contact(smite ? HolyBladeHands.SMITE : "", payload.critical() || smite) : null;
            board = smite ? HolyHitBurst.Kind.SMITE : HolyHitBurst.Kind.CUT;
            at = now + (contact != null ? contact.delay() : smite ? SMITE_LAND_MS : 0);
        }
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        if (board == HolyHitBurst.Kind.SMITE) HolySkillFx.smite(mc.level, payload.casterId(), target, point, at, now);
        if (board == HolyHitBurst.Kind.PULSE && target != null) HolySkillFx.column(mc.level, target, at);
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : board == HolyHitBurst.Kind.CUT ? new Vector2f(-0.8f, -0.6f)
                : new Vector2f(0, -1);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        HolyHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId(), own && board == HolyHitBurst.Kind.CUT,
                payload.critical(), board);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        float partial = event.getPartialTick();
        double now = (mc.level.getGameTime() + partial) * 50.0;
        var buffers = mc.renderBuffers().bufferSource();
        var camera = event.getCamera();
        HolySkillFx.render(event.getPoseStack(), buffers, camera, mc.level, now, partial);
        HolyHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, HolyBladeHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        HolySkillFx.clear();
        HolyHitBurst.clear();
    }
}
