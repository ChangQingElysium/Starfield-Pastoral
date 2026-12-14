package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.WindSpireHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.WindSpireFx;
import com.stardew.craft.client.weapon.glow.WindSpireHitBurst;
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
 * The wind spire's hits and its wind-trace thrust. Presentation only: the server owns the target, the dash and the
 * damage. The swing is {@link WindSpireHands}'; pixel boards are {@link WindSpireHitBurst}'s; the dust, the wind lane,
 * the chasing streams and Gale's heel streams are {@link WindSpireFx}'s.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class WindSpireVisuals {
    @Nullable private static ClientLevel activeLevel;
    private static final Map<Integer, Long> ARRIVALS = new HashMap<>();

    private WindSpireVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || !WindSpireHands.isSkillId(payload.skillId())) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) WindSpireHands.skill(payload.skillId());
    }

    /** Whether this player's dash is the wind spire's, which draws its own lane instead of the shared dash trail. */
    public static boolean ownsDash(net.minecraft.world.entity.player.Player player) {
        return WindSpireFx.dashing(player.getId());
    }

    /** The dash leaves, towards the target or straight ahead: dust kicked back, the lane starts. */
    public static void dash(int caster, Vec3 from, Vec3 toward) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        mc.level.playLocalSound(from.x, from.y + 0.5, from.z, SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 0.5f, 1.6f, false);
        mc.level.playLocalSound(from.x, from.y, from.z, SoundEvents.SAND_STEP, SoundSource.PLAYERS, 0.7f, 0.9f, false);
        if (Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) WindSpireFx.dash(caster, from, toward, now(mc));
    }

    /** The dash has arrived in front of the target: the lane stops. */
    public static void arrive(int caster, long tick, Vec3 to) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        if (Long.valueOf(tick).equals(ARRIVALS.put(caster, tick))) return;
        WindSpireFx.arrive(caster, to, now(mc));
    }

    /** A confirmed hit: a blade hit or the thrust. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        boolean thrust = payload.kind() == MeleeImpactPayload.Kind.WIND_THRUST;
        ThirdPersonBlade.hit(payload.casterId());
        WindSpireHands.Contact contact = own && !thrust ? WindSpireHands.contact("", payload.critical()) : null;
        double at = now(mc) + (contact != null ? contact.delay() : 0);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : thrust ? new Vector2f(0f, 1f) : new Vector2f(-0.9f, -0.4f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        long seed = payload.gameTick() * 31 + payload.targetId();
        WindSpireHitBurst.Kind k = thrust ? WindSpireHitBurst.Kind.THRUST
                : payload.critical() ? WindSpireHitBurst.Kind.CRIT : WindSpireHitBurst.Kind.GUST;
        WindSpireHitBurst.spawn(point, at, cut, seed, own && !thrust, k);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        double now = now(mc);
        if (WindSpireClientState.isActive(mc.player) && Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get())
            WindSpireFx.gale(mc.player, now);
        WindSpireFx.tick(now);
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
        WindSpireFx.render(event.getPoseStack(), buffers, event.getCamera(), now);
        WindSpireHitBurst.renderWorld(event.getPoseStack(), buffers, event.getCamera(), now, WindSpireHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        WindSpireHitBurst.clear();
        WindSpireFx.clear();
        ARRIVALS.clear();
    }
}
