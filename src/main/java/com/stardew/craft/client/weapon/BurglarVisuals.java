package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.BurglarHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.BurglarHitBurst;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.LivingEntity;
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
 * The burglar's shank's hits and its cutpurse. Presentation only: the server owns the target, the damage, the coins
 * and Weak Point. The cutpurse's body is {@link com.stardew.craft.client.weapon.glow.BurglarPurseFx}'s purse, cut in two. The swing is {@link BurglarHands}'; the cuts, the slit, the coins and the Weak Point seam are
 * {@link BurglarHitBurst}'s. The server says when coins were paid ({@code BurglarShankLootPayload}); a target still
 * alive once the slit has closed, eleven ticks after the cutpurse has Weak Point, so it gets the seam.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class BurglarVisuals {
    /** The slit opens when the blade draws out sideways, about 150 ms after the stab lands. */
    private static final double SLIT_DELAY = 150;
    private record Strike(int target, Vec3 point, long tick, double at, boolean own) {}

    @Nullable private static ClientLevel activeLevel;
    @Nullable private static Strike last;
    private static final java.util.List<Strike> PENDING = new java.util.ArrayList<>();

    private BurglarVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || !BurglarHands.isSkillId(payload.skillId())) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) BurglarHands.skill(payload.skillId());
        mc.level.playLocalSound(payload.originX(), payload.originY() + 1, payload.originZ(), SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS, 0.3f, 1.6f, false);
    }

    /** The server paid the coins for a cutpurse kill: the slit gapes and a string of coins pours to the hand. */
    public static void loot() {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || last == null || !last.own) return;
        Strike s = last;
        last = null;
        PENDING.remove(s);
        mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.35f, 1.45f);
        mc.level.playLocalSound(s.point.x, s.point.y, s.point.z, SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.5f, 1.7f, false);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector3f toHand = right.mul(0.62f).add(up.mul(-0.78f)).normalize();
        BurglarHitBurst.spawn(s.point, Math.max(now(mc), s.at), toHand, s.tick * 31 + s.target, true, BurglarHitBurst.Kind.COINS);
    }

    /** A confirmed hit: a blade hit or the cutpurse. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        boolean strike = payload.kind() == MeleeImpactPayload.Kind.BURGLAR_STRIKE;
        ThirdPersonBlade.hit(payload.casterId());
        BurglarHands.Contact contact = own && !strike ? BurglarHands.contact("", payload.critical()) : null;
        double at = now(mc) + (contact != null ? contact.delay() : strike ? SLIT_DELAY : 0);
        if (strike) {
            Strike s = new Strike(payload.targetId(), point, payload.gameTick(), at, own);
            last = s;
            PENDING.add(s);
        }
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        if (strike) {
            var caster = mc.level.getEntity(payload.casterId());
            Vec3 from = caster != null ? caster.getEyePosition() : mc.player.getEyePosition();
            com.stardew.craft.client.weapon.glow.BurglarPurseFx.cut(point, from, now(mc), at);
        }
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.88f, -0.47f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        long seed = payload.gameTick() * 31 + payload.targetId();
        BurglarHitBurst.Kind k = strike ? BurglarHitBurst.Kind.SLIT
                : payload.critical() ? BurglarHitBurst.Kind.CRIT : BurglarHitBurst.Kind.CUT;
        BurglarHitBurst.spawn(point, at, cut, seed, own && !strike, k);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null) return;
        long now = mc.level.getGameTime();
        for (var it = PENDING.iterator(); it.hasNext();) {
            Strike s = it.next();
            if (now - s.tick < 11) continue;
            it.remove();
            Entity target = mc.level.getEntity(s.target);
            if (target instanceof LivingEntity living && living.isAlive() && living.getHealth() > 0
                    && Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) {
                BurglarHitBurst.seam(target, now(mc), s.tick * 17 + s.target);
                mc.level.playLocalSound(target.getX(), target.getY() + 1, target.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER,
                        SoundSource.PLAYERS, 0.5f, 1.4f, false);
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
        com.stardew.craft.client.weapon.glow.BurglarPurseFx.render(event.getPoseStack().last().pose(), mc.renderBuffers().bufferSource(),
                event.getCamera(), now);
        BurglarHitBurst.renderWorld(event.getPoseStack(), mc.renderBuffers().bufferSource(), event.getCamera(), now, BurglarHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        BurglarHitBurst.clear();
        com.stardew.craft.client.weapon.glow.BurglarPurseFx.clear();
        PENDING.clear();
        last = null;
    }
}
