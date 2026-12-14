package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.ClaymoreHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.ClaymoreGhostFx;
import com.stardew.craft.client.weapon.glow.FoldHitBurst;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Hits and fold-back of the claymore. Presentation only: the server owns both cuts, their targets, when the return
 * comes and the stagger it leaves. The swing is {@link ClaymoreHands}'; the ghost greatsword that sweeps out and folds
 * back is {@link ClaymoreGhostFx}'s; hits, the press and the shavings that keep falling off a staggered target are
 * {@link FoldHitBurst}'s.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class ClaymoreVisuals {
    /** How long the return's stagger lasts on the server, in ms. */
    private static final double STAGGER_MS = 2000;
    @Nullable private static ClientLevel activeLevel;

    private ClaymoreVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** The first cut or the return began. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || !ClaymoreHands.isSkillId(payload.skillId())) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) ClaymoreHands.skill(payload.skillId());
        boolean back = ClaymoreHands.RETURN.equals(payload.skillId());
        mc.level.playLocalSound(payload.originX(), payload.originY() + 0.8, payload.originZ(), SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS, back ? 0.5f : 0.35f, back ? 0.72f : 1.05f, false);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        if (back) ClaymoreGhostFx.back(payload.casterEntityId(), now(mc));
        else ClaymoreGhostFx.out(payload.casterEntityId(), now(mc));
    }

    /** A confirmed hit: a blade hit, the first cut, or the return's press. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        FoldHitBurst.Kind kind = payload.kind() == MeleeImpactPayload.Kind.CLAYMORE_OUT ? FoldHitBurst.Kind.OUT
                : payload.kind() == MeleeImpactPayload.Kind.CLAYMORE_RETURN ? FoldHitBurst.Kind.PRESS : FoldHitBurst.Kind.NOTCH;
        double now = now(mc);
        ThirdPersonBlade.hit(payload.casterId());
        ClaymoreHands.Contact contact = own ? ClaymoreHands.contact(kind == FoldHitBurst.Kind.OUT ? ClaymoreHands.OUT
                : kind == FoldHitBurst.Kind.PRESS ? ClaymoreHands.RETURN : "", payload.critical()) : null;
        double at = now + (contact != null ? contact.delay() : 0);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen()
                : kind == FoldHitBurst.Kind.PRESS ? new Vector2f(-1, -0.1f) : kind == FoldHitBurst.Kind.OUT ? new Vector2f(1, 0.1f) : new Vector2f(-0.7f, -0.7f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        FoldHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId() + kind.ordinal() * 7,
                own, payload.critical(), kind);
        if (kind == FoldHitBurst.Kind.PRESS) {
            Entity target = mc.level.getEntity(payload.targetId());
            if (target != null) {
                AABB box = target.getBoundingBox();
                float half = (float) Math.max(box.getXsize(), box.getZsize()) / 2, h = (float) box.getYsize();
                int id = target.getId();
                FoldHitBurst.stagger(() -> {
                    var lvl = Minecraft.getInstance().level;
                    Entity e = lvl == null ? null : lvl.getEntity(id);
                    if (e == null || !e.isAlive()) return null;
                    float partial = com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false);
                    return e.getPosition(partial).add(0, h * 0.5, 0);
                }, at, half * 0.8f, h * 0.45f, -h * 0.5f, payload.gameTick() * 17L + id);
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
        ClaymoreGhostFx.render(event.getPoseStack(), mc.renderBuffers().bufferSource(), event.getCamera(), mc.level, partial, now);
        FoldHitBurst.renderWorld(event.getPoseStack(), mc.renderBuffers().bufferSource(), event.getCamera(), now, ClaymoreHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        FoldHitBurst.clear();
        ClaymoreGhostFx.clear();
    }
}
