package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.DwarfHands;
import com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade;
import com.stardew.craft.client.weapon.glow.DwarfHitBurst;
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
 * The dwarf sword's hits and skills. Presentation only: the server owns the guard's shelter, the fortress, every shock,
 * its targets and the echo. The swing is {@link DwarfHands}'; pixel boards are {@link DwarfHitBurst}'s; the rings,
 * pillars and rune floors are {@link com.stardew.craft.client.weapon.glow.DwarfSwordFx}'s.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class DwarfSwordVisuals {
    @Nullable private static ClientLevel activeLevel;
    private static boolean ownFortress;
    private static long ownSince;

    private DwarfSwordVisuals() {}

    static double now(Minecraft mc) {
        return mc.level == null ? 0 : (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
    }

    public static void start(WeaponSkillAnimPayload payload) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null || !DwarfHands.isSkillId(payload.skillId())) return;
        ThirdPersonBlade.skill(payload.casterEntityId(), payload.weaponId(), payload.skillId());
        boolean own = payload.casterEntityId() == mc.player.getId();
        if (own) DwarfHands.skill(payload.skillId());
        double now = now(mc);
        Vec3 o = new Vec3(payload.originX(), payload.originY(), payload.originZ());
        int id = payload.casterEntityId();
        if (DwarfHands.GUARD.equals(payload.skillId())) {
            mc.level.playLocalSound(o.x, o.y + 1, o.z, SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.35f, 0.8f, false);
            mc.level.playLocalSound(o.x, o.y + 1, o.z, SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.2f, 1.4f, false);
            if (Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) com.stardew.craft.client.weapon.glow.DwarfSwordFx.guard(() -> {
                var lvl = Minecraft.getInstance().level;
                Entity e = lvl == null ? null : lvl.getEntity(id);
                if (e == null || !e.isAlive()) return null;
                return e.getPosition(com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false));
            }, now + 150, id);
            return;
        }
        mc.level.playLocalSound(o.x, o.y, o.z, SoundEvents.STONE_PLACE, SoundSource.PLAYERS, 0.8f, 0.55f, false);
        mc.level.playLocalSound(o.x, o.y, o.z, SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.25f, 0.7f, false);
        if (own) {
            ownFortress = true;
            ownSince = mc.level.getGameTime();
        }
        if (Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get())
            com.stardew.craft.client.weapon.glow.DwarfSwordFx.fortress(id, o, payload.yaw(), now + 200);
    }

    public static void shock(int caster, Vec3 center, float radius, boolean echo) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null) return;
        mc.level.playLocalSound(center.x, center.y, center.z, SoundEvents.STONE_BREAK, SoundSource.PLAYERS, echo ? 0.8f : 0.5f, echo ? 0.6f : 0.8f, false);
        mc.level.playLocalSound(center.x, center.y, center.z, SoundEvents.ANVIL_PLACE, SoundSource.PLAYERS, 0.25f, echo ? 0.8f : 1.2f, false);
        if (echo) mc.level.playLocalSound(center.x, center.y, center.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.4f, 1.3f, false);
        if (Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get())
            com.stardew.craft.client.weapon.glow.DwarfSwordFx.shock(caster, center, radius, echo, now(mc));
    }

    /** A confirmed hit: a blade hit, the guard's cut or a fortress shock. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        boolean own = payload.casterId() == mc.player.getId();
        var kind = payload.kind();
        boolean guard = kind == MeleeImpactPayload.Kind.DWARF_GUARD, shock = kind == MeleeImpactPayload.Kind.DWARF_SHOCK;
        double now = now(mc);
        if (!shock) ThirdPersonBlade.hit(payload.casterId());
        DwarfHands.Contact contact = own && !shock ? DwarfHands.contact(guard ? DwarfHands.GUARD : "", payload.critical()) : null;
        double at = now + (contact != null ? contact.delay() : 0);
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : new Vector2f(-0.7f, -0.7f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        long seed = payload.gameTick() * 31 + payload.targetId();
        DwarfHitBurst.Kind k = guard ? DwarfHitBurst.Kind.SIGIL : shock ? DwarfHitBurst.Kind.CHIP
                : payload.critical() ? DwarfHitBurst.Kind.CRIT : DwarfHitBurst.Kind.CRACK;
        DwarfHitBurst.spawn(point, at, cut, seed, own && !shock, k);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        double now = now(mc);
        com.stardew.craft.client.weapon.glow.DwarfSwordFx.tick(now);
        // The local player's fortress ended (cancelled or run out): let the pillars sink unless the echo throws them
        if (ownFortress && mc.level.getGameTime() - ownSince > 10 && !DwarfFortressClientState.isActive(mc.player)) {
            ownFortress = false;
            com.stardew.craft.client.weapon.glow.DwarfSwordFx.endFortress(mc.player.getId(), now + 150);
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
        com.stardew.craft.client.weapon.glow.DwarfSwordFx.render(event.getPoseStack(), buffers, event.getCamera(), now);
        DwarfHitBurst.renderWorld(event.getPoseStack(), buffers, event.getCamera(), now, DwarfHands.drawsHand());
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        activeLevel = level;
        DwarfHitBurst.clear();
        com.stardew.craft.client.weapon.glow.DwarfSwordFx.clear();
        ownFortress = false;
    }
}
