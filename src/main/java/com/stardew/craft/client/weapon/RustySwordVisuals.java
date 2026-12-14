package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.firstperson.RustySwordHands;
import com.stardew.craft.client.weapon.glow.RustFlakeFx;
import com.stardew.craft.client.weapon.glow.RustHitBurst;
import com.stardew.craft.client.weapon.glow.RustSkillFx;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Hits and the skill of the rusty sword. Presentation only: the server decides the strike and the
 * vulnerability. Hits notch and shed rust ({@link RustHitBurst}); the tetanus strike's rust shackle is
 * {@link RustSkillFx}'s; the flying scales and sparks are {@link RustFlakeFx}'s.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class RustySwordVisuals {
    @Nullable private static ClientLevel activeLevel;

    private RustySwordVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** The tetanus strike's clip, and a dry scrape as the blade is drawn back. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) RustySwordHands.skill(payload.skillId());
        mc.level.playLocalSound(payload.originX(), payload.originY() + 1, payload.originZ(), SoundEvents.GRINDSTONE_USE,
                SoundSource.PLAYERS, 0.25f, 1.6f, false);
    }

    /** A confirmed hit: a blade hit or the tetanus strike. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        double now = now(mc);
        RustHitBurst.Kind board = payload.kind() == MeleeImpactPayload.Kind.RUST_STRIKE ? RustHitBurst.Kind.STRIKE : RustHitBurst.Kind.CUT;
        if (board == RustHitBurst.Kind.CUT) ThirdPersonBlade.hit(payload.casterId());
        RustySwordHands.Contact contact = own ? RustySwordHands.contact(board == RustHitBurst.Kind.STRIKE ? RustySwordHands.STRIKE : "",
                payload.critical()) : null;
        double at = now + (contact != null ? contact.delay() : 0);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        Vec3 cam = camera.getPosition();
        Vector3f toCam = new Vector3f((float) (cam.x - point.x), (float) (cam.y - point.y), (float) (cam.z - point.z)).normalize();
        long seed = payload.gameTick() * 31L + payload.targetId();
        var target = mc.level.getEntity(payload.targetId());
        float floor = target != null ? (float) target.getY() : (float) point.y - 1;
        if (board == RustHitBurst.Kind.STRIKE) {
            // The strike tears the long forked notch, throws scales, a steel chip and sparks, and the shackle grows
            RustHitBurst.spawn(point, at, cut, seed, own, true, RustHitBurst.Kind.CUT);
            RustFlakeFx.strike(point, cut, toCam, floor, at);
            var caster = mc.level.getEntity(payload.casterId());
            if (target != null) RustSkillFx.strike(mc.level, target, caster != null ? caster.getEyePosition() : cam, at);
            if (own) CameraShakeState.kick(0.08f, 3, 0);
            mc.level.playLocalSound(point.x, point.y, point.z, SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.8f, 0.7f, false);
            mc.level.playLocalSound(point.x, point.y, point.z, SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.2f, 0.6f, false);
            mc.level.playLocalSound(point.x, point.y, point.z, SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.35f, 0.75f, false);
            return;
        }
        RustHitBurst.spawn(point, at, cut, seed, own, payload.critical(), board);
        RustFlakeFx.hit(point, cut, toCam, payload.critical(), floor, at);
        // A dull iron knock and a little grit
        mc.level.playLocalSound(point.x, point.y, point.z, SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.5f,
                payload.critical() ? 0.7f : 0.9f, false);
        mc.level.playLocalSound(point.x, point.y, point.z, SoundEvents.SAND_BREAK, SoundSource.PLAYERS, 0.35f, 1.1f, false);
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
        RustSkillFx.render(event.getPoseStack(), buffers, camera, mc.level, now, partial);
        RustFlakeFx.render(event.getPoseStack(), buffers, camera, now);
        RustHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, RustySwordHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        RustSkillFx.clear();
        RustFlakeFx.clear();
        RustHitBurst.clear();
    }
}
