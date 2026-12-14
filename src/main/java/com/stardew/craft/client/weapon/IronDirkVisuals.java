package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.IronDirkHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.IronDirkHitBurst;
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
 * The iron dirk's hits and its shadow-fold thrust. Presentation only: the server owns the target, both teleports and
 * the damage. The swing is {@link IronDirkHands}'; pixel boards are {@link IronDirkHitBurst}'s; the folding shadow and
 * the V in the ground are {@link com.stardew.craft.client.weapon.glow.IronDirkFx}'s.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class IronDirkVisuals {
    @Nullable private static ClientLevel activeLevel;
    private static final Map<Integer, Long> BLINKS = new HashMap<>();

    private IronDirkVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || !IronDirkHands.isSkillId(payload.skillId())) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        if (payload.casterEntityId() == mc.player.getId()) IronDirkHands.skill(payload.skillId());
    }

    /** The server's blink: from where the caster stood to behind the target. */
    /** Whether this player's dash is the iron dirk's, which draws its own scratch instead of the shared dash trail. */
    public static boolean ownsDash(net.minecraft.world.entity.player.Player player) {
        return com.stardew.craft.client.weapon.glow.IronDirkFx.scratching(player.getId());
    }

    /** The dash leaves: the shadow stays at the origin and folds shut; a scratch follows the dasher. */
    public static void dash(int caster, Vec3 from, Vec3 target) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        mc.level.playLocalSound(from.x, from.y + 1, from.z, SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0f, 0.6f, false);
        if (Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get())
            com.stardew.craft.client.weapon.glow.IronDirkFx.dash(caster, from, target, now(mc));
    }

    /** The dash lands behind the target: the V is pressed into the ground. */
    public static void blink(int caster, long tick, Vec3 from, Vec3 to) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        if (Long.valueOf(tick).equals(BLINKS.put(caster, tick))) return;
        mc.level.playLocalSound(to.x, to.y, to.z, SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 0.5f, 1.5f, false);
        mc.level.playLocalSound(to.x, to.y, to.z, SoundEvents.STONE_STEP, SoundSource.PLAYERS, 0.6f, 0.8f, false);
        if (Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get())
            com.stardew.craft.client.weapon.glow.IronDirkFx.blink(caster, from, to, now(mc));
    }

    /** A confirmed hit: a blade hit or the thrust. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        boolean thrust = payload.kind() == MeleeImpactPayload.Kind.IRON_THRUST;
        ThirdPersonBlade.hit(payload.casterId());
        // The thrust lands in front of the target while the hand plays from behind it: no wait for the blade
        IronDirkHands.Contact contact = own && !thrust ? IronDirkHands.contact("", payload.critical()) : null;
        double at = now(mc) + (contact != null ? contact.delay() : 0);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : thrust ? new Vector2f(0.5f, -0.86f) : new Vector2f(-0.75f, -0.66f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        long seed = payload.gameTick() * 31 + payload.targetId();
        IronDirkHitBurst.Kind k = thrust ? IronDirkHitBurst.Kind.THRUST
                : payload.critical() ? IronDirkHitBurst.Kind.CRIT : IronDirkHitBurst.Kind.CREASE;
        IronDirkHitBurst.spawn(point, at, cut, seed, own && !thrust, k);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null) return;
        com.stardew.craft.client.weapon.glow.IronDirkFx.tick(now(mc));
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
        com.stardew.craft.client.weapon.glow.IronDirkFx.render(event.getPoseStack(), buffers, event.getCamera(), now);
        IronDirkHitBurst.renderWorld(event.getPoseStack(), buffers, event.getCamera(), now, IronDirkHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        IronDirkHitBurst.clear();
        com.stardew.craft.client.weapon.glow.IronDirkFx.clear();
        BLINKS.clear();
    }
}
