package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.DwarfDaggerHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.CopperDendriteFx;
import com.stardew.craft.client.weapon.glow.CopperHitBurst;
import com.stardew.craft.client.weapon.glow.CopperOreFx;
import com.stardew.craft.client.weapon.glow.CopperVeinFx;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import com.stardew.craft.combat.skill.WeaponGroundContact;
import com.stardew.craft.item.weapon.IStardewWeapon;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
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
 * The dwarf dagger's copper (「铜脉」). Presentation only: the server owns the dash, the hits, the weak point and the
 * rush. The swing is {@link DwarfDaggerHands}'; blade hits are {@link CopperHitBurst}'s; the molten seams are
 * {@link CopperVeinFx}'s; the dendrite, the sprouts, the cleavage mark and the chips are {@link CopperDendriteFx}'s.
 * A rune-thrust hit grows a dendrite behind the target that lasts the weak point's 5 s; a hit while rushing (which clears
 * the thrust's cooldown) flashes every tip of the caster's dendrites gold. The rune thrust's end point reaches only its caster ({@code DwarfDaggerThrustPayload}); other
 * players' veins are laid along the caster's facing for the full dash length.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class DwarfDaggerVisuals {
    public static final String THRUST = "dwarf_dagger_thrust", RUSH = "dwarf_dagger_rush";
    private static final double DASH = 8.0, STRIDE = 0.85, DASH_MS = 250;

    @Nullable private static ClientLevel activeLevel;
    /** Other players' rush ends, in game ticks (ours comes from the server's rush state). */
    private static final Map<Integer, Long> RUSH_UNTIL = new HashMap<>();
    private static final Map<Integer, Vec3> LAST_STEP = new HashMap<>();
    private static final Map<Integer, Integer> STEP_COUNT = new HashMap<>();
    /** Each runner's last river point and how far (in cells) its river has run. */
    private static final Map<Integer, Vec3> RIVER_AT = new HashMap<>();
    private static final Map<Integer, Integer> RIVER_LEN = new HashMap<>();

    private DwarfDaggerVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || !DwarfDaggerHands.isSkillId(payload.skillId())) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        boolean own = payload.casterEntityId() == mc.player.getId();
        if (own) DwarfDaggerHands.skill(payload.skillId());
        Vec3 origin = new Vec3(payload.originX(), payload.originY(), payload.originZ());
        Entity caster = mc.level.getEntity(payload.casterEntityId());
        boolean fx = Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get();
        if (THRUST.equals(payload.skillId())) {
            mc.level.playLocalSound(origin.x, origin.y + 0.4, origin.z, SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 0.7f, 0.7f, false);
            mc.level.playLocalSound(origin.x, origin.y + 0.4, origin.z, SoundEvents.TRIDENT_THROW, SoundSource.PLAYERS, 0.35f, 1.3f, false);
            double yaw = Math.toRadians(payload.yaw());
            Vec3 facing = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
            if (fx && caster != null) {
                CopperVeinFx.cross(mc.level, caster, origin, facing, now(mc));
                CopperOreFx.windup(origin, facing, now(mc));
                mc.level.playLocalSound(origin.x, origin.y, origin.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.22f, 0.7f, false);
            }
            // Ours waits for the server's end point; another player's runs along its facing
            if (!own && fx && caster != null) seam(mc, caster, origin, origin.add(facing.scale(DASH)));
        } else if (RUSH.equals(payload.skillId())) {
            RUSH_UNTIL.put(payload.casterEntityId(), mc.level.getGameTime() + 100);
            LAST_STEP.remove(payload.casterEntityId());
            mc.level.playLocalSound(origin.x, origin.y + 0.4, origin.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.9f, 0.6f, false);
            mc.level.playLocalSound(origin.x, origin.y + 0.4, origin.z, SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.18f, 1.8f, false);
            RIVER_AT.remove(payload.casterEntityId());
            if (fx && caster != null) {
                // The stab: four seams three blocks long, a sprout at the end of each
                Vec3 look = new Vec3(caster.getLookAngle().x, 0, caster.getLookAngle().z);
                Vec3 f = look.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : look.normalize();
                CopperVeinFx.star(mc.level, caster, origin, f, now(mc), 3.0);
                CopperOreFx.stab(origin, f, now(mc));
                mc.level.playLocalSound(origin.x, origin.y, origin.z, SoundEvents.DEEPSLATE_BREAK, SoundSource.PLAYERS, 0.6f, 0.55f, false);
                for (int i = 0; i < 4; i++) {
                    double a = i * Math.PI / 2;
                    Vec3 d = new Vec3(f.x * Math.cos(a) - f.z * Math.sin(a), 0, f.x * Math.sin(a) + f.z * Math.cos(a));
                    Vec3 end = ground(mc, caster, origin.add(d.scale(3.0)));
                    if (end != null) CopperDendriteFx.sprout(end, d, now(mc) + 200, caster.getId(), payload.casterEntityId() * 7 + i);
                }
            }
        }
    }

    /** Our own rune thrust started, towards {@code end}: the vein opens ahead of us. */
    public static void thrust(Vec3 end) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        if (!(mc.player.getMainHandItem().getItem() instanceof IStardewWeapon w) || !"dwarf_dagger".equals(w.getWeaponId())) return;
        seam(mc, mc.player, mc.player.position(), end);
    }

    /**
     * The thrust's seam. As the blade passes, a slab of rock heaves up beside it every 1.2 blocks, left and right in turn,
     * and molten copper spatters up from it with a spark off the tip each block; a scrape and spark crackle run along.
     */
    private static void seam(Minecraft mc, Entity caster, Vec3 from, Vec3 to) {
        double now = now(mc);
        CopperVeinFx.vein(mc.level, caster, from, to, now, DASH_MS);
        Vec3 flat = new Vec3(to.x - from.x, 0, to.z - from.z);
        double len = flat.horizontalDistance();
        if (len < 0.5) return;
        Vec3 dir = flat.normalize(), side = new Vec3(-dir.z, 0, dir.x);
        int n = 0;
        for (double d = 1.0; d < len; d += 1.2, n++) {
            double s = n % 2 == 0 ? 1 : -1;
            Vec3 p = ground(mc, caster, from.add(dir.scale(d)).add(side.scale(0.32 * s)));
            if (p != null) CopperOreFx.slab(p, side.scale(s), now + DASH_MS * d / len);
        }
        for (int i = 1; i < len; i++) {
            Vec3 p = ground(mc, caster, from.add(dir.scale(i)));
            if (p != null) CopperOreFx.spatter(p, dir, i, now + DASH_MS * i / len);
        }
        mc.level.playLocalSound(from.x, from.y, from.z, SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 0.35f, 0.8f, false);
    }

    @Nullable
    private static Vec3 ground(Minecraft mc, Entity actor, Vec3 at) {
        var hit = WeaponGroundContact.find(mc.level, actor, new Vec3(at.x, at.y + 0.6, at.z));
        return hit == null ? null : new Vec3(at.x, hit.getLocation().y, at.z);
    }

    /** A confirmed hit: a blade hit, or a rune-thrust hit that leaves the weak point. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        ThirdPersonBlade.hit(payload.casterId());
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        long seed = payload.gameTick() * 31 + payload.targetId();
        if (payload.kind() == MeleeImpactPayload.Kind.DWARF_THRUST) {
            Entity target = mc.level.getEntity(payload.targetId());
            Entity caster = mc.level.getEntity(payload.casterId());
            if (target == null) return;
            double now = now(mc);
            CopperDendriteFx.mark(target, now + 250);
            // The dendrite grows past the target along the dash (the caster ends the dash at the target, facing on), off
            // to one side so the body does not hide it
            Vec3 tp = target.position();
            Vec3 look = caster == null ? Vec3.ZERO : new Vec3(caster.getLookAngle().x, 0, caster.getLookAngle().z);
            Vec3 away = look.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : look.normalize();
            // Our own: on the side away from the hand holding the blade, so the blade does not cover it either
            boolean leftHand = own && mc.player.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT;
            Vec3 left = new Vec3(away.z, 0, -away.x);
            Vec3 side = own ? (leftHand ? left.scale(-1) : left) : left.scale((seed & 1) == 0 ? 1 : -1);
            // Far enough past the target and off its line that the body does not hide it in our own first person
            double back = target.getBbWidth() * 0.5 + 3.0;
            Vec3 base = ground(mc, target, tp.add(away.scale(back)).add(side.scale(0.8)));
            if (base != null) {
                CopperDendriteFx.dendrite(base, away, now, payload.casterId(), (int) seed);
                CopperOreFx.burst(base, away, now + 40);
                if (own) CameraShakeState.kick(0.1f, 3, 0);
                mc.level.playLocalSound(base.x, base.y, base.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.3f, 0.6f, false);
                Entity layer = caster != null ? caster : target;
                CopperVeinFx.link(mc.level, layer, tp, base, now, 80);
            }
            // A hit while rushing clears the thrust's cooldown on the server: every tip flashes gold
            if (caster instanceof Player p && rushing(p, mc.level.getGameTime())) {
                CopperDendriteFx.flash(payload.casterId(), now + 320);
                if (own) DwarfDaggerHands.rubySparks();
            }
            return;
        }
        DwarfDaggerHands.Contact contact = own ? DwarfDaggerHands.contact("", payload.critical()) : null;
        double when = now(mc) + (contact != null ? contact.delay() : 0);
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = new Vector3f(right).mul(screen.x).add(new Vector3f(up).mul(screen.y)).normalize();
        CopperHitBurst.spawn(point, when, cut, seed, own, payload.critical() ? CopperHitBurst.Kind.CRIT : CopperHitBurst.Kind.HIT);
        // A molten bead squeezed out of the crack and rocks showing copper, landing at the target's feet; a crack of
        // stone and a metal ding (a crit rings twice, the second an octave up, and a sprout pushes up at the feet)
        Entity struck = mc.level.getEntity(payload.targetId());
        float floor = struck != null ? (float) struck.getY() : (float) point.y - 1;
        boolean crit = payload.critical();
        Vec3 eye = camera.getPosition();
        Vector3f toCam = new Vector3f((float) (eye.x - point.x), 0, (float) (eye.z - point.z));
        if (toCam.lengthSquared() < 1e-4f) toCam.set(0, 0, 1);
        toCam.normalize();
        CopperOreFx.hit(point, new Vector3f(cut.x, 0, cut.z).lengthSquared() < 1e-4f ? new Vector3f(right) : new Vector3f(cut.x, 0, cut.z).normalize(),
                toCam, crit, floor, when);
        if (crit && struck != null) {
            Vec3 feet = struck.position().add(toCam.x * (struck.getBbWidth() * 0.5 + 0.25), 0, toCam.z * (struck.getBbWidth() * 0.5 + 0.25));
            Vec3 g = ground(mc, struck, feet);
            if (g != null) CopperDendriteFx.sprout(g, new Vec3(-toCam.x, 0, -toCam.z), when, payload.casterId(), (int) seed);
        }
        mc.level.playLocalSound(point.x, point.y, point.z, SoundEvents.STONE_BREAK, SoundSource.PLAYERS, 0.45f, 1.3f, false);
        mc.level.playLocalSound(point.x, point.y, point.z, SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, crit ? 0.2f : 0.12f,
                crit ? 1.0f : 2.0f, false);
        if (crit) mc.level.playLocalSound(point.x, point.y, point.z, SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.16f, 2.0f, false);
    }

    private static boolean rushing(Player player, long now) {
        var mc = Minecraft.getInstance();
        if (player == mc.player) return DwarfDaggerRushClientState.isActive(player);
        Long until = RUSH_UNTIL.get(player.getId());
        return until != null && now < until;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        long now = mc.level.getGameTime();
        double ms = now * 50.0;
        CopperVeinFx.tick(ms);
        CopperDendriteFx.tick(ms);
        RUSH_UNTIL.values().removeIf(u -> now > u);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        for (Player player : mc.level.players()) {
            int id = player.getId();
            if (!player.isAlive() || player.distanceToSqr(mc.player) > 32 * 32 || !rushing(player, now)
                    || !(player.getMainHandItem().getItem() instanceof IStardewWeapon w) || !"dwarf_dagger".equals(w.getWeaponId())) {
                LAST_STEP.remove(id);
                RIVER_AT.remove(id);
                continue;
            }
            Vec3 at = player.position();
            // The river under the feet, laid as the runner goes
            Vec3 river = RIVER_AT.get(id);
            if (river == null || !player.onGround()) {
                RIVER_AT.put(id, at);
            } else if (new Vec3(at.x - river.x, 0, at.z - river.z).length() >= 1 / 16.0) {
                RIVER_LEN.put(id, CopperVeinFx.river(mc.level, player, river, at, ms, RIVER_LEN.getOrDefault(id, 0)));
                RIVER_AT.put(id, at);
            }
            Vec3 last = LAST_STEP.get(id);
            if (last == null) {
                LAST_STEP.put(id, at);
                continue;
            }
            Vec3 moved = new Vec3(at.x - last.x, 0, at.z - last.z);
            if (moved.length() < STRIDE || !player.onGround()) continue;
            // One sprout per stride, left and right feet in turn
            int n = STEP_COUNT.merge(id, 1, Integer::sum);
            Vec3 dir = moved.normalize();
            Vec3 foot = ground(mc, player, at.add(new Vec3(-dir.z, 0, dir.x).scale(n % 2 == 0 ? 0.22 : -0.22)));
            if (foot != null) {
                CopperDendriteFx.sprout(foot, dir, ms, id, id * 131 + n);
                CopperOreFx.step(foot, dir, n, ms);
                mc.level.playLocalSound(foot.x, foot.y, foot.z, SoundEvents.STONE_HIT, SoundSource.PLAYERS, 0.25f, 1.3f, false);
            }
            LAST_STEP.put(id, at);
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
        CopperVeinFx.render(event.getPoseStack(), buffers, event.getCamera(), now);
        CopperDendriteFx.render(event.getPoseStack(), buffers, event.getCamera(), now);
        CopperOreFx.render(event.getPoseStack(), buffers, event.getCamera(), now);
        CopperHitBurst.renderWorld(event.getPoseStack(), buffers, event.getCamera(), now, DwarfDaggerHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        CopperHitBurst.clear();
        CopperVeinFx.clear();
        CopperDendriteFx.clear();
        CopperOreFx.clear();
        RIVER_AT.clear();
        RIVER_LEN.clear();
        RUSH_UNTIL.clear();
        LAST_STEP.clear();
        STEP_COUNT.clear();
    }
}
