package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.SteelSmallswordHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.SteelHitBurst;
import com.stardew.craft.client.weapon.glow.SteelSkillFx;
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
 * Hits and the light counter of the steel smallsword. Presentation only: the server decides the window, the
 * parry and the riposte. Hits are {@link SteelHitBurst}'s; the guard ward, the parry and the touché are
 * {@link SteelSkillFx}'s.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class SteelSmallswordVisuals {
    @Nullable private static ClientLevel activeLevel;

    private SteelSmallswordVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** The guard opens, or the parry is made: the clip, the ward and its sounds. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) SteelSmallswordHands.skill(payload.skillId());
        boolean counter = SteelSmallswordHands.COUNTER.equals(payload.skillId());
        if (!counter) mc.level.playLocalSound(payload.originX(), payload.originY() + 1, payload.originZ(), SoundEvents.ARMOR_EQUIP_CHAIN,
                SoundSource.PLAYERS, 0.5f, 1.5f, false);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        if (counter) SteelSkillFx.parry(mc.level, payload.casterEntityId(), now(mc));
        else SteelSkillFx.guard(payload.casterEntityId(), now(mc));
    }

    /** A confirmed hit: a blade hit or the riposte. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        double now = now(mc);
        SteelHitBurst.Kind board = payload.kind() == MeleeImpactPayload.Kind.LIGHT_COUNTER ? SteelHitBurst.Kind.RIPOSTE : SteelHitBurst.Kind.CUT;
        if (board == SteelHitBurst.Kind.CUT) ThirdPersonBlade.hit(payload.casterId());
        SteelSmallswordHands.Contact contact = own ? SteelSmallswordHands.contact(board == SteelHitBurst.Kind.RIPOSTE ? SteelSmallswordHands.COUNTER : "",
                payload.critical()) : null;
        double at = now + (contact != null ? contact.delay() : 0);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        if (board == SteelHitBurst.Kind.RIPOSTE) SteelSkillFx.riposte(mc.level, point, mc.level.getEntity(payload.casterId()), at);
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        SteelHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId() + board.ordinal() * 7,
                own && board == SteelHitBurst.Kind.CUT, payload.critical(), board);
        if (board == SteelHitBurst.Kind.CUT) {
            // a thin piercing tick; a crit rings as well, and knocks two steel chips loose
            mc.level.playLocalSound(point.x, point.y, point.z, SoundEvents.TRIDENT_HIT, SoundSource.PLAYERS, 0.3f, 1.9f, false);
            if (payload.critical()) {
                mc.level.playLocalSound(point.x, point.y, point.z, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, 0.5f, 2.0f, false);
                SteelSkillFx.hitChips(point, at, (int) (payload.gameTick() * 31 + payload.targetId()));
            }
        }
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
        SteelSkillFx.render(event.getPoseStack(), buffers, camera, mc.level, now, partial);
        SteelHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, SteelSmallswordHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        SteelSkillFx.clear();
        SteelHitBurst.clear();
    }
}
