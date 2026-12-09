package com.stardew.craft.client.weapon;

import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.firstperson.YetiPixels;
import com.stardew.craft.client.weapon.firstperson.YetiToothHands;
import com.stardew.craft.client.weapon.glow.PixelCanvas;
import com.stardew.craft.client.weapon.glow.PixelGrid;
import com.stardew.craft.client.weapon.glow.PixelNoise;
import com.stardew.craft.client.weapon.glow.SoftFx;
import com.stardew.craft.client.weapon.glow.YetiHitBurst;
import com.stardew.craft.combat.network.MeleeImpactPayload;
import com.stardew.craft.combat.network.WeaponSkillAnimPayload;
import com.stardew.craft.combat.skill.IceSpineGrounding;
import com.stardew.craft.combat.skill.handler.YetiToothSpineSkillHandler;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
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
 * Hits and skills of the yeti tooth. Presentation only: the server decides every hit, the mark and
 * the spines. The spine's five ground cracks run out from where the tooth went in, each 16 texels a
 * block and laid on the same ground the server's waves walk, stopping where they stop; crystal
 * clusters break out every half block as the crack passes. The mark itself is drawn by
 * {@code YetiMarkBoard}.
 *
 * <p>Mirrors {@code yetiFx} in {@code build/work/weapon-vfx-craft/preview/motion.html}.
 */
@EventBusSubscriber(modid = StardewCraft.MODID, value = Dist.CLIENT)
public final class YetiToothVisuals {
    /** The spine clip's plunge, ms after the cast. */
    private static final float PLUNGE_MS = 70;
    /** Where the crack starts, where the waves start and how far and fast they go, in blocks. */
    private static final double FROM = 1.0, START = YetiToothSpineSkillHandler.SPAWN_RADIUS, DIST = 6.0, SPEED = 10.0;
    private static final double REACH = START + DIST;
    private static final int COLS = (int) Math.ceil((REACH - FROM + 0.3) * YetiPixels.CRACK_PPB);
    private static final int STEPS = (int) Math.round(REACH / 0.5);
    private static final int FRAMES = YetiPixels.CRYSTAL_LIFE / 20, VARIANTS = 4;
    private static final double END_MS = 50 + DIST / SPEED * 1000 + 760;
    private static final List<Cast> CASTS = new ArrayList<>();
    @Nullable private static PixelCanvas atlas;
    @Nullable private static ClientLevel activeLevel;

    private YetiToothVisuals() {}

    /** A skill of the tooth began for {@code payload}'s caster. */
    public static void start(WeaponSkillAnimPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.player == null) return;
        Vec3 point = new Vec3(payload.originX(), payload.originY() + 0.8, payload.originZ());
        if (mc.player.distanceToSqr(point) > 48 * 48) return;
        boolean spine = MeleeWeaponVisuals.YETI_SPINE.equals(payload.skillId());
        mc.level.playLocalSound(point.x, point.y, point.z, spine ? SoundEvents.GLASS_BREAK : SoundEvents.PLAYER_ATTACK_SWEEP,
                SoundSource.PLAYERS, spine ? 0.65f : 0.45f, spine ? 0.65f : 1.1f, false);
        mc.level.playLocalSound(point.x, point.y, point.z, SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, 0.3f, spine ? 0.7f : 1.4f, false);
        if (!spine || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        Entity caster = mc.level.getEntity(payload.casterEntityId());
        double now = (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
        if (CASTS.size() >= 6) CASTS.remove(0).close();
        CASTS.add(new Cast(mc.level, caster == null ? mc.player : caster,
                new Vec3(payload.originX(), payload.originY(), payload.originZ()), payload.yaw(), now + PLUNGE_MS));
    }

    /** A confirmed hit of the tooth: a basic cut, the mark's blow, or a spine's. */
    static void impact(MeleeImpactPayload payload, Vec3 point) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        ensureLevel(mc.level);
        com.stardew.craft.client.weapon.firstperson.ThirdPersonBlade.hit(payload.casterId());
        boolean own = payload.casterId() == mc.player.getId();
        boolean mark = payload.kind() == MeleeImpactPayload.Kind.YETI_MARK;
        boolean spine = payload.kind() == MeleeImpactPayload.Kind.YETI_SPINE;
        // A spine lands long after the plunge: it holds nothing and is shown where it is.
        YetiToothHands.Contact contact = own && !spine
                ? YetiToothHands.contact(mark ? YetiToothHands.MARK_CLIP : "", payload.critical()) : null;
        double now = (mc.level.getGameTime() + com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false)) * 50.0;
        double at = now + (contact == null ? 0 : contact.delay());
        if (!Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        // The flash lies along the blow as it crossed the screen; for others a forehand diagonal,
        // and for a spine the crystal thrusting up from below.
        var camera = mc.gameRenderer.getMainCamera();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector2f screen = contact != null ? contact.screen() : spine ? new Vector2f(0.25f, 1).normalize()
                : new Vector2f(-0.8f, -0.6f);
        Vector3f cut = right.mul(screen.x).add(up.mul(screen.y)).normalize();
        YetiHitBurst.spawn(point, at, cut, payload.gameTick() * 31 + payload.targetId(), own && !spine,
                payload.critical(), mark || spine);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || !Config.ENABLE_WEAPON_SPECIAL_EFFECTS.get()) return;
        double now = (mc.level.getGameTime() + event.getPartialTick()) * 50.0;
        var buffers = mc.renderBuffers().bufferSource();
        var camera = event.getCamera();
        Matrix4f m = event.getPoseStack().last().pose();
        CASTS.removeIf(cast -> {
            boolean done = now - cast.contact > END_MS || cast.origin.distanceToSqr(camera.getPosition()) > 64 * 64;
            if (done) cast.close();
            return done;
        });
        if (!CASTS.isEmpty()) {
            for (Cast cast : CASTS) cast.cracks(buffers, m, camera, now);
            for (Cast cast : CASTS) {
                if (cast.canvases[0] != null) for (PixelCanvas canvas : cast.canvases) buffers.endBatch(canvas.type());
            }
            PixelCanvas sheet = atlas();
            for (Cast cast : CASTS) cast.crystals(sheet, buffers, m, camera, now);
            buffers.endBatch(sheet.type());
            for (Cast cast : CASTS) cast.glow(buffers, m, camera, now);
            buffers.endBatch(SoftFx.Sprite.GLOW.add());
        }
        frozen(mc.level, buffers, m, camera, now, event.getPartialTick());
        YetiHitBurst.renderWorld(event.getPoseStack(), buffers, camera, now, YetiToothHands.drawsHand());
    }

    /**
     * Ice on whoever is frozen: crystal clusters break out around the feet one after another (and
     * two more up the body of a tall one), hold while the freeze lasts, then snap and fall when it
     * ends; a cold glow over the body, a white flash as the ice takes and as it breaks.
     */
    private static void frozen(ClientLevel level, MultiBufferSource.BufferSource buffers, Matrix4f m, Camera camera,
            double now, float partial) {
        var all = YetiFreezeClientState.all();
        if (all.isEmpty()) return;
        Vec3 eye = camera.getPosition();
        Vector3f left = new Vector3f(camera.getLeftVector());
        Vector3f across = new Vector3f(-left.x, 0, -left.z);
        if (across.lengthSquared() < 1.0E-6) across.set(1, 0, 0);
        across.normalize();
        Vector3f right = new Vector3f(left).negate(), up = new Vector3f(camera.getUpVector());
        PixelCanvas sheet = atlas();
        float fw = 1f / FRAMES, fh = 1f / VARIANTS;
        boolean drew = false;
        List<Runnable> lights = new ArrayList<>();
        for (var entry : all.entrySet()) {
            int id = entry.getKey();
            // The shiv's stab holds with a fang (FangPinBoard), not ice.
            if (YetiFreezeClientState.isDragon(id) || YetiFreezeClientState.isInfinity(id)) continue;
            if (!(level.getEntity(id) instanceof net.minecraft.world.entity.LivingEntity target) || target.isInvisible()
                    || target.getType() == net.minecraft.world.entity.EntityType.WARDEN
                    || target.distanceToSqr(eye) > 32 * 32) continue;
            double start = entry.getValue().start() * 50.0, end = entry.getValue().end() * 50.0;
            if (now < start) continue;
            Vec3 pos = target.getPosition(partial);
            float w = target.getBbWidth(), h = target.getBbHeight();
            int feet = w > 1.2f ? 7 : 5, n = feet + (h > 1.2f ? 2 : 0);
            for (int j = 0; j < n; j++) {
                boolean body = j >= feet;
                double age = now - start - j * 25;
                if (age < 0) continue;
                double t = now < end ? Math.min(age, 200) : 230 + (now - end) + j * 8;
                if (t >= YetiPixels.CRYSTAL_LIFE) continue;
                int frame = (int) Math.floor(t / 20), variant = (int) Math.floor(PixelNoise.h32(id, j, 64) * 4);
                double ang = (double) j / feet * 6.2832 + PixelNoise.h32(id, j, 61) * 0.8;
                double rad = w * 0.5 * (body ? 0.75 : 0.85 + 0.3 * PixelNoise.h32(id, j, 62));
                float sc = (float) (Math.max(0.55, Math.min(1.5, h * 0.42)) * (0.8 + 0.35 * PixelNoise.h32(id, j, 63))
                        * (body ? 0.7 : 1));
                float sh = sc * YetiPixels.CRYSTAL_H / YetiPixels.CRYSTAL_W;
                Vector3f foot = new Vector3f((float) (pos.x + Math.cos(ang) * rad - eye.x),
                        (float) (pos.y + (body ? h * (0.28 + 0.12 * (j - feet)) : 0) - eye.y),
                        (float) (pos.z + Math.sin(ang) * rad - eye.z));
                Vector3f half = new Vector3f(across).mul(sc / 2);
                Vector3f d = new Vector3f(foot).sub(half), c = new Vector3f(foot).add(half);
                sheet.quad(buffers, m, new Vector3f(d).add(0, sh, 0), new Vector3f(c).add(0, sh, 0), c, d,
                        frame * fw, variant * fh, (frame + 1) * fw, (variant + 1) * fh);
                drew = true;
            }
            Vector3f mid = new Vector3f((float) (pos.x - eye.x), (float) (pos.y + h * 0.5 - eye.y), (float) (pos.z - eye.z));
            float size = Math.max(w, h) * 0.9f;
            double in = now - start, out = now - end;
            lights.add(() -> {
                var glow = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
                if (out < 0) SoftFx.billboard(glow, m, mid, right, up, size, 0, 0x2CB4FF,
                        0.24f * (float) Math.min(1, in / 120));
                if (in < 160) SoftFx.billboard(glow, m, mid, right, up, size * 0.7f, 0, 0xF0FCFF, 0.55f * (float) (1 - in / 160));
                if (out >= 0 && out < 140) SoftFx.billboard(glow, m, mid, right, up, size * 0.8f, 0, 0xF0FCFF,
                        0.5f * (float) (1 - out / 140));
            });
        }
        if (drew) buffers.endBatch(sheet.type());
        if (!lights.isEmpty()) {
            lights.forEach(Runnable::run);
            buffers.endBatch(SoftFx.Sprite.GLOW.add());
        }
    }

    /** Every crystal frame of every cluster, painted once: frames across, variants down. */
    private static PixelCanvas atlas() {
        if (atlas != null) return atlas;
        PixelCanvas sheet = PixelCanvas.obtain(FRAMES * YetiPixels.CRYSTAL_W, VARIANTS * YetiPixels.CRYSTAL_H);
        PixelGrid one = new PixelGrid(YetiPixels.CRYSTAL_W, YetiPixels.CRYSTAL_H);
        sheet.grid.clear();
        for (int v = 0; v < VARIANTS; v++) {
            for (int f = 0; f < FRAMES; f++) {
                one.clear();
                YetiPixels.crystal(one, f * 20, v);
                for (int y = 0; y < one.h; y++) {
                    for (int x = 0; x < one.w; x++) {
                        sheet.grid.put(f * one.w + x, v * one.h + y, one.get(x, y));
                    }
                }
            }
        }
        sheet.upload(sheet.grid, YetiPixels.PAL);
        return atlas = sheet;
    }

    private static void ensureLevel(@Nullable ClientLevel level) {
        if (activeLevel == level) return;
        CASTS.forEach(Cast::close);
        CASTS.clear();
        YetiHitBurst.clear();
        activeLevel = level;
    }

    /** When the crack opens {@code r} blocks out, ms after the plunge. */
    private static double born(double r) {
        return r < START ? (r - FROM) / (START - FROM) * 50 : 50 + (r - START) / SPEED * 1000;
    }

    /** One spine skill: five cracks fanned across the arc, each on the ground its wave walks. */
    private static final class Cast {
        final Vec3 origin;
        final double contact;
        final Vec3[] dirs = new Vec3[YetiToothSpineSkillHandler.SPINE_COUNT];
        /** Ground height every half block out, and how far each wave gets before a wall or a drop. */
        final double[][] ground = new double[dirs.length][STEPS + 1];
        final double[] reach = new double[dirs.length];
        final PixelCanvas[] canvases = new PixelCanvas[dirs.length];

        Cast(ClientLevel level, Entity actor, Vec3 origin, float yaw, double contact) {
            this.origin = origin;
            this.contact = contact;
            for (int i = 0; i < dirs.length; i++) {
                double phi = Math.toRadians(yaw - YetiToothSpineSkillHandler.ARC_DEGREES / 2
                        + i * YetiToothSpineSkillHandler.ANGLE_STEP_DEGREES);
                dirs[i] = new Vec3(-Math.sin(phi), 0, Math.cos(phi));
                Vec3 at = origin;
                ground[i][0] = origin.y;
                reach[i] = REACH + 0.3;
                for (int k = 1; k <= STEPS; k++) {
                    Vec3 next = IceSpineGrounding.step(level, actor, at,
                            new Vec3(origin.x + dirs[i].x * k * 0.5, at.y, origin.z + dirs[i].z * k * 0.5));
                    if (next == null) {
                        reach[i] = (k - 1) * 0.5;
                        for (int j = k; j <= STEPS; j++) ground[i][j] = at.y;
                        break;
                    }
                    at = next;
                    ground[i][k] = at.y;
                }
            }
        }

        /** Ground height {@code r} blocks out along spine {@code i}. */
        double y(int i, double r) {
            double s = Math.max(0, Math.min(STEPS, r / 0.5));
            int k = Math.min(STEPS - 1, (int) s);
            return ground[i][k] + (ground[i][k + 1] - ground[i][k]) * (s - k);
        }

        Vector3f at(int i, double r, double side, double lift, Vec3 eye) {
            Vec3 d = dirs[i];
            return new Vector3f((float) (origin.x + d.x * r - d.z * side - eye.x), (float) (y(i, r) + lift - eye.y),
                    (float) (origin.z + d.z * r + d.x * side - eye.z));
        }

        void cracks(MultiBufferSource buffers, Matrix4f m, Camera camera, double nowMs) {
            double t = nowMs - contact;
            if (t < 0) return;
            int ft = (int) Math.floor(t / 20) * 20 + 10;
            Vec3 eye = camera.getPosition();
            double half = YetiPixels.CRACK_ROWS / (2.0 * YetiPixels.CRACK_PPB), len = (double) COLS / YetiPixels.CRACK_PPB;
            for (int i = 0; i < dirs.length; i++) {
                if (canvases[i] == null) canvases[i] = PixelCanvas.obtain(COLS, YetiPixels.CRACK_ROWS);
                PixelCanvas canvas = canvases[i];
                if (canvas.frame != ft) {
                    canvas.frame = ft;
                    PixelGrid g = canvas.grid;
                    for (int x = 0; x < COLS; x++) {
                        double r = FROM + (x + 0.5) / YetiPixels.CRACK_PPB, age = ft - born(r);
                        for (int y = 0; y < YetiPixels.CRACK_ROWS; y++) {
                            float p = r > reach[i] ? Float.NaN : YetiPixels.crack(x + 0.5, y, age, ft, i * 17 + 3);
                            g.put(x, y, Float.isNaN(p) || p < 0 ? -1 : Math.min(8, Math.round(p)));
                        }
                    }
                    canvas.upload(g, YetiPixels.PAL);
                }
                // A flat quad every half block, so the crack bends with the ground.
                double end = Math.min(FROM + len, reach[i]);
                for (double r0 = FROM; r0 < end - 1.0E-4; r0 += 0.5) {
                    double r1 = Math.min(end, r0 + 0.5);
                    float u0 = (float) ((r0 - FROM) / len), u1 = (float) ((r1 - FROM) / len);
                    canvas.quad(buffers, m, at(i, r0, -half, 0.01, eye), at(i, r1, -half, 0.01, eye),
                            at(i, r1, half, 0.01, eye), at(i, r0, half, 0.01, eye), u0, 0, u1, 1);
                }
            }
        }

        void crystals(PixelCanvas sheet, MultiBufferSource buffers, Matrix4f m, Camera camera, double nowMs) {
            double t = nowMs - contact;
            if (t < 0) return;
            int ft = (int) Math.floor(t / 20) * 20 + 10;
            Vec3 eye = camera.getPosition();
            Vector3f left = new Vector3f(camera.getLeftVector());
            Vector3f across = new Vector3f(-left.x, 0, -left.z);
            if (across.lengthSquared() < 1.0E-6) across.set(1, 0, 0);
            across.normalize();
            float fw = 1f / FRAMES, fh = 1f / VARIANTS;
            for (int i = 0; i < dirs.length; i++) {
                for (int k = 0; START + 0.25 + 0.5 * k <= REACH; k++) {
                    double r = START + 0.25 + 0.5 * k;
                    if (r > reach[i]) break;
                    double age = ft - born(r);
                    if (age < 0 || age >= YetiPixels.CRYSTAL_LIFE) continue;
                    int frame = (int) Math.floor(age / 20), variant = (int) Math.floor(PixelNoise.h32(i, k, 42) * 4);
                    double lat = (PixelNoise.h32(i, k, 41) - 0.5) * 0.24;
                    float sc = (float) (0.75 + 0.35 * (k / 11.0)), h = sc * YetiPixels.CRYSTAL_H / YetiPixels.CRYSTAL_W;
                    Vector3f foot = at(i, r, lat, 0, eye), half = new Vector3f(across).mul(sc / 2);
                    Vector3f d = new Vector3f(foot).sub(half), c = new Vector3f(foot).add(half);
                    Vector3f a = new Vector3f(d).add(0, h, 0), b = new Vector3f(c).add(0, h, 0);
                    sheet.quad(buffers, m, a, b, c, d, frame * fw, variant * fh, (frame + 1) * fw, (variant + 1) * fh);
                }
            }
        }

        void glow(MultiBufferSource buffers, Matrix4f m, Camera camera, double nowMs) {
            double t = nowMs - contact;
            if (t < 0) return;
            Vec3 eye = camera.getPosition();
            Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
            var out = buffers.getBuffer(SoftFx.Sprite.GLOW.add());
            // A cold glow at each crack's front.
            for (int i = 0; i < dirs.length; i++) {
                double front = t < 50 ? FROM + (START - FROM) * t / 50 : START + Math.min(DIST, (t - 50) * SPEED / 1000);
                if (front < REACH - 0.05 && front <= reach[i]) {
                    SoftFx.billboard(out, m, at(i, front, 0, 0.25, eye), right, up, 0.7f, 0, 0x2CB4FF, 0.5f);
                }
            }
            // The plunge: cold white where the tooth went in.
            if (t < 220) {
                float q = (float) (t / 220);
                Vector3f p = at(dirs.length / 2, FROM, 0, 0.15, eye);
                SoftFx.billboard(out, m, p, right, up, 0.5f + 0.6f * q, 0, 0xF0FCFF, 0.7f * (1 - q));
                SoftFx.billboard(out, m, p, right, up, 1.1f, 0, 0x2CB4FF, 0.4f * (1 - q));
            }
        }

        void close() {
            for (int i = 0; i < canvases.length; i++) {
                if (canvases[i] != null) canvases[i].release();
                canvases[i] = null;
            }
        }
    }
}
