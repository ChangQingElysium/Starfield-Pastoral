package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.WoodenBladeHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.TimberHitBurst;
import com.stardew.craft.client.weapon.glow.TimberSkillFx;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Hits and the tree blessing of the wooden blade. Presentation only: the server decides the shelter and the hit.
 * Hits are {@link TimberHitBurst}'s; the sapling at the target and the buds on the blade are {@link TimberSkillFx}'s.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class WoodenBladeVisuals {
    @Nullable private static ClientLevel activeLevel;

    private WoodenBladeVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** The blessing is cast: the clip, the shelter and its sounds. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) WoodenBladeHands.skill(payload.skillId());
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var caster = mc.level.getEntity(payload.casterEntityId());
        if (caster != null) TimberSkillFx.bless(mc.level, caster, now(mc));
    }

    /** A confirmed hit: a blade hit or the riposte. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        double now = now(mc);
        TimberHitBurst.Kind board = payload.kind() == MeleeImpactPayload.Kind.WOOD_BLESS ? TimberHitBurst.Kind.BLESS : TimberHitBurst.Kind.CUT;
        if (board == TimberHitBurst.Kind.CUT) ThirdPersonBlade.hit(payload.casterId());
        WoodenBladeHands.Contact contact = own ? WoodenBladeHands.contact(board == TimberHitBurst.Kind.BLESS ? WoodenBladeHands.BLESSING : "",
                payload.critical()) : null;
        double at = now + (contact != null ? contact.delay() : 0);
        // a blunt wooden knock; a crit cracks
        mc.level.playLocalSound(point.x, point.y, point.z, net.minecraft.sounds.SoundEvents.WOOD_HIT, net.minecraft.sounds.SoundSource.PLAYERS,
                0.9f, 0.75f, false);
        if (payload.critical()) mc.level.playLocalSound(point.x, point.y, point.z, net.minecraft.sounds.SoundEvents.WOOD_BREAK,
                net.minecraft.sounds.SoundSource.PLAYERS, 0.7f, 1.2f, false);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        if (board == TimberHitBurst.Kind.BLESS) {
            var target = mc.level.getEntity(payload.targetId());
            var caster = mc.level.getEntity(payload.casterId());
            if (target != null && caster != null) TimberSkillFx.blow(mc.level, target, caster, at);
        }
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        TimberHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId() + board.ordinal() * 7,
                own && board == TimberHitBurst.Kind.CUT, payload.critical(), board);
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
        TimberSkillFx.render(event.getPoseStack(), buffers, camera, mc.level, now, partial);
        TimberHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, WoodenBladeHands.drawsHand());
    }

    /** Third person, while a clip plays: the buds on the held blade ({@code item} is the item space as drawn). */
    public static void blade(Matrix4f item, net.minecraft.world.entity.Entity holder, net.minecraft.client.renderer.MultiBufferSource buffers) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        double age = TimberSkillFx.budAge(holder.getId(), now(mc));
        if (age >= 0) TimberSkillFx.buds(buffers, item, new Matrix4f(), age);
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        TimberSkillFx.clear();
        TimberHitBurst.clear();
    }
}
