package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.ElfBladeHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.ElfHitBurst;
import com.stardew.craft.client.weapon.glow.ElfLeafFx;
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
 * Hits and the leaves of the elf blade. Presentation only: the server owns the leaves, decides every
 * hit and every mark. Blade hits break dew ({@link ElfHitBurst}); the leaves themselves are
 * {@link ElfLeafFx}'s; their marks are {@link ElfBladeMarkRenderer}'s.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class ElfBladeVisuals {
    @Nullable private static ClientLevel activeLevel;

    private ElfBladeVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** The summon: the blade is raised and pushed, and the leaves leave it. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) ElfBladeHands.skill(payload.skillId());
        ElfLeafFx.cast(payload.casterEntityId(), now(mc));
        Vec3 p = new Vec3(payload.originX(), payload.originY() + 1, payload.originZ());
        if (mc.player.distanceToSqr(p) > 48 * 48) return;
        mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6f, 1.25f, false);
        mc.level.playLocalSound(p.x, p.y, p.z, SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.PLAYERS, 0.3f, 1.6f, false);
    }

    /** A confirmed hit: a prick or flick of the blade, or one of its leaves. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        boolean leaf = payload.kind() == MeleeImpactPayload.Kind.ELF_LEAF;
        double now = now(mc);
        if (leaf) ElfLeafFx.leafHit(point, now);
        else ThirdPersonBlade.hit(payload.casterId());
        ElfBladeHands.Contact contact = own && !leaf ? ElfBladeHands.contact("", payload.critical()) : null;
        ElfHitBurst.Kind kind = leaf ? ElfHitBurst.Kind.LEAF
                : contact != null && contact.clip().startsWith("prick") ? ElfHitBurst.Kind.STAB : ElfHitBurst.Kind.CUT;
        double at = now + (contact == null ? 0 : contact.delay());
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        if (leaf) {
            // A leaf comes from its caster: the dew flies on the way it was going.
            Entity caster = mc.level.getEntity(payload.casterId());
            if (caster != null) {
                Vec3 d = point.subtract(caster.getEyePosition());
                if (d.lengthSqr() > 1.0E-6) cut = new Vector3f((float) d.x, (float) d.y, (float) d.z).normalize();
            }
        }
        ElfHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId(), own && !leaf, payload.critical(), false, kind);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null) return;
        boolean effects = Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get();
        float partial = event.getPartialTick();
        double now = (mc.level.getGameTime() + partial) * 50.0;
        var buffers = mc.renderBuffers().bufferSource();
        var camera = event.getCamera();
        // The leaves are drawn even with effects off; only their light and fireflies go.
        ElfLeafFx.render(event.getPoseStack(), buffers, camera, mc.level, now, partial, effects);
        if (effects) ElfHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, ElfBladeHands.drawsHand());
    }

    /** The leaf marks on targets, drawn after the entities. */
    @SubscribeEvent
    public static void marks(RenderLevelStageEvent event) {
        ElfBladeMarkRenderer.onRenderLevel(event);
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        ElfLeafFx.clear();
        ElfHitBurst.clear();
    }
}
