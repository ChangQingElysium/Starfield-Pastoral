package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.DarkSwordHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.DarkSkillFx;
import com.stardew.craft.client.weapon.glow.DarkHitBurst;
import com.stardew.craft.client.weapon.glow.BloodMoonFx;
import com.stardew.craft.client.weapon.glow.GalaxyShockPost;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.BloodForgeEffectPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Hits and skills of the dark sword. Presentation only: the server decides the blood debt, the blood
 * moon, every lifesteal and every hit. Blade hits cut pale and bleed ({@link DarkHitBurst}); the
 * blood states, lifesteal threads and the moon's burst are {@link DarkSkillFx}'s; the blade carries
 * the blood in first person ({@link DarkSwordHands}).
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class DarkSwordVisuals {
    @Nullable private static ClientLevel activeLevel;

    private DarkSwordVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    /** The blood debt's and the blood moon's clips. */
    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) DarkSwordHands.skill(payload.skillId());
    }

    /** The server started or ended a blood state (from {@link BloodForgeVisuals}). */
    public static void state(int caster, boolean active, int durationTicks, boolean moon) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        if (moon) BloodMoonFx.state(mc.level, caster, active, now(mc));
        else DarkSkillFx.state(mc.level, caster, moon, active, durationTicks, now(mc));
    }

    /** The server healed a caster by lifesteal (from {@link BloodForgeVisuals}). */
    public static void recovery(BloodForgeEffectPayload p) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || mc.player.distanceToSqr(p.x(), p.y(), p.z()) > 48 * 48) return;
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        DarkSkillFx.recovery(p.casterId(), new Vec3(p.x(), p.y(), p.z()), now(mc));
    }

    /** A confirmed hit: a basic cut, the blood debt's cut, or the blood moon's burst. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        double now = now(mc);
        var kind = payload.kind();
        DarkHitBurst.Kind board = kind == MeleeImpactPayload.Kind.DARK_DEBT ? DarkHitBurst.Kind.DEBT
                : kind == MeleeImpactPayload.Kind.DARK_BURST ? DarkHitBurst.Kind.BURST : DarkHitBurst.Kind.CUT;
        DarkSwordHands.Contact contact = null;
        double at = now;
        if (board == DarkHitBurst.Kind.CUT) {
            ThirdPersonBlade.hit(payload.casterId());
            contact = own ? DarkSwordHands.contact("", payload.critical()) : null;
            at = now + (contact != null ? contact.delay() : 0);
        } else if (board == DarkHitBurst.Kind.DEBT) {
            // The debt's damage lands at the cast; show it with the cut
            contact = own ? DarkSwordHands.contact(DarkSwordHands.DEBT, payload.critical()) : null;
            at = now + (contact != null ? contact.delay() : 0);
        }
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        DarkHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId() + board.ordinal() * 7,
                own && board == DarkHitBurst.Kind.CUT, payload.critical(), board);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        boolean post = event.getStage() == RenderLevelStageEvent.Stage.AFTER_WEATHER;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES && !post) return;
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        float partial = event.getPartialTick();
        double now = (mc.level.getGameTime() + partial) * 50.0;
        if (post) {
            if (Config.ENABLE_WEAPON_POST_EFFECTS.get()) GalaxyShockPost.render(event.getCamera(), new org.joml.Matrix4f(event.getPoseStack().last().pose()),
                    event.getProjectionMatrix(), BloodMoonFx.shocks(now));
            return;
        }
        var buffers = mc.renderBuffers().bufferSource();
        var camera = event.getCamera();
        DarkSkillFx.render(event.getPoseStack(), buffers, camera, mc.level, now, partial);
        BloodMoonFx.render(event.getPoseStack(), buffers, camera, mc.level, now, partial);
        DarkHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, DarkSwordHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        DarkSkillFx.clear();
        BloodMoonFx.clear();
        DarkHitBurst.clear();
    }
}
