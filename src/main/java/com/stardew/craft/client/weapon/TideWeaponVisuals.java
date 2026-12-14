package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.combat.network.TidePhasePayload;
import com.stardew.craft.combat.network.TidePhasePayload.Phase;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import com.stardew.craft.combat.skill.WeaponGroundContact;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.stardew.craft.port.net.neoforged.fml.common.EventBusSubscriber;
import com.stardew.craft.port.net.neoforged.neoforge.client.event.ClientTickEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import static com.stardew.craft.client.weapon.MeleeWeaponVisuals.*;
import static com.stardew.craft.client.weapon.WeaponGlowGeometry.*;

/** Contact bursts and real movement cues. World depth remains enabled throughout. */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class TideWeaponVisuals {
    private record Segment(Vec3 a, Vec3 b) {}
    private record Burst(TidePhasePayload event, List<Segment> boundary) {}
    private static final List<Burst> BURSTS = new ArrayList<>();
    private static ClientLevel activeLevel;
    private static final Vec3 UP = new Vec3(0, 1, 0), X = new Vec3(1, 0, 0);
    private TideWeaponVisuals() {}
    public static boolean isAction(String id) {
        return TIDE_MARK.equals(id) || TIDE_ANCHOR.equals(id) || TIDE_READY.equals(id) || TIDE_STAB.equals(id) || TIDE_REEL.equals(id);
    }
    public static void start(WeaponSkillAnimPayload p) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || TIDE_READY.equals(p.skillId())) return;
        Vec3 point = new Vec3(p.originX(), p.originY() + 0.8, p.originZ());
        if (mc.player.distanceToSqr(point) > 48 * 48) return;
        mc.level.playLocalSound(point.x, point.y, point.z,
                TIDE_MARK.equals(p.skillId()) ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.TRIDENT_THROW,
                SoundSource.PLAYERS, TIDE_STAB.equals(p.skillId()) ? 0.26f : 0.4f,
                TIDE_STAB.equals(p.skillId()) ? 1.7f : TIDE_ANCHOR.equals(p.skillId()) ? 0.75f : 1.1f, false);
    }
    public static void phase(TidePhasePayload p) {
        // The anchor's landing and haul belong to Neptune's glaive; only the trident's reel is drawn here.
        if (p.phase() != Phase.REEL) {
            NeptuneGlaiveVisuals.phase(p);
            return;
        }
        // The trident's reel: the line, the streaks and the fish are BrokenTridentVisuals'.
        BrokenTridentVisuals.reel(p);
    }
    static float fade(float age, int duration) {
        if (duration <= 0 || age < 0 || age >= duration) return 0;
        float f = 1 - age / duration; return f * f;
    }
    /** The moving glint indicates force direction, never predicts where the victim will end up. */
    static Vec3 reelPoint(Vec3 from, Vec3 to, double t) {
        double p = com.stardew.craft.port.PortJava.clamp(t, 0, 1);
        return from.lerp(to, p).add(0, -0.28 * Math.sin(p * Math.PI), 0);
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance(); ensureLevel(mc.level);
        if (mc.level == null || mc.isPaused()) return;
        BURSTS.removeIf(b -> mc.level.getGameTime() >= b.event.tick() + b.event.duration());
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var mc = Minecraft.getInstance(); ensureLevel(mc.level);
        if (mc.level == null || BURSTS.isEmpty() || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        double now = mc.level.getGameTime() + event.getPartialTick();
        Vec3 camera = event.getCamera().getPosition(); var stack = event.getPoseStack();
        stack.pushPose(); stack.translate(-camera.x, -camera.y, -camera.z);
        var matrix = stack.last().pose(); var buffers = mc.renderBuffers().bufferSource();
        var out = buffers.getBuffer(WeaponEffectRenderTypes.MOLTEN_GLOW);
        for (var burst : BURSTS) {
            var p = burst.event; float age = (float) (now - p.tick()), f = fade(age, p.duration());
            if (f <= 0 || Math.min(camera.distanceToSqr(p.from()), camera.distanceToSqr(p.to())) > 48 * 48) continue;
            if (p.phase() == Phase.REEL) {
                for (int i = 0; i < 12; i++) {
                    Vec3 a = reelPoint(p.from(), p.to(), i / 12.0), b = reelPoint(p.from(), p.to(), (i + 1) / 12.0);
                    Vec3 width = b.subtract(a).cross(camera.subtract(a)).normalize().scale((p.empowered() ? 0.04 : 0.025) * f);
                    strip(out, matrix, a, b, width, 43, 204, 228, (int) (175 * f));
                }
                double t = Math.min(1, age / 5);
                Vec3 a = reelPoint(p.from(), p.to(), Math.max(0, t - 0.2)), b = reelPoint(p.from(), p.to(), t);
                strip(out, matrix, a, b, UP.scale(0.045 * f), 226, 255, 255, (int) (245 * f));
            } else {
                for (Vec3 point : p.phase() == Phase.TRANSFER ? new Vec3[]{p.from(), p.to()} : new Vec3[]{p.to()}) {
                    if (camera.distanceToSqr(point) > 48 * 48) continue;
                    Vec3 normal = camera.subtract(point).normalize(), side = normal.cross(UP);
                    side = side.lengthSqr() < 1e-6 ? X : side.normalize();
                    Vec3 up = side.cross(normal).normalize();
                    double radius = p.phase() == Phase.ANCHOR ? 0.25 + age * 0.19 : 0.18 + 0.60 * f;
                    ring(out, matrix, point, side, up, radius, 0.085 * f, 44, 197, 232, (int) (210 * f));
                    ring(out, matrix, point, side, up, radius * 0.86, 0.02 * f, 225, 255, 255, (int) (245 * f));
                    if (p.phase() == Phase.ANCHOR) for (int i = 0; i < 8; i++) {
                        double a = i * Math.PI / 4;
                        Vec3 ray = side.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
                        strip(out, matrix, point.add(ray.scale(radius * 0.5)), point.add(ray.scale(radius + f * 0.75)),
                                ray.cross(normal).scale(0.03 * f), 197, 251, 255, (int) (220 * f));
                    }
                }
            }
            for (var segment : burst.boundary) strip(out, matrix, segment.a, segment.b,
                    segment.b.subtract(segment.a).cross(UP).normalize().scale(0.045 * f), 62, 215, 232, (int) (160 * f));
        }
        buffers.endBatch(WeaponEffectRenderTypes.MOLTEN_GLOW); stack.popPose();
    }
    private static void ensureLevel(ClientLevel level) {
        if (level != activeLevel) { activeLevel = level; BURSTS.clear(); }
    }
}
