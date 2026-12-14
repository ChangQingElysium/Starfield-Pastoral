package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.client.weapon.WeaponEffectRenderTypes;
import com.stardew.craft.effect.ModMobEffects;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * The pirate sword's desperate plunder, "boarding" (海盗剑/设计.md): blood whets the blade, a boarding hook is
 * thrown, bites and yanks the take home.
 * <ul>
 * <li>The price: as the stroke starts, blood runs down the blade's groove from the guard in three runs
 * ({@link #blade}, {@link PirateArt#BLOOD_PATH}).</li>
 * <li>The blow: a four-pronged iron boarding hook ({@code pirate_hook}, built and animated in Blockbench) flies from
 * the caster's hand to the target in 70 ms on a sagging twisted rope, springs its prongs open, bites (blood flicks, a
 * cold glint at the prongs), holds 300 ms on a taut rope, then is yanked back.</li>
 * <li>The take: if the stroke kills and the server heals, four gold coins ride back along the rope into the hand,
 * turning over, each winking as it lands.</li>
 * <li>Fury: if it does not kill, the blood on the blade burns to hot iron along the edge for as long as the fury lasts,
 * breathing; others see embers rising from the caster's sword hand.</li>
 * </ul>
 * Presentation only: the server owns the price, the hit, the heal and the fury.
 */
public final class PlunderSkillFx {
    private static final DendriteMesh HOOK = new DendriteMesh("pirate_hook", "pirate_hook_paint", "pirate_hook_flash");
    private static final float S = 0.7f / 16, U = 1 / 16f;
    private static final double FLY = 70, HOLD = 300, YANK = 200, BLOOD_STEP = 50, BLOOD_DRY = 1400;
    private static final int GLINT = 0xE8EEF4, GOLD = 0xFFE08A, EMBER_GLOW = 0xF08A30;

    private static final class Hook {
        final int caster;
        final Vec3 bite;
        final double born;
        final int seed;
        boolean loot, bit, yanked;

        Hook(int caster, Vec3 bite, double born, int seed) {
            this.caster = caster;
            this.bite = bite;
            this.born = born;
            this.seed = seed;
        }
    }

    private record Bit(Vector3f o, Vector3f v, double born, double life, String[] shape) {}

    private record Coin(int caster, Vec3 from, double born, int seed) {}

    private record Ember(Vec3 o, double born, int seed) {}

    private static final List<Hook> HOOKS = new ArrayList<>();
    private static final List<Bit> BITS = new ArrayList<>();
    private static final List<Coin> COINS = new ArrayList<>();
    private static final List<Ember> EMBERS = new ArrayList<>();
    private static final Map<Integer, Double> CAST = new HashMap<>();
    private static double lastEmber;

    private PlunderSkillFx() {}

    public static void clear() {
        HOOKS.clear();
        BITS.clear();
        COINS.clear();
        EMBERS.clear();
        CAST.clear();
    }

    /** The stroke starts: blood whets the blade. */
    public static void cast(ClientLevel level, Entity caster, double now) {
        CAST.put(caster.getId(), now);
        level.playLocalSound(caster.getX(), caster.getEyeY(), caster.getZ(), SoundEvents.PLAYER_HURT_SWEET_BERRY_BUSH, SoundSource.PLAYERS,
                0.6f, 0.9f, false);
        level.playLocalSound(caster.getX(), caster.getEyeY(), caster.getZ(), SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 0.7f,
                1.3f, false);
    }

    /** The blow lands at {@code point} on {@code target}: the hook is thrown. */
    public static void blow(ClientLevel level, Entity caster, Entity target, Vec3 point, double at) {
        Vec3 back = caster.position().subtract(target.position()).multiply(1, 0, 1);
        back = back.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : back.normalize();
        Vec3 bite = new Vec3(target.getX(), point.y, target.getZ()).add(back.scale(target.getBbWidth() * 0.5 + 0.05));
        if (HOOKS.size() >= 4) com.stardew.craft.port.PortJava.removeFirst(HOOKS);
        HOOKS.add(new Hook(caster.getId(), bite, at, target.getId() * 17 + (int) at));
        level.playLocalSound(caster.getX(), caster.getEyeY(), caster.getZ(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 0.8f, 0.7f,
                false);
    }

    /** The plunder killed and the server healed the caster: the hook brings the take home. */
    public static void heal(ClientLevel level, Entity caster, double now) {
        for (int i = HOOKS.size() - 1; i >= 0; i--) {
            Hook h = HOOKS.get(i);
            if (h.caster != caster.getId() || now - h.born > FLY + HOLD + YANK) continue;
            h.loot = true;
            return;
        }
        // no hook in flight (heard late): the coins come straight from in front of the caster
        Vec3 from = caster.getEyePosition().add(caster.getViewVector(1).scale(2.5)).add(0, -0.6, 0);
        spawnCoins(caster.getId(), from, now);
    }

    private static void spawnCoins(int caster, Vec3 from, double now) {
        for (int i = 0; i < 4; i++) COINS.add(new Coin(caster, from, now + 45 * i, caster * 7 + i + (int) now));
    }

    /** Where {@code e} holds its sword, in world space. */
    private static Vec3 hand(Entity e, float partial) {
        Minecraft mc = Minecraft.getInstance();
        Vec3 eye = e.getEyePosition(partial), look = e.getViewVector(partial);
        Vec3 right = new Vec3(-look.z, 0, look.x);
        right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
        if (e == mc.player && mc.options.getCameraType().isFirstPerson())
            return eye.add(look.scale(0.7)).add(right.scale(0.32)).add(0, -0.3, 0);
        float yaw = (float) Math.toRadians(e instanceof LivingEntity l ? l.yBodyRot : e.getYRot());
        Vec3 body = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), side = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        return e.getPosition(partial).add(0, e.getBbHeight() * 0.55, 0).add(body.scale(0.35)).add(side.scale(0.38));
    }

    // ------------------------------------------------------------------ drawing

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level, double now,
            float partial) {
        Matrix4f m = pose.last().pose();
        Vec3 eye = camera.getPosition();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        HOOKS.removeIf(h -> now - h.born > FLY + HOLD + YANK);
        VertexConsumer vox;
        List<Vector3f> glints = new ArrayList<>();
        for (Hook h : HOOKS) {
            double age = now - h.born;
            if (age < 0) continue;
            Entity caster = level.getEntity(h.caster);
            if (caster == null) continue;
            Vec3 from = hand(caster, partial);
            Vec3 at;
            String anim;
            double t;
            float slack;
            if (age < FLY) {
                double f = age / FLY;
                at = from.lerp(h.bite, 1 - (1 - f) * (1 - f));
                anim = "fly";
                t = age;
                slack = 0.35f * (float) (1 - f);
            } else if (age < FLY + HOLD) {
                at = h.bite;
                anim = "bite";
                t = age - FLY;
                slack = 0;
                if (!h.bit) {
                    h.bit = true;
                    bite(level, h, from);
                }
            } else {
                double f = (age - FLY - HOLD) / YANK;
                at = h.bite.lerp(from, f * f);
                anim = "yank";
                t = age - FLY - HOLD;
                slack = 0.12f * (float) Math.sin(f * Math.PI);
                if (!h.yanked) {
                    h.yanked = true;
                    level.playLocalSound(h.bite.x, h.bite.y, h.bite.z, SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 0.9f, 0.8f, false);
                    if (h.loot) spawnCoins(h.caster, h.bite, now);
                }
            }
            Matrix4f[] p = HOOK.pose(anim, (float) (t / 1000));
            if (p == null) continue;
            Vec3 dir = h.bite.subtract(from);
            Vector3f f = new Vector3f((float) dir.x, (float) dir.y, (float) dir.z);
            if (f.lengthSquared() < 1e-6f) f.set(0, 0, 1);
            f.normalize();
            Vector3f wup = Math.abs(f.y) > 0.95f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0);
            Vector3f r = new Vector3f(f).cross(wup).normalize(), u = new Vector3f(r).cross(f).normalize();
            Matrix4f frame = FxMesh.frame(new Vector3f((float) (at.x - eye.x), (float) (at.y - eye.y), (float) (at.z - eye.z)), r, u, f, S);
            boolean flash = anim.equals("bite") && t < 60;
            HOOK.draw(buffers, flash ? 1 : 0, m, frame, p, i -> true, 0xFFFFFF, 255);
            if (flash) glints.add(new Vector3f((float) (at.x - eye.x), (float) (at.y - eye.y), (float) (at.z - eye.z)).add(new Vector3f(f).mul(0.2f)));
            // the rope: from the hand to the hook's eye, sagging while it flies
            Vector3f eyeRing = frame.mul(new Matrix4f(p[0]), new Matrix4f()).transformPosition(0, 0, -11.5f, new Vector3f());
            rope(buffers.getBuffer(WeaponEffectRenderTypes.PROJECTILE_BODY), m, new Vector3f((float) (from.x - eye.x), (float) (from.y - eye.y), (float) (from.z - eye.z)), eyeRing, slack);
        }
        buffers.endBatch(WeaponEffectRenderTypes.PROJECTILE_BODY);
        for (Vector3f g : glints)
            SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, g, right, up, 0.22f, 0, GLINT, 0.4f);
        // blood flicked at the bite
        BITS.removeIf(b -> now - b.born > b.life);
        vox = buffers.getBuffer(WeaponEffectRenderTypes.PROJECTILE_BODY);
        for (Bit b : BITS) {
            double age = now - b.born;
            if (age < 0) continue;
            double s = age / 1000;
            Vector3f c = new Vector3f(b.v).mul((float) s).add(b.o).add(0, (float) (-4.5 * s * s), 0).sub((float) eye.x, (float) eye.y, (float) eye.z);
            board(vox, m, c, right, up, b.shape, U * 0.8f);
        }
        // coins riding home
        COINS.removeIf(c -> now - c.born > 300);
        for (Coin c : COINS) {
            double age = now - c.born;
            if (age < 0) continue;
            Entity caster = level.getEntity(c.caster);
            if (caster == null) continue;
            Vec3 to = hand(caster, partial);
            double f = Math.min(1, age / 250);
            Vec3 at = c.from.lerp(to, f * f).add(0, 0.25 * Math.sin(f * Math.PI) + 0.08 * (h32(c.seed, 1) - 0.5), 0);
            Vector3f pc = new Vector3f((float) (at.x - eye.x), (float) (at.y - eye.y), (float) (at.z - eye.z));
            if (age < 250) board(vox, m, pc, right, up, PirateArt.COIN[(int) (age / 60 + c.seed) & 3], U * 0.9f);
            else glints.add(pc);
            if (age >= 250 && age < 250 + 50 && (c.seed & 3) == 0)
                level.playLocalSound(to.x, to.y, to.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7f, 1.8f, false);
        }
        // fury embers, for anyone not looking down their own blade
        Minecraft mc = Minecraft.getInstance();
        if (now - lastEmber > 140) {
            lastEmber = now;
            for (Player pl : level.players()) {
                if (!pl.hasEffect(ModMobEffects.FURY.get())) continue;
                if (pl == mc.player && mc.options.getCameraType().isFirstPerson()) continue;
                EMBERS.add(new Ember(hand(pl, partial), now, pl.getId() * 13 + (int) now));
            }
        }
        EMBERS.removeIf(e -> now - e.born > 600);
        List<Vector3f> hot = new ArrayList<>();
        for (Ember e : EMBERS) {
            double s = (now - e.born) / 1000;
            Vector3f c = new Vector3f((float) (e.o.x - eye.x + 0.2 * (h32(e.seed, 1) - 0.5) + 0.05 * Math.sin(s * 11)),
                    (float) (e.o.y - eye.y + 0.55 * s), (float) (e.o.z - eye.z + 0.2 * (h32(e.seed, 2) - 0.5)));
            int k = Math.min(2, (int) (s / 0.2));
            quad(vox, m, c, right, up, U * 0.5f, PirateArt.COL[PirateArt.KEYS.indexOf(PirateArt.EMBER.charAt(k))]);
            if (k == 0) hot.add(c);
        }
        buffers.endBatch(WeaponEffectRenderTypes.PROJECTILE_BODY);
        for (Vector3f g : glints)
            SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, g, right, up, 0.12f, 0, GOLD, 0.45f);
        for (Vector3f g : hot) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, g, right, up, 0.07f, 0, EMBER_GLOW, 0.35f);
        buffers.endBatch(SoftFx.Sprite.GLOW.add());
    }

    private static void bite(ClientLevel level, Hook h, Vec3 from) {
        level.playLocalSound(h.bite.x, h.bite.y, h.bite.z, SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 1.0f, 0.8f, false);
        Vec3 back = from.subtract(h.bite).normalize();
        for (int i = 0; i < 3; i++) {
            Vector3f v = new Vector3f((float) (back.x * 0.8 + (h32(i, 1, h.seed) - 0.5) * 1.6), 1.0f + 0.8f * (float) h32(i, 2, h.seed),
                    (float) (back.z * 0.8 + (h32(i, 3, h.seed) - 0.5) * 1.6));
            BITS.add(new Bit(new Vector3f((float) h.bite.x, (float) h.bite.y, (float) h.bite.z), v, h.born + FLY + 10 * i, 380,
                    PirateArt.DROPS[i % PirateArt.DROPS.length]));
        }
    }

    /** The rope as a string of voxels, one sixteenth apart, twisted in {@link PirateArt#ROPE}'s colours. */
    private static void rope(VertexConsumer out, Matrix4f m, Vector3f a, Vector3f b, float slack) {
        float len = a.distance(b);
        int n = Math.max(2, (int) (len / U));
        for (int i = 0; i <= n; i++) {
            float f = i / (float) n;
            Vector3f p = new Vector3f(a).lerp(b, f).add(0, -slack * 4 * f * (1 - f), 0);
            int c = PirateArt.COL[PirateArt.KEYS.indexOf(PirateArt.ROPE.charAt(i % PirateArt.ROPE.length()))];
            cube(out, m, p, U * 0.75f, c);
        }
    }

    /**
     * The blade layer, {@code ageMs} after the cast (or -1 if not cast lately) and with {@code fury} on: blood running
     * down the groove, then hot iron along the edge. {@code m} the pose, {@code item} the item's matrix (the 48-px sprite on
     * -0.5..0.5).
     */
    public static void blade(MultiBufferSource buffers, Matrix4f m, Matrix4f item, double ageMs, boolean fury, double now) {
        if (ageMs < 0 && !fury) return;
        VertexConsumer out = buffers.getBuffer(WeaponEffectRenderTypes.PROJECTILE_BODY);
        List<Vector3f> lit = new ArrayList<>();
        int glow = 0;
        if (ageMs >= 0 && ageMs < BLOOD_DRY || fury) {
            int runs = fury ? 3 : Math.min(3, 1 + (int) (ageMs / BLOOD_STEP));
            int n = PirateArt.BLOOD_SEG[runs - 1];
            boolean wet = !fury && ageMs < 3 * BLOOD_STEP + 200;
            for (int k = 0; k < n; k++) {
                char ch = wet && k == n - 1 ? 'p' : wet && k == n - 2 ? 'R' : 'r';
                cell(out, m, item, PirateArt.BLOOD_PATH[k][0], PirateArt.BLOOD_PATH[k][1], ch);
                if (k < n - 1 && PirateArt.BLOOD_FILL[k][0] >= 0) cell(out, m, item, PirateArt.BLOOD_FILL[k][0], PirateArt.BLOOD_FILL[k][1], 'r');
            }
            if (wet) lit.add(spot(item, PirateArt.BLOOD_PATH[n - 1][0], PirateArt.BLOOD_PATH[n - 1][1]));
            if (runs == 3 && !fury && ageMs < 900) {
                int drip = ageMs < 300 ? 1 : 2;
                for (int k = 0; k < drip; k++) cell(out, m, item, PirateArt.BLOOD_DRIP[k][0], PirateArt.BLOOD_DRIP[k][1], k == 0 ? 'R' : 'r');
            }
            glow = 0xE8606C;
        }
        if (fury) {
            double b = 0.5 + 0.5 * Math.sin(now / 1000 * Math.PI * 2 * 0.9);
            for (int k = 0; k < PirateArt.FURY_EDGE.length; k++) {
                // the heat walks up the edge a little behind the breath
                double v = b + 0.25 * Math.sin(now / 1000 * 5 - k * 0.7);
                int step = v < 0.2 ? 0 : v < 0.65 ? 1 : 2;
                cell(out, m, item, PirateArt.FURY_EDGE[k][0], PirateArt.FURY_EDGE[k][1], PirateArt.FURY_STEPS.charAt(step));
                if (step == 2 && (k & 1) == 0) lit.add(spot(item, PirateArt.FURY_EDGE[k][0], PirateArt.FURY_EDGE[k][1]));
            }
            glow = EMBER_GLOW;
        }
        InfinityFx.end(buffers, WeaponEffectRenderTypes.PROJECTILE_BODY);
        Vector3f right = new Vector3f(1, 0, 0), up = new Vector3f(0, 1, 0);
        for (Vector3f p : lit) {
            p.mul(1 - 0.04f / Math.max(0.2f, p.length()));
            SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, p, right, up, 0.045f, 0, glow, 0.35f);
        }
        InfinityFx.end(buffers, SoftFx.Sprite.GLOW.add());
    }

    /** How long ago {@code entity} cast while its blood still shows, or -1. */
    public static double castAge(int entity, double now) {
        Double t = CAST.get(entity);
        if (t == null) return -1;
        if (now - t > BLOOD_DRY) {
            CAST.remove(entity);
            return -1;
        }
        return now - t;
    }

    private static Vector3f spot(Matrix4f item, int x, int y) {
        float c = 3 / 48f;
        return item.transformPosition(x * c + c / 2 - 0.5f, 0.5f - y * c - c / 2, 0, new Vector3f());
    }

    private static void cell(VertexConsumer out, Matrix4f m, Matrix4f item, int cx, int cy, char ch) {
        float c = 3 / 48f, zf = 1 / 32f + 0.002f, x = cx * c - 0.5f, y = 0.5f - cy * c;
        int argb = PirateArt.COL[PirateArt.KEYS.indexOf(ch)];
        for (float z : new float[] {zf, -zf}) {
            Vector3f[] v = {item.transformPosition(x, y - c, z, new Vector3f()), item.transformPosition(x + c, y - c, z, new Vector3f()),
                    item.transformPosition(x + c, y, z, new Vector3f()), item.transformPosition(x, y, z, new Vector3f())};
            for (Vector3f p : z > 0 ? v : new Vector3f[] {v[3], v[2], v[1], v[0]})
                PortVertex.of(out).addVertex(m, p.x, p.y, p.z).setColor(argb >> 16 & 255, argb >> 8 & 255, argb & 255, 255).endVertex();
        }
    }

    private static void board(VertexConsumer out, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, String[] g, float cell) {
        for (int r = 0; r < g.length; r++) {
            for (int k = 0; k < g[r].length(); k++) {
                char ch = g[r].charAt(k);
                if (ch == '.') continue;
                float x = (k - g[r].length() / 2f + 0.5f) * cell, y = (g.length / 2f - r - 0.5f) * cell;
                quad(out, m, new Vector3f(c).add(new Vector3f(right).mul(x)).add(new Vector3f(up).mul(y)), right, up, cell / 2,
                        PirateArt.COL[PirateArt.KEYS.indexOf(ch)]);
            }
        }
    }

    private static void quad(VertexConsumer out, Matrix4f m, Vector3f c, Vector3f right, Vector3f up, float h, int argb) {
        int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        float rx = right.x * h, ry = right.y * h, rz = right.z * h, ux = up.x * h, uy = up.y * h, uz = up.z * h;
        PortVertex.of(out).addVertex(m, c.x - rx - ux, c.y - ry - uy, c.z - rz - uz).setColor(r, g, b, 255).endVertex();
        PortVertex.of(out).addVertex(m, c.x + rx - ux, c.y + ry - uy, c.z + rz - uz).setColor(r, g, b, 255).endVertex();
        PortVertex.of(out).addVertex(m, c.x + rx + ux, c.y + ry + uy, c.z + rz + uz).setColor(r, g, b, 255).endVertex();
        PortVertex.of(out).addVertex(m, c.x - rx + ux, c.y - ry + uy, c.z - rz + uz).setColor(r, g, b, 255).endVertex();
    }

    private static void cube(VertexConsumer out, Matrix4f m, Vector3f c, float size, int argb) {
        float h = size / 2;
        int r = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        float[][] faces = {{-h, h, -h, h, h, -h, h, h, h, -h, h, h}, {-h, -h, -h, -h, -h, h, h, -h, h, h, -h, -h},
                {-h, -h, -h, h, -h, -h, h, h, -h, -h, h, -h}, {-h, -h, h, -h, h, h, h, h, h, h, -h, h},
                {h, -h, -h, h, -h, h, h, h, h, h, h, -h}, {-h, -h, -h, -h, h, -h, -h, h, h, -h, -h, h}};
        float[] shade = {1f, 0.55f, 0.8f, 0.8f, 0.68f, 0.68f};
        for (int f = 0; f < 6; f++) {
            int cr = Math.round(r * shade[f]), cg = Math.round(g * shade[f]), cb = Math.round(b * shade[f]);
            float[] q = faces[f];
            for (int k = 0; k < 4; k++) PortVertex.of(out).addVertex(m, c.x + q[k * 3], c.y + q[k * 3 + 1], c.z + q[k * 3 + 2]).setColor(cr, cg, cb, 255).endVertex();
        }
    }
}
