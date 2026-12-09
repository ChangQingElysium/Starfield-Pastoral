package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.stardew.craft.Config;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.CameraShakeState;
import com.stardew.craft.client.weapon.firstperson.GalaxyPixels;
import com.stardew.craft.client.weapon.firstperson.GalaxySwordHands;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * The galaxy sword's two skills in the world. Presentation only: the server decides every hit and
 * when the stars strike.
 *
 * <p>The star-rail: a crack of night is laid behind the caster along the dash as it happens, from a
 * ring of stars at the departure; stars they pass smear back into streaks, and the crack closes from
 * start to end leaving a few blinking stars.
 *
 * <p>The judgement: a beam from the blade's tip splits the sky, a rift opens ahead and above, in
 * view (a window on a starfield that stays put as the view turns); a star disc opens under the
 * caster at the cut, as wide as the server's reach. Three stars break out of the rift in plasma
 * sheaths and bear down on the caster's reach, landing at 500, 1000 and 1500 ms when the server
 * strikes: each leaves a molten scar, a light pillar, a shock wall, thrown rock and crystal, and with
 * the post effects a screen shockwave ({@link GalaxyShockPost}) and a shake.
 *
 * <p>Mirrors {@code galaxyFx} and {@code meteorFx} in
 * {@code build/work/weapon-vfx-craft/preview/motion.html} and the painters in {@code galaxy_paint.js}.
 */
public final class GalaxySwordSkillFx {
    private static final List<Rail> RAILS = new ArrayList<>();
    private static final List<Judgement> JUDGEMENTS = new ArrayList<>();
    private static final ResourceLocation METEOR_TEXTURE = new ResourceLocation(StardewCraft.MODID,
            "textures/effect/galaxy_meteor.png");
    private static final ResourceLocation METEOR_MESH = new ResourceLocation(StardewCraft.MODID,
            "effect_mesh/galaxy_meteor.json");
    /** The meteor model, quad by quad: four corners of x, y, z, u, v in blocks, then the face shade. */
    @Nullable private static float[][] meteorQuads;
    private static boolean meteorTried;

    private static final RenderStateShard.TransparencyStateShard PREMULTIPLIED = new RenderStateShard.TransparencyStateShard(
            "stardewcraft_galaxy_premultiplied", () -> {
                RenderSystem.enableBlend();
                RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            }, () -> {
                RenderSystem.disableBlend();
                RenderSystem.defaultBlendFunc();
            });

    private GalaxySwordSkillFx() {}

    /** The star-rail began: {@code eye} and {@code yaw} as cast, {@code start} in ms of game time. */
    public static void rail(Entity caster, Vec3 eye, float yaw, double start) {
        if (RAILS.size() >= 6) RAILS.remove(0).close();
        RAILS.add(new Rail(caster, new Frame(eye, yaw), start));
    }

    /** Whether a judgement of {@code casterId} is still being drawn, so its stars sound where they land. */
    public static boolean drawsJudgement(int casterId) {
        for (Judgement j : JUDGEMENTS) if (j.caster.getId() == casterId) return true;
        return false;
    }

    /** The judgement began for {@code caster}, {@code start} being the server's cast in ms of game time. */
    public static void judgement(Entity caster, Vec3 eye, float yaw, double start, long seed) {
        if (JUDGEMENTS.size() >= 4) JUDGEMENTS.remove(0).close();
        JUDGEMENTS.add(new Judgement(caster, new Frame(eye, yaw), start, (int) seed));
    }

    /** The stars that struck in the last moments, for the screen shock. */
    public static List<GalaxyShockPost.Shock> shocks(double now) {
        List<GalaxyShockPost.Shock> out = new ArrayList<>();
        for (Judgement j : JUDGEMENTS) {
            for (Meteor mt : j.meteors) {
                float age = (float) (now - j.start) - mt.star.land;
                if (mt.landed != null && age >= 0 && age < 420) out.add(new GalaxyShockPost.Shock(mt.landed, age, mt.star.size));
            }
        }
        out.sort((a, b) -> Float.compare(a.age(), b.age()));
        return out;
    }

    public static void clear() {
        RAILS.forEach(Rail::close);
        RAILS.clear();
        JUDGEMENTS.forEach(Judgement::close);
        JUDGEMENTS.clear();
    }

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level,
            double now) {
        Vec3 eye = camera.getPosition();
        RAILS.removeIf(r -> {
            boolean done = now - r.start > Rail.END || r.frame.eye.distanceToSqr(eye) > 64 * 64;
            if (done) r.close();
            return done;
        });
        JUDGEMENTS.removeIf(j -> {
            boolean done = now - j.start > Judgement.END || j.frame.eye.distanceToSqr(eye) > 96 * 96;
            if (done) j.close();
            return done;
        });
        if (RAILS.isEmpty() && JUDGEMENTS.isEmpty()) return;
        Matrix4f m = pose.last().pose();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        Vector3f look = new Vector3f(camera.getLookVector());
        boolean post = Config.ENABLE_WEAPON_POST_EFFECTS.get();
        float partial = com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false);
        for (Rail r : RAILS) r.render(buffers, m, eye, right, up, (float) (now - r.start), partial);
        for (Judgement j : JUDGEMENTS) j.render(buffers, m, camera, level, right, up, (float) (now - j.start), post);
        buffers.endBatch(SoftFx.Sprite.GLOW.add());
    }

    // ================================================================ shared pieces

    /** The cast's frame: the eye then, and its yaw. Preview coordinates are x right, y up, -z ahead. */
    private record Frame(Vec3 eye, Vector3f r, Vector3f f) {
        Frame(Vec3 eye, float yaw) {
            this(eye, axes(yaw)[0], axes(yaw)[1]);
        }

        private static Vector3f[] axes(float yaw) {
            double a = Math.toRadians(yaw);
            Vector3f f = new Vector3f((float) -Math.sin(a), 0, (float) Math.cos(a));
            return new Vector3f[] {new Vector3f(-f.z, 0, f.x), f};
        }

        Vec3 at(double x, double y, double z) {
            return eye.add(r.x * x - f.x * z, y, r.z * x - f.z * z);
        }

        Vec3 at(float[] p) {
            return at(p[0], p[1], p[2]);
        }

        /** A direction in the frame, to the world. */
        Vector3f dir(float x, float y, float z) {
            return new Vector3f(r.x * x - f.x * z, y, r.z * x - f.z * z);
        }
    }

    private static Vector3f rel(Vec3 p, Vec3 eye) {
        return new Vector3f((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z));
    }

    private static void glow(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float size,
            int rgb, float alpha) {
        if (alpha <= 0) return;
        SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, size, 0, rgb, alpha);
    }

    /** An RGBA texture a skill repaints, with its premultiplied-light and solid render types; pooled by size. */
    private static final class Tex {
        private static final Map<Long, ArrayDeque<Tex>> POOL = new HashMap<>();
        private static int serial;
        final int w, h;
        final DynamicTexture texture;
        final ResourceLocation location;
        final RenderType light, solid;
        int frame = Integer.MIN_VALUE;

        private Tex(int w, int h) {
            this.w = w;
            this.h = h;
            texture = new DynamicTexture(w, h, true);
            location = new ResourceLocation(StardewCraft.MODID, "dynamic/galaxy_fx_" + (serial++));
            Minecraft.getInstance().getTextureManager().register(location, texture);
            light = RenderType.create("stardewcraft_galaxy_light", DefaultVertexFormat.POSITION_TEX_COLOR,
                    VertexFormat.Mode.QUADS, 4096, false, true, RenderType.CompositeState.builder()
                            .setShaderState(new RenderStateShard.ShaderStateShard(GameRenderer::getPositionTexColorShader))
                            .setTextureState(new RenderStateShard.TextureStateShard(location, false, false))
                            .setTransparencyState(PREMULTIPLIED)
                            .setCullState(com.stardew.craft.port.PortRenderShards.NO_CULL)
                            .setWriteMaskState(com.stardew.craft.port.PortRenderShards.COLOR_WRITE)
                            .setDepthTestState(com.stardew.craft.port.PortRenderShards.LEQUAL_DEPTH_TEST)
                            .createCompositeState(false));
            solid = RenderType.text(location);
        }

        static Tex obtain(int w, int h) {
            ArrayDeque<Tex> free = POOL.get((long) w << 32 | h);
            Tex t = free == null ? null : free.poll();
            if (t == null) t = new Tex(w, h);
            t.frame = Integer.MIN_VALUE;
            return t;
        }

        void release() {
            POOL.computeIfAbsent((long) w << 32 | h, k -> new ArrayDeque<>()).add(this);
        }

        @Nullable
        NativeImage image() {
            return texture.getPixels();
        }

        /** {@code rgb} scaled by {@code k} with alpha {@code a}, as the image's ABGR. */
        static int premul(int rgb, float k, float a) {
            int r = Math.min(255, Math.round((rgb >> 16 & 0xFF) * k)), g = Math.min(255, Math.round((rgb >> 8 & 0xFF) * k));
            int b = Math.min(255, Math.round((rgb & 0xFF) * k)), al = Math.min(255, Math.round(a * 255));
            return al << 24 | b << 16 | g << 8 | r;
        }

        /** Paints {@code grid} (ramp steps, -1 empty) on {@code ramp} as glowing texels for {@link #light}. */
        void lightGrid(byte[] grid, int[] ramp) {
            NativeImage img = image();
            if (img == null) return;
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int i = grid[y * w + x];
                    img.setPixelRGBA(x, y, i < 0 ? 0 : premul(ramp[Math.min(i, ramp.length - 1)], 1, 0.6f));
                }
            }
            texture.upload();
        }
    }

    /** A ring mesh about local y: {@code profile} holds (radius, y) from the first row to the last. */
    private record Ring(float[][] profile, int segments) {
        static Ring cylinder(int segments) {
            return new Ring(new float[][] {{1, -0.5f}, {1, 0.5f}}, segments);
        }

        /**
         * Draws the ring as light: {@code toWorld} places a local point, {@code eye} is the camera
         * relative to the ring's origin in world space, {@code intensity} gives each vertex's light
         * from {@code d}, how square it faces the eye, and its row. Texture rows run v0..v1.
         */
        void draw(VertexConsumer out, Matrix4f m, Matrix4f toWorld, Vector3f camera, Intensity intensity, float v0, float v1,
                @Nullable Wobble wobble) {
            int rows = profile.length;
            float[][] px = new float[(segments + 1) * rows][];
            for (int i = 0; i <= segments; i++) {
                double phi = (double) i / segments * Math.PI * 2;
                float sin = (float) Math.sin(phi), cos = (float) Math.cos(phi);
                for (int j = 0; j < rows; j++) {
                    float r = profile[j][0], y = profile[j][1];
                    float k = wobble == null ? 1 : wobble.scale((float) i / segments, y);
                    Vector3f p = toWorld.transformPosition(new Vector3f(r * sin * k, y, r * cos * k));
                    float dr = profile[Math.min(rows - 1, j + 1)][0] - profile[Math.max(0, j - 1)][0];
                    float dy = profile[Math.min(rows - 1, j + 1)][1] - profile[Math.max(0, j - 1)][1];
                    Vector3f n = toWorld.transformDirection(new Vector3f(dy * sin, -dr, dy * cos));
                    Vector3f view = new Vector3f(camera).sub(p);
                    float d = n.lengthSquared() < 1.0E-10f || view.lengthSquared() < 1.0E-10f ? 1
                            : Math.abs(n.normalize().dot(view.normalize()));
                    float in = Math.max(0, Math.min(1, intensity.at(d, (float) j / (rows - 1))));
                    px[i * rows + j] = new float[] {p.x - camera.x, p.y - camera.y, p.z - camera.z, in};
                }
            }
            for (int i = 0; i < segments; i++) {
                float u0 = (float) i / segments, u1 = (float) (i + 1) / segments;
                for (int j = 0; j + 1 < rows; j++) {
                    float va = v0 + (v1 - v0) * j / (rows - 1), vb = v0 + (v1 - v0) * (j + 1) / (rows - 1);
                    vertex(out, m, px[i * rows + j], u0, va);
                    vertex(out, m, px[(i + 1) * rows + j], u1, va);
                    vertex(out, m, px[(i + 1) * rows + j + 1], u1, vb);
                    vertex(out, m, px[i * rows + j + 1], u0, vb);
                }
            }
        }

        private static void vertex(VertexConsumer out, Matrix4f m, float[] p, float u, float v) {
            int c = Math.round(p[3] * 255);
            PortVertex.of(out).addVertex(m, p[0], p[1], p[2]).setUv(u, v).setColor(c, c, c, c).endVertex();
        }
    }

    private interface Intensity {
        float at(float facing, float row);
    }

    private interface Wobble {
        float scale(float around, float y);
    }

    /** Centre-bright (a pillar of light) or rim-bright (a shell or wall), as the preview's glow shells. */
    private static Intensity shell(boolean centre, float fade) {
        return centre ? (d, row) -> (0.12f + 0.5f * d * d) * fade
                : (d, row) -> (float) Math.min(1, 0.3 + 1.1 * Math.pow(1 - d, 1.6)) * fade;
    }

    /** A placed ring: origin {@code at} (relative to the camera), rotation and scale. */
    private static Matrix4f place(Vector3f at, @Nullable Quaternionf q, float sx, float sy, float sz) {
        Matrix4f t = new Matrix4f().translation(at);
        if (q != null) t.rotate(q);
        return t.scale(sx, sy, sz);
    }

    private static final float[] FACE_SHADE = {0.8f, 0.8f, 1, 0.6f, 0.9f, 0.7f};

    /** A solid box of {@code rgb}, shaded per face, centred on {@code c} (relative to the camera). */
    private static void box(VertexConsumer out, Matrix4f m, Vector3f c, Quaternionf q, float sx, float sy, float sz, int rgb) {
        Vector3f x = q.transform(new Vector3f(sx / 2, 0, 0)), y = q.transform(new Vector3f(0, sy / 2, 0));
        Vector3f z = q.transform(new Vector3f(0, 0, sz / 2));
        Vector3f nx = new Vector3f(x).negate(), ny = new Vector3f(y).negate(), nz = new Vector3f(z).negate();
        face(out, m, c, x, y, z, FACE_SHADE[0], rgb);
        face(out, m, c, nx, z, y, FACE_SHADE[1], rgb);
        face(out, m, c, y, z, x, FACE_SHADE[2], rgb);
        face(out, m, c, ny, x, z, FACE_SHADE[3], rgb);
        face(out, m, c, z, x, y, FACE_SHADE[4], rgb);
        face(out, m, c, nz, y, x, FACE_SHADE[5], rgb);
    }

    private static void face(VertexConsumer out, Matrix4f m, Vector3f c, Vector3f n, Vector3f u, Vector3f v, float shade, int rgb) {
        int r = Math.round((rgb >> 16 & 0xFF) * shade), g = Math.round((rgb >> 8 & 0xFF) * shade), b = Math.round((rgb & 0xFF) * shade);
        float cx = c.x + n.x, cy = c.y + n.y, cz = c.z + n.z;
        corner(out, m, cx - u.x - v.x, cy - u.y - v.y, cz - u.z - v.z, r, g, b);
        corner(out, m, cx + u.x - v.x, cy + u.y - v.y, cz + u.z - v.z, r, g, b);
        corner(out, m, cx + u.x + v.x, cy + u.y + v.y, cz + u.z + v.z, r, g, b);
        corner(out, m, cx - u.x + v.x, cy - u.y + v.y, cz - u.z + v.z, r, g, b);
    }

    private static void corner(VertexConsumer out, Matrix4f m, float x, float y, float z, int r, int g, int b) {
        PortVertex.of(out).addVertex(m, x, y, z).setColor(r, g, b, 255).setUv(0.5f, 0.5f).setLight(0xF000F0).endVertex();
    }

    private static float clamp(double v) {
        return (float) Math.max(0, Math.min(1, v));
    }

    private static float easeOut(double q) {
        double k = 1 - clamp(q);
        return (float) (1 - k * k * k);
    }

    // ================================================================ star-rail

    private static final class Rail {
        static final float END = 1200, DASH_T1 = 250, DASH_DIST = 4.5f, LIFT = 0.9f;
        static final int SEED = 41;
        final Entity caster;
        final Frame frame;
        final double start;
        /** The dash as it happened: where the caster passed, from the departure, and when. */
        final List<Vec3> path = new ArrayList<>();
        final List<Float> passed = new ArrayList<>();
        final PixStrip strip = new PixStrip((int) Math.ceil(GalaxyPixels.RAIL_LEN * 2 * PixStrip.PPB) + 2, GalaxyPixels.RAIL_ROWS,
                1.0f, GalaxyPixels.PAL);
        final PixelCanvas gate = PixelCanvas.obtain(GalaxyPixels.GATE_W, GalaxyPixels.GATE_W);
        final List<Streak> streaks = new ArrayList<>();
        final float[] streakBorn = new float[22];

        record Streak(PixStrip strip, float x, float y, float z, float life, int i) {}

        Rail(Entity caster, Frame frame, double start) {
            this.caster = caster;
            this.frame = frame;
            this.start = start;
            path.add(frame.eye.add(0, LIFT - 1.62, 0));
            passed.add(0f);
            for (int i = 0; i < 22; i++) {
                float an = h32(i, 3, SEED) * 6.2832f, r = 0.75f + 0.75f * h32(i, 4, SEED);
                streaks.add(new Streak(new PixStrip(26, 2, 1.4f, GalaxyPixels.PAL), GalaxyPixels.GATE_X + (float) Math.cos(an) * r,
                        GalaxyPixels.GATE_Y + (float) Math.sin(an) * r * 0.8f, -0.6f - 4.4f * h32(i, 5, SEED),
                        260 + 220 * h32(i, 6, SEED), i));
                streakBorn[i] = Float.NaN;
            }
        }

        /** How far along the cast's facing the caster has come. */
        float progress() {
            Vec3 d = path.get(path.size() - 1).subtract(path.get(0));
            return (float) (d.x * frame.f.x + d.z * frame.f.z);
        }

        void track(float t, float partial) {
            if (t > DASH_T1 + 120 || !caster.isAlive() || caster.isRemoved()) return;
            Vec3 p = caster.getPosition(partial).add(0, LIFT, 0);
            if (p.distanceToSqr(path.get(path.size() - 1)) > 0.04 * 0.04) {
                path.add(p);
                passed.add(Math.max(passed.get(passed.size() - 1), t));
            }
        }

        void render(MultiBufferSource.BufferSource buffers, Matrix4f m, Vec3 eye, Vector3f right, Vector3f up, float t,
                float partial) {
            if (t < 0) return;
            track(t, partial);
            // The rail is laid behind the caster as they pass, from where they set off.
            float arc = 0;
            for (int i = 1; i < path.size(); i++) arc += (float) path.get(i).distanceTo(path.get(i - 1));
            float ahead = t < DASH_T1 ? DASH_DIST * (1 - t / DASH_T1) : 0;
            float len = Math.max(0.5f, arc + ahead) * PixStrip.PPB;
            if (path.size() >= 2) {
                strip.draw(buffers, m, eye, path, passed, t,
                        (a, j, age, ft) -> GalaxyPixels.rail(a, j, ft, ft - age, DASH_T1, len, GalaxyPixels.RAIL_ROWS, SEED));
                strip.endBatch(buffers);
            }
            // The ring at the departure the caster bursts out of.
            if (t < 300) {
                int frameT = (int) Math.floor(t / 20) * 20 + 10;
                if (frameT != gate.frame) {
                    gate.frame = frameT;
                    gate.grid.clear();
                    GalaxyPixels.gate(gate.grid, frameT, SEED);
                    gate.upload(gate.grid, GalaxyPixels.PAL);
                }
                Vector3f c = rel(frame.at(0, GalaxyPixels.GATE_Y, 0.45f), eye);
                float half = GalaxyPixels.GATE_W / PixStrip.PPB / 2;
                gate.quad(buffers, m, c, new Vector3f(frame.r).mul(half), new Vector3f(0, -half, 0), 1);
                buffers.endBatch(gate.type());
            }
            // Star streaks the caster tears loose as they pass, stretched back along the dash.
            float done = progress();
            for (Streak s : streaks) {
                if (Float.isNaN(streakBorn[s.i])) {
                    if (done < -s.z - 0.3f || t > DASH_T1 + 120) continue;
                    streakBorn[s.i] = t;
                }
                float k = t - streakBorn[s.i];
                if (k > s.life) continue;
                float blur = k < 60 ? 0.25f + 0.45f * k / 60 : Math.max(0.07f, 0.7f * (1 - (k - 60) / 90));
                boolean after = k > 150;
                if (after && Math.sin(t / 41 + s.i * 1.7) < -0.2) continue;
                Vec3 p0 = frame.at(s.x, s.y, s.z);
                s.strip.draw(buffers, m, eye, List.of(p0, frame.at(s.x, s.y, s.z + blur)), List.of(0f, 0f), t,
                        (a, j, age, ft) -> after ? (a < 1.5f ? (s.i % 3 != 0 ? 1 : 0) : Float.NaN) : GalaxyPixels.streak(a));
                s.strip.endBatch(buffers);
            }
            if (t < 160) glow(buffers, m, rel(frame.at(0, GalaxyPixels.GATE_Y, 0.45f), eye), right, up, 1.1f, 0x6A44D8,
                    0.4f * (1 - t / 160));
            if (t < DASH_T1 + 40) glow(buffers, m, rel(path.get(path.size() - 1), eye), right, up, 0.6f, 0x8A62F0, 0.35f);
            if (t > DASH_T1 - 30 && t < DASH_T1 + 200) {
                float q = (t - DASH_T1 + 30) / 230;
                glow(buffers, m, rel(path.get(path.size() - 1), eye), right, up, 0.9f, 0x7FD8FF, 0.4f * (float) Math.sin(Math.PI * q));
            }
        }

        void close() {
            strip.close();
            gate.release();
            streaks.forEach(s -> s.strip.close());
        }
    }

    // ================================================================ judgement

    private record Star(float land, float fly, float size, float[] to, float roll, int seed) {}

    private static final Star[] STARS = {
            new Star(1600, 1000, 1.0f, new float[] {-2.2f, -1.62f, -2.6f}, 0.8f, 11),
            new Star(2200, 1150, 1.3f, new float[] {2.4f, -1.62f, -2.3f}, -0.7f, 23),
            new Star(2800, 1300, 1.9f, new float[] {0.2f, -1.62f, -3.2f}, 0.5f, 37)};
    /** The falling body is drawn larger than its landing, so it looms as it comes. */
    private static final float BODY = 1.5f;
    private static final int SHEATH_W = 64, SHEATH_H = 128;
    private static final float[][] INNER = {{0.42f, -0.72f}, {0.62f, -0.45f}, {0.72f, -0.05f}, {0.66f, 0.45f}, {0.5f, 1},
            {0.3f, 1.7f}, {0.12f, 2.5f}, {0.02f, 3.2f}};
    private static final float[][] OUTER = {{0.5f, -0.66f}, {0.74f, -0.35f}, {0.86f, 0.1f}, {0.8f, 0.7f}, {0.62f, 1.4f},
            {0.4f, 2.4f}, {0.18f, 3.5f}, {0.03f, 4.6f}};
    private static final int[] PILLAR_RAMP = {0xC4EEFF, 0x7FD0FF, 0x5EA6EF, 0x6A78F0, 0x8E6CF0};
    private static final int[] WALL_RAMP = {0xFFFFFF, 0xE4F6FF, 0x9EE6FF, 0x6FB8FF, 0x7090F6, 0x8E6CF0, 0x9450E2, 0x6E3CCA,
            0x4A2498};
    private static final int[] BEAM_RAMP = {0xFFFFFF, 0xE4F6FF, 0x9EE6FF, 0x6FB8FF, 0x8E6CF0};
    private static final int[] RIM_RAMP = {0xE4F6FF, 0x9EE6FF, 0x6FB8FF, 0x8E6CF0, 0x9450E2};
    private static final int[] TRAIL_COLOURS = {0xFFFFFF, 0xE4F6FF, 0x9EE6FF, 0x6FB8FF, 0xE07CFF, 0xB46CFF, 0x8452E8, 0x5636B8};
    /** Rock (white-hot cooling to violet stone), crystal, ice crystal and earth, hottest first. */
    private static final int[][] DEBRIS = {{0xE4F6FF, 0x9EE6FF, 0x8E6CF0, 0x4F3C80, 0x3D2D6C},
            {0xF4E2FF, 0xDCB8FF, 0xB98AF0, 0x9B6CF0, 0x7A4CD6}, {0xF0FCFF, 0xC4EEFF, 0x8ED4FF, 0x5EA6EF, 0x4B70CC},
            {0xE4F6FF, 0x9E7A52, 0x866043, 0x6B4A2F, 0x5A3E28}};
    private static final int[] ORBIT_COLOURS = {0xFFFFFF, 0xE4F6FF, 0x9EE6FF, 0x6FB8FF, 0x8E6CF0};
    private static final float GRAVITY = 20;

    private static final class Judgement {
        static final float END = 4600;
        final Entity caster;
        final Frame frame;
        final double start;
        final int seed;
        final Meteor[] meteors = new Meteor[3];
        final Tex rift = Tex.obtain(GalaxyPixels.RIFT_W, GalaxyPixels.RIFT_H);
        final Tex beam = Tex.obtain(16, 64), rim = Tex.obtain(128, 4), pulseWall = Tex.obtain(128, 16);
        final PixelCanvas disc = PixelCanvas.obtain(GalaxyPixels.discWidth(), GalaxyPixels.discWidth());
        /** The star the rift seals into. */
        final PixelCanvas sealStar = PixelCanvas.obtain(5, 5);
        final byte[] inside = new byte[GalaxyPixels.RIFT_W * GalaxyPixels.RIFT_H];
        /** The rift's ribbon: per column, centre and half-width side vector in world space. */
        final Vec3[] ribbonCentre = new Vec3[65];
        final Vector3f[] ribbonSide = new Vector3f[65];
        final float[][] emerge = new float[3][];
        int pulseFrame = Integer.MIN_VALUE;
        final boolean[] kicked = new boolean[3];

        Judgement(Entity caster, Frame frame, double start, int seed) {
            this.caster = caster;
            this.frame = frame;
            this.start = start;
            this.seed = seed;
            float arc = 0;
            for (int i = 0; i < 64; i++) arc += dist(GalaxyPixels.riftPoint(i / 64f), GalaxyPixels.riftPoint((i + 1) / 64f));
            float hw = GalaxyPixels.RIFT_H / 2f / (GalaxyPixels.RIFT_W / arc);
            for (int i = 0; i <= 64; i++) {
                float u = i / 64f;
                float[] p = GalaxyPixels.riftPoint(u), a = GalaxyPixels.riftPoint(Math.min(1, u + 0.01f)),
                        b = GalaxyPixels.riftPoint(Math.max(0, u - 0.01f));
                Vector3f tg = new Vector3f(a[0] - b[0], a[1] - b[1], a[2] - b[2]).normalize();
                Vector3f toEye = new Vector3f(-p[0], -p[1], -p[2]).normalize();
                Vector3f side = new Vector3f(tg).cross(toEye).normalize(hw);
                ribbonCentre[i] = frame.at(p);
                ribbonSide[i] = frame.dir(side.x, side.y, side.z);
            }
            for (int i = 0; i < 3; i++) {
                meteors[i] = new Meteor(STARS[i], frame.at(GalaxyPixels.riftPoint(GalaxyPixels.RIFT_EMERGE[i])));
                emerge[i] = new float[] {GalaxyPixels.RIFT_EMERGE[i], STARS[i].land - STARS[i].fly};
            }
        }

        private static float dist(float[] a, float[] b) {
            return (float) Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
        }

        /** The caster's feet now, or where they stood when it is gone. */
        Vec3 feet() {
            return caster.isAlive() && !caster.isRemoved() ? caster.position() : frame.eye.subtract(0, 1.62, 0);
        }

        void render(MultiBufferSource.BufferSource buffers, Matrix4f m, Camera camera, ClientLevel level, Vector3f right,
                Vector3f up, float t, boolean post) {
            if (t < 0) return;
            Vec3 eye = camera.getPosition();
            List<float[]> boxes = new ArrayList<>();
            renderDisc(buffers, m, eye, right, up, t, boxes);
            renderRift(buffers, m, camera, right, up, t, boxes);
            for (int i = 0; i < 3; i++) meteors[i].render(this, buffers, m, camera, level, right, up, t, boxes, post, i);
            // Solid pieces: rock, crystal, motes and the star trails.
            if (!boxes.isEmpty()) {
                VertexConsumer out = buffers.getBuffer(PixelCanvas.squares());
                Quaternionf q = new Quaternionf();
                for (float[] b : boxes) {
                    q.fromAxisAngleRad(b[3], b[4], b[5], b[6]);
                    box(out, m, new Vector3f(b[0], b[1], b[2]), q, b[7], b[8], b[9], (int) b[10]);
                }
                buffers.endBatch(PixelCanvas.squares());
            }
        }

        /** A box for the solid batch: centre (relative to the camera), rotation axis and angle, size, colour. */
        static void addBox(List<float[]> boxes, Vector3f c, Vector3f axis, float angle, float sx, float sy, float sz, int rgb) {
            Vector3f a = axis.lengthSquared() < 1.0E-8f ? new Vector3f(0, 1, 0) : new Vector3f(axis).normalize();
            boxes.add(new float[] {c.x, c.y, c.z, a.x, a.y, a.z, angle, sx, sy, sz, rgb});
        }

        void renderDisc(MultiBufferSource.BufferSource buffers, Matrix4f m, Vec3 eye, Vector3f right, Vector3f up, float t,
                List<float[]> boxes) {
            float k = t - GalaxyPixels.DISC_CAST;
            if (k < 0 || t > GalaxyPixels.DISC_END + 300) return;
            Vec3 feet = feet();
            Vector3f ctr = rel(feet, eye);
            int frameT = (int) Math.floor(t / 20) * 20 + 10;
            // The landings from the disc's middle, in the disc's own axes (x right, z back).
            double[][] lands = new double[3][];
            for (int i = 0; i < 3; i++) {
                Vec3 l = meteors[i] == null ? null : meteors[i].landed;
                if (l == null) {
                    lands = new double[0][];
                    break;
                }
                double dx = l.x - feet.x, dz = l.z - feet.z;
                lands[i] = new double[] {dx * frame.r.x + dz * frame.r.z, -(dx * frame.f.x + dz * frame.f.z)};
            }
            if (frameT != disc.frame) {
                disc.frame = frameT;
                System.arraycopy(GalaxyPixels.disc(frameT, 3, lands), 0, disc.grid.a, 0, disc.grid.a.length);
                disc.upload(disc.grid, GalaxyPixels.PAL);
            }
            float half = GalaxyPixels.discWidth() / PixelCanvas.TEXELS_PER_BLOCK / 2;
            disc.quad(buffers, m, new Vector3f(ctr).add(0, 0.03f, 0), new Vector3f(frame.r).mul(half),
                    new Vector3f(frame.f).mul(-half), 1);
            buffers.endBatch(disc.type());
            float grow = Math.min(1, k / GalaxyPixels.DISC_GROW);
            float collapse = GalaxyPixels.discCollapse(t), fade = 1 - collapse;
            float bigR = 4 * (1 - (float) Math.pow(1 - grow, 3)) * (1 - (float) Math.pow(collapse, 2.2)), pulse = GalaxyPixels.discPulse(t);
            // The close: a cold light on each bead running in and each knot it left, a cold burst as they meet,
            // and a point of white as the middle star flares.
            if (t >= GalaxyPixels.FIN_LINES && t < GalaxyPixels.FIN_ARRIVE && lands.length == 3) {
                float pr = (float) GalaxyPixels.finLines(t), q = (t - GalaxyPixels.FIN_LINES) / (GalaxyPixels.FIN_ARRIVE - GalaxyPixels.FIN_LINES);
                for (double[] l : lands) {
                    Vector3f knot = new Vector3f(ctr).add(new Vector3f(frame.r).mul((float) l[0])).add(new Vector3f(frame.f).mul((float) -l[1]))
                            .add(0, 0.15f, 0);
                    Vector3f bead = new Vector3f(knot).lerp(new Vector3f(ctr).add(0, 0.15f, 0), pr);
                    glow(buffers, m, bead, right, up, 0.9f, 0xE4F6FF, 0.7f);
                    glow(buffers, m, knot, right, up, 1.2f, 0x9EE6FF, 0.5f * (1 - q * 0.6f));
                }
            }
            float arrive = t - GalaxyPixels.FIN_ARRIVE;
            if (arrive >= 0 && arrive < 220) glow(buffers, m, new Vector3f(ctr).add(0, 0.25f, 0), right, up, 2.4f, 0xE4F6FF, 0.6f * (1 - arrive / 220));
            float flare = (t - GalaxyPixels.FIN_FLARE) / GalaxyPixels.FIN_FLARE_LEN;
            if (flare >= 0 && flare < 1) glow(buffers, m, new Vector3f(ctr).add(0, 0.2f, 0), right, up, 1.4f * (1 - flare * 0.5f), 0xFFFFFF,
                    0.55f * (1 - flare));
            if (bigR < 0.05f) return;
            // The rim: a thin band of light standing on the ground.
            if (rim.frame != frameT) {
                rim.frame = frameT;
                byte[] g = new byte[128 * 4];
                for (int x = 0; x < 128; x++) {
                    for (int y = 0; y < 4; y++) g[y * 128 + x] = (byte) (y == 0 ? (pulse > 0.3f ? 0 : 1) : ((x + (int) Math.floor(t / 60)) % 9 < 5 ? 2 : 3));
                }
                rim.lightGrid(g, RIM_RAMP);
            }
            if (bigR > 0.01f) {
                Ring.cylinder(64).draw(buffers.getBuffer(rim.light), m, place(new Vector3f(ctr).add(0, 0.05f, 0), null, bigR, 0.1f, bigR),
                        new Vector3f(), shell(false, 0.8f * fade), 0, 1, null);
                buffers.endBatch(rim.light);
            }
            // As each star lands a wall of light rises along the reach and cools.
            for (float pt : GalaxyPixels.DISC_PULSES) {
                float a = t - pt;
                if (a < 0 || a >= 240) continue;
                float q = a / 240, hh = 0.2f + 1.5f * (1 - (1 - q) * (1 - q));
                if (pulseFrame != frameT) {
                    pulseFrame = frameT;
                    pulseWall.lightGrid(GalaxyPixels.wall(128, 16, a * 1.6f, (int) pt), WALL_RAMP);
                }
                Ring.cylinder(64).draw(buffers.getBuffer(pulseWall.light), m, place(new Vector3f(ctr).add(0, hh / 2, 0), null, 4, hh, 4),
                        new Vector3f(), shell(false, (1 - q) * (1 - q)), 0, 1, null);
                buffers.endBatch(pulseWall.light);
            }
            // Eight stars running round the rim, each with a fading tail.
            float ang = k / 1000 * 1.4f;
            for (int j = 0; j < 8; j++) {
                for (int tr = 0; tr < 5; tr++) {
                    float a = ang + j * 0.7854f - tr * 0.07f, rr = bigR - 0.02f;
                    float y = 0.3f + 0.08f * (float) Math.sin(k / 1000 * 4 + j) + (pulse > 0 ? 0.25f * pulse : 0);
                    float sz = (tr == 0 ? 2.2f : 1.6f - tr * 0.25f) / 16 * fade;
                    if (sz <= 0) continue;
                    addBox(boxes, new Vector3f(ctr).add((float) Math.cos(a) * rr, y, (float) Math.sin(a) * rr), new Vector3f(0, 1, 0),
                            a * 2 + j, sz, sz, sz, ORBIT_COLOURS[tr]);
                }
            }
            if (pulse > 0) glow(buffers, m, new Vector3f(ctr).add(0, 0.2f, 0), right, up, 3.5f, 0x8A62F0, 0.3f * pulse);
        }

        void renderRift(MultiBufferSource.BufferSource buffers, Matrix4f m, Camera camera, Vector3f right, Vector3f up, float t,
                List<float[]> boxes) {
            Vec3 eye = camera.getPosition();
            float close = GalaxyPixels.RIFT_CLOSE;
            Vector3f mid = rel(frame.at(GalaxyPixels.riftPoint(0.5f)), eye);
            if (t >= 70 && t < close + 260) {
                int frameT = (int) Math.floor(t / 20) * 20 + 10;
                if (frameT != rift.frame) {
                    rift.frame = frameT;
                    paintRift(frameT, eye);
                }
                VertexConsumer out = buffers.getBuffer(rift.solid);
                for (int i = 0; i < 64; i++) {
                    Vector3f a = rel(ribbonCentre[i], eye), b = rel(ribbonCentre[i + 1], eye);
                    Vector3f sa = ribbonSide[i], sb = ribbonSide[i + 1];
                    float u0 = i / 64f, u1 = (i + 1) / 64f;
                    Vector3f a0 = new Vector3f(a).sub(sa), a1 = new Vector3f(a).add(sa), b0 = new Vector3f(b).sub(sb), b1 = new Vector3f(b).add(sb);
                    ribbon(out, m, a0, u0, 0, b0, u1, 0, b1, u1, 1, a1, u0, 1);
                    ribbon(out, m, a1, u0, 1, b1, u1, 1, b0, u1, 0, a0, u0, 0);
                }
                buffers.endBatch(rift.solid);
            }
            // Sealed, the seam draws into one star that blinks a few times and goes out.
            float sealed = t - close - 170;
            if (sealed >= 0 && sealed < 560) {
                float f = sealed / 560;
                boolean on = ((int) (sealed / 80)) % 2 == 0;
                if (sealStar.frame != 1) {
                    sealStar.frame = 1;
                    java.util.Arrays.fill(sealStar.grid.a, (byte) -1);
                    sealStar.grid.a[2 * 5 + 2] = 0;
                    for (int[] p : new int[][] {{1, 2}, {3, 2}, {2, 1}, {2, 3}}) sealStar.grid.a[p[1] * 5 + p[0]] = 1;
                    for (int[] p : new int[][] {{0, 2}, {4, 2}, {2, 0}, {2, 4}}) sealStar.grid.a[p[1] * 5 + p[0]] = 2;
                    sealStar.upload(sealStar.grid, GalaxyPixels.PAL);
                }
                float half = 1.6f * (sealed < 80 ? sealed / 80 : 1) * (1 - 0.55f * f);
                if ((on || f < 0.4f) && f < 0.92f) {
                    sealStar.quad(buffers, m, mid, new Vector3f(right).mul(half), new Vector3f(up).mul(-half), 1);
                    buffers.endBatch(sealStar.type());
                }
                glow(buffers, m, mid, right, up, 7 * (1 - 0.5f * f), 0xBFEFFF, 0.5f * (1 - f));
            }
            // The rift's light: a flash where the beam strikes, then violet light along it and a burst at each break-out.
            if (t >= 60 && t < 200) glow(buffers, m, mid, right, up, 5 + 10 * (t - 60) / 140, 0xE4F6FF, 0.8f * (1 - (t - 60) / 140));
            if (t >= 100 && t < close + 200) {
                float k = Math.min(1, (t - 100) / 150) * (t > close ? Math.max(0, 1 - (t - close) / 200) : 1);
                for (float u : new float[] {0.15f, 0.38f, 0.62f, 0.85f}) {
                    glow(buffers, m, rel(frame.at(GalaxyPixels.riftPoint(u)), eye), right, up, 14, 0x7A52F0, 0.36f * k);
                }
                for (float[] em : emerge) {
                    float kk = t - em[1];
                    float kd = GalaxyPixels.METEOR_KINDLE;
                    if (kk > -kd && kk < 120) {
                        float e = kk < 0 ? (kk + kd) / kd : 1 - kk / 120;
                        glow(buffers, m, rel(frame.at(GalaxyPixels.riftPoint(em[0])), eye), right, up, 5 + 5 * e,
                                kk < -160 ? 0x9A6CF0 : 0xBFEFFF, 0.75f * e * e);
                    }
                }
            }
            // The beam from the raised blade to the rift's middle.
            if (t >= 40 && t < 280) {
                Vector3f tip = bladeTip(camera, start + t);
                float reach = Math.min(1, (t - 40) / 25);
                Vector3f end = new Vector3f(tip).lerp(mid, reach);
                float len = tip.distance(end), th = (t < 200 ? 1 : 1 - (t - 200) / 80) * 0.2f;
                int frameT = (int) Math.floor(t / 20) * 20 + 10;
                if (beam.frame != frameT) {
                    beam.frame = frameT;
                    beam.lightGrid(GalaxyPixels.pillar(16, 64, frameT, 9), BEAM_RAMP);
                }
                if (len > 0.01f) {
                    Quaternionf q = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), new Vector3f(end).sub(tip).normalize());
                    Ring.cylinder(12).draw(buffers.getBuffer(beam.light), m, place(new Vector3f(tip).lerp(end, 0.5f), q, th, len, th),
                            new Vector3f(), shell(true, 1), 0, 1, null);
                    buffers.endBatch(beam.light);
                }
                if (t < 220) {
                    glow(buffers, m, tip, right, up, 0.9f, 0xFFFFFF, 0.8f);
                    SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.STAR.add()), m, tip, right, up, 0.32f, t / 1000 * 3, 0xFFFFFF, 1);
                }
            }
            // Star dust falling from the rift's edges.
            if (t >= 110 && t < close + 300) {
                Vector3f axis = new Vector3f(1, 1, 0);
                for (int i = 0; i < 240; i++) {
                    float tb = 110 + i * 6, k = t - tb, life = 500 + 300 * h32(i, 2, 5);
                    if (k < 0 || k > life) continue;
                    if (t > close && tb < close && h32(i, 9, 5) < 0.5f) continue;
                    float kk = k / 1000, u = 0.06f + 0.88f * h32(i, 1, 5);
                    float[] p = GalaxyPixels.riftPoint(u);
                    float py = p[1] - (0.6f * h32(i, 3, 5) + kk * (2.5f + 3 * h32(i, 4, 5)) + kk * kk * 3);
                    float px = p[0] + (h32(i, 5, 5) - 0.5f) * kk * 2;
                    float sz = (1 + h32(i, 6, 5)) / 16 * (1 - k / life * 0.6f) * 3;
                    int col = k < life * 0.35f ? 0xFFFFFF : h32(i, 7, 5) > 0.5f ? 0x9EE6FF : 0xB46CFF;
                    addBox(boxes, rel(frame.at(px, py, p[2]), eye), axis, kk * 8 + i, sz, sz, sz, col);
                }
            }
        }

        /** The true tip for the caster's own first-person blade, otherwise where the raised blade's tip would be. */
        Vector3f bladeTip(Camera camera, double now) {
            var mc = Minecraft.getInstance();
            Vector3f v = caster == mc.player && mc.options.getCameraType().isFirstPerson() ? GalaxySwordHands.tipView(now) : null;
            if (v != null) {
                Vector3f look = new Vector3f(camera.getLookVector()), r = new Vector3f(camera.getLeftVector()).negate(),
                        u = new Vector3f(camera.getUpVector());
                return r.mul(v.x).add(u.mul(v.y)).add(look.mul(-v.z));
            }
            Vec3 tipW = caster.getEyePosition().add(frame.r.x * 0.25 + frame.f.x * 0.5, 0.45, frame.r.z * 0.25 + frame.f.z * 0.5);
            return rel(tipW, camera.getPosition());
        }

        private static void ribbon(VertexConsumer out, Matrix4f m, Vector3f a, float ua, float va, Vector3f b, float ub, float vb,
                Vector3f c, float uc, float vc, Vector3f d, float ud, float vd) {
            PortVertex.of(out).addVertex(m, a.x, a.y, a.z).setColor(255, 255, 255, 255).setUv(ua, va).setLight(0xF000F0).endVertex();
            PortVertex.of(out).addVertex(m, b.x, b.y, b.z).setColor(255, 255, 255, 255).setUv(ub, vb).setLight(0xF000F0).endVertex();
            PortVertex.of(out).addVertex(m, c.x, c.y, c.z).setColor(255, 255, 255, 255).setUv(uc, vc).setLight(0xF000F0).endVertex();
            PortVertex.of(out).addVertex(m, d.x, d.y, d.z).setColor(255, 255, 255, 255).setUv(ud, vd).setLight(0xF000F0).endVertex();
        }

        /**
         * The rift's texture: rim and cracks on the palette, and inside a window on a starfield fixed
         * at infinity, looked up by the direction from the eye, so it reads as a hole in the sky.
         */
        void paintRift(float t, Vec3 eye) {
            NativeImage img = rift.image();
            if (img == null) return;
            int w = GalaxyPixels.RIFT_W, h = GalaxyPixels.RIFT_H;
            byte[] g = GalaxyPixels.rift(t, 7, emerge, inside);
            float time = t / 1000;
            for (int x = 0; x < w; x++) {
                float fx = (x + 0.5f) / w * 64;
                int i0 = Math.min(63, (int) fx);
                float f = fx - i0;
                Vec3 c = ribbonCentre[i0].lerp(ribbonCentre[i0 + 1], f);
                Vector3f side = new Vector3f(ribbonSide[i0]).lerp(ribbonSide[i0 + 1], f);
                for (int y = 0; y < h; y++) {
                    int o = y * w + x, idx = g[o];
                    if (idx < 0) {
                        img.setPixelRGBA(x, y, 0);
                        continue;
                    }
                    int rgb;
                    if (inside[o] != 0) {
                        float sgn = -1 + 2 * (y + 0.5f) / h;
                        double dx = c.x + side.x * sgn - eye.x, dy = c.y + side.y * sgn - eye.y, dz = c.z + side.z * sgn - eye.z;
                        double l = Math.sqrt(dx * dx + dy * dy + dz * dz);
                        dx /= l;
                        dy /= l;
                        dz /= l;
                        double ar = dx * frame.r.x + dz * frame.r.z, af = dx * frame.f.x + dz * frame.f.z;
                        rgb = starfield((float) Math.atan2(ar, af), (float) Math.asin(Math.max(-1, Math.min(1, dy))), idx, time);
                    } else {
                        rgb = GalaxyPixels.PAL[Math.min(idx, GalaxyPixels.PAL.length - 1)];
                    }
                    img.setPixelRGBA(x, y, 0xFF000000 | (rgb & 0xFF) << 16 | (rgb & 0xFF00) | (rgb >> 16 & 0xFF));
                }
            }
            rift.texture.upload();
        }

        private static float hs(float x, float y) {
            double v = Math.sin(x * 127.1 + y * 311.7) * 43758.5453;
            return (float) (v - Math.floor(v));
        }

        private static float vn(float x, float y) {
            float ix = (float) Math.floor(x), iy = (float) Math.floor(y), fx = x - ix, fy = y - iy;
            fx = fx * fx * (3 - 2 * fx);
            fy = fy * fy * (3 - 2 * fy);
            float a = hs(ix, iy), b = hs(ix + 1, iy), c = hs(ix, iy + 1), d = hs(ix + 1, iy + 1);
            return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fy;
        }

        private static int starfield(float yaw, float pitch, int depth, float time) {
            float cx = (float) Math.floor(yaw * 300), cy = (float) Math.floor(pitch * 300);
            float n = 0.62f * vn(cx * 0.045f + time * 0.9f, cy * 0.045f) + 0.38f * vn(cx * 0.11f, cy * 0.11f - time * 1.3f);
            n += 0.32f * (1 - depth / 3f);
            int col = n < 0.5f ? 0x08051A : n < 0.64f ? 0x140D3D : n < 0.78f ? 0x2E1A70 : n < 0.9f ? 0x5C33A8 : 0x996BFA;
            float h = hs(cx, cy);
            if (h > 0.986f) col = h > 0.997f ? 0xFFFFFF : h > 0.992f ? 0x9EE6FF : 0xC9A3FF;
            float arm = Math.max(Math.max(hs(cx + 1, cy), hs(cx - 1, cy)), Math.max(hs(cx, cy + 1), hs(cx, cy - 1)));
            if (arm > 0.9985f) col = 0x9EE6FF;
            return col;
        }

        void close() {
            for (Meteor mt : meteors) mt.close();
            rift.release();
            beam.release();
            rim.release();
            pulseWall.release();
            disc.release();
            sealStar.release();
        }
    }

    private static final class Meteor {
        final Star star;
        final Vec3 from;
        @Nullable Vec3 landed;
        final Tex inner = Tex.obtain(SHEATH_W, SHEATH_H * 2), outer = Tex.obtain(SHEATH_W, SHEATH_H * 2);
        final Tex pillar = Tex.obtain(32, 64), wall = Tex.obtain(96, 16);
        @Nullable PixelCanvas ground, mark;
        final Ring innerRing, outerRing;
        final int markR;
        boolean roared, kindled, struck;
        int shakeBucket = -1;

        Meteor(Star star, Vec3 from) {
            this.star = star;
            this.from = from;
            markR = Math.round(1.3f * star.size * 16);
            innerRing = new Ring(scaled(INNER, star.size * BODY), 20);
            outerRing = new Ring(scaled(OUTER, star.size * BODY), 20);
        }

        private static float[][] scaled(float[][] p, float s) {
            float[][] o = new float[p.length][];
            for (int i = 0; i < p.length; i++) o[i] = new float[] {p[i][0] * s, p[i][1] * s};
            return o;
        }

        /** Where it lands: offset from the caster's feet as cast, down to the ground. */
        Vec3 target(Judgement j, ClientLevel level) {
            if (landed != null) return landed;
            Vec3 feet = j.feet();
            Vec3 p = feet.add(j.frame.r.x * star.to[0] - j.frame.f.x * star.to[2], 0, j.frame.r.z * star.to[0] - j.frame.f.z * star.to[2]);
            var hit = level.clip(new ClipContext(p.add(0, 2, 0), p.add(0, -6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                    j.caster));
            return hit.getType() == HitResult.Type.MISS ? p : hit.getLocation();
        }

        Vec3 at(Vec3 to, float t) {
            // Slow out of the rift, gathering weight all the way down.
            float u = clamp((t - (star.land - star.fly)) / star.fly), q = 0.3f * u + 0.7f * u * u;
            return from.lerp(to, q);
        }

        void render(Judgement j, MultiBufferSource.BufferSource buffers, Matrix4f m, Camera camera, ClientLevel level,
                Vector3f right, Vector3f up, float t, List<float[]> boxes, boolean post, int index) {
            float t0 = star.land - star.fly;
            if (t < t0) {
                kindle(j, buffers, m, camera, level, right, up, t, t0);
                return;
            }
            Vec3 eye = camera.getPosition();
            float age = t - star.land, s = star.size * BODY;
            Vec3 to = target(j, level);
            if (!roared) {
                roared = true;
                roar(level, eye, at(to, t));
            }
            if (age >= 0 && landed == null) landed = to;
            Vector3f dir = rel(to, from).normalize();
            int frameT = (int) Math.floor(t / 20) * 20 + 10;
            if (age >= 0) impact(j, buffers, m, camera, right, up, age, boxes, post, index);
            else {
                warn(j, buffers, m, eye, to, right, up, t, (t - t0) / star.fly, post);
                Vec3 pw = at(to, t);
                Vector3f p = rel(pw, eye);
                Quaternionf q = new Quaternionf().rotationTo(new Vector3f(0, -1, 0), dir);
                q.premul(new Quaternionf().rotationAxis((float) (star.roll * t / 1000 * Math.PI * 2), dir));
                drawModel(buffers, m, p, q, s);
                paintSheath(inner, frameT, star.seed, true, q, p);
                paintSheath(outer, frameT, star.seed + 50, false, q, p);
                Matrix4f toWorld = place(p, q, 1, 1, 1);
                float time = frameT / 1000f;
                drawSheath(buffers, m, inner, innerRing, toWorld, 0.07f, time, s);
                drawSheath(buffers, m, outer, outerRing, toWorld, 0.05f, time, s);
                glow(buffers, m, new Vector3f(dir).mul(0.7f * s).add(p), right, up, 0.7f * s, 0xFFFFFF, 0.45f);
                glow(buffers, m, new Vector3f(dir).mul(-0.3f * s).add(p), right, up, 1.6f * s, 0x7FD8FF, 0.18f);
                glow(buffers, m, new Vector3f(dir).mul(-0.8f * s).add(p), right, up, 2.8f * s, 0x7A52F0, 0.35f);
            }
            // The voxel tail: thrown from the sheath's end, falling behind, tumbling, shrinking and cooling.
            int n = (int) Math.floor(star.fly / 2);
            float speed = (float) from.distanceTo(to) / star.fly;
            for (int i = 0; i < n; i++) {
                float tb = t0 + i * 2, life = 360 + 420 * h32(i, star.seed, 1), k = t - tb;
                if (k < 0 || k > life) continue;
                float f = k / life, kk = k / 1000;
                Vector3f side = new Vector3f(h32(i, star.seed, 2) - 0.5f, h32(i, star.seed, 3) - 0.5f, h32(i, star.seed, 4) - 0.5f);
                side.sub(new Vector3f(dir).mul(side.dot(dir)));
                if (side.lengthSquared() < 1.0E-8f) side.set(1, 0, 0);
                side.normalize();
                Vector3f p = rel(at(to, tb), eye).add(new Vector3f(dir).mul(-(1.1f + 1.3f * h32(i, star.seed, 9)) * s))
                        .add(new Vector3f(side).mul((0.15f + 0.45f * h32(i, star.seed, 5)) * s + kk * (0.8f + 1.4f * h32(i, star.seed, 6))));
                p.add(new Vector3f(dir).mul(speed * 1000 * kk * 0.06f));
                p.y -= kk * kk * 2.5f;
                float sz = (1 + 2.2f * h32(i, star.seed, 7)) / 16 * s * (1 - f * 0.65f);
                float r8 = h32(i, star.seed, 8);
                int ci = Math.min(7, (int) Math.floor(f * 4.5f + (r8 > 0.95f ? 1 : 3 + r8 * 1.5f)));
                Judgement.addBox(boxes, p, new Vector3f(h32(i, 1, star.seed), h32(i, 2, star.seed), h32(i, 3, star.seed)), kk * 9 + i,
                        sz, sz, sz, TRAIL_COLOURS[ci]);
            }
        }

        /**
         * Before it breaks out the star kindles deep in the rift: it lights up small and far behind,
         * swells and is pushed forward onto the rift, violet turning to ice.
         */
        void kindle(Judgement j, MultiBufferSource.BufferSource buffers, Matrix4f m, Camera camera, ClientLevel level,
                Vector3f right, Vector3f up, float t, float t0) {
            float k = (t - (t0 - GalaxyPixels.METEOR_KINDLE)) / GalaxyPixels.METEOR_KINDLE;
            if (k < 0) return;
            Vec3 eye = camera.getPosition();
            if (!kindled) {
                kindled = true;
                Vec3 d = from.subtract(eye);
                double l = d.length();
                Vec3 sp = l > 6 ? eye.add(d.scale(6 / l)) : from;
                level.playLocalSound(sp.x, sp.y, sp.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 0.45f,
                        0.7f / (float) Math.sqrt(star.size), false);
            }
            float e = k * k * (3 - 2 * k), s = star.size * BODY, ks = 0.25f + 0.75f * e;
            Vec3 back = from.subtract(j.frame.eye()).normalize();
            Vector3f p = rel(from.add(back.scale(6 * (1 - e))), eye);
            Vector3f dir = rel(target(j, level), from).normalize();
            Quaternionf q = new Quaternionf().rotationTo(new Vector3f(0, -1, 0), dir);
            int frameT = (int) Math.floor(t / 20) * 20 + 10;
            drawModel(buffers, m, p, q, s * ks);
            paintSheath(inner, frameT, star.seed, true, q, p);
            paintSheath(outer, frameT, star.seed + 50, false, q, p);
            Matrix4f toWorld = place(p, q, ks, ks, ks);
            float time = frameT / 1000f;
            drawSheath(buffers, m, inner, innerRing, toWorld, 0.07f, time, s);
            drawSheath(buffers, m, outer, outerRing, toWorld, 0.05f, time, s);
            glow(buffers, m, p, right, up, (1.2f + 1.6f * e) * star.size, e < 0.6f ? 0x9A6CF0 : 0xE4F6FF, 0.25f + 0.35f * e);
        }

        /**
         * While it falls, its landing is marked on the ground: a turning ring of arcs and chevrons closing
         * in, brighter and faster as it nears, the ground lit beneath, and the view trembling harder.
         */
        void warn(Judgement j, MultiBufferSource.BufferSource buffers, Matrix4f m, Vec3 eye, Vec3 to, Vector3f right, Vector3f up,
                float t, float u, boolean post) {
            int w = 2 * markR + 8;
            if (mark == null) mark = PixelCanvas.obtain(w, w);
            int frameT = (int) Math.floor(t / 20) * 20 + 10;
            if (mark.frame != frameT) {
                mark.frame = frameT;
                byte[] g = GalaxyPixels.landMarkGrid(markR, u, frameT, star.seed);
                System.arraycopy(g, 0, mark.grid.a, 0, g.length);
                mark.upload(mark.grid, GalaxyPixels.PAL);
            }
            Vector3f c = rel(to, eye);
            float half = w / 2f / PixelCanvas.TEXELS_PER_BLOCK;
            mark.quad(buffers, m, new Vector3f(c).add(0, 0.015f, 0), new Vector3f(j.frame.r()).mul(half),
                    new Vector3f(j.frame.f()).mul(-half), 1);
            buffers.endBatch(mark.type());
            glow(buffers, m, new Vector3f(c).add(0, 0.1f, 0), right, up, 2.6f * star.size, 0x7FD8FF, 0.32f * u * u);
            int bucket = (int) (t / 100);
            if (post && u > 0.45f && bucket != shakeBucket) {
                shakeBucket = bucket;
                float d = c.length(), k = (u - 0.45f) / 0.55f;
                if (d < 20) CameraShakeState.kick(0.03f * star.size * k * k * Math.max(0, 1 - d / 20), 3, 0);
            }
        }

        /** A star breaking out: thunder and a roar of fire, toward where it is. */
        void roar(ClientLevel level, Vec3 eye, Vec3 where) {
            Vec3 d = where.subtract(eye);
            double l = d.length();
            Vec3 p = l > 6 ? eye.add(d.scale(6 / l)) : where;
            float pitch = 0.75f / (float) Math.sqrt(star.size);
            level.playLocalSound(p.x, p.y, p.z, SoundEvents.TRIDENT_THUNDER, SoundSource.PLAYERS, 0.7f, pitch, false);
            level.playLocalSound(p.x, p.y, p.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.8f, 0.45f * pitch / 0.75f, false);
        }

        void drawModel(MultiBufferSource.BufferSource buffers, Matrix4f m, Vector3f p, Quaternionf q, float s) {
            float[][] quads = meteorQuads();
            if (quads == null) return;
            VertexConsumer out = buffers.getBuffer(RenderType.text(METEOR_TEXTURE));
            Vector3f v = new Vector3f();
            for (float[] quad : quads) {
                int c = Math.round(quad[20] * 255);
                for (int k = 0; k < 4; k++) {
                    v.set(quad[k * 5], quad[k * 5 + 1], quad[k * 5 + 2]).mul(s);
                    q.transform(v).add(p);
                    PortVertex.of(out).addVertex(m, v.x, v.y, v.z).setColor(c, c, c, 255).setUv(quad[k * 5 + 3], quad[k * 5 + 4]).setLight(0xF000F0).endVertex();
                }
            }
            buffers.endBatch(RenderType.text(METEOR_TEXTURE));
        }

        /**
         * Repaints a sheath: the top half of the texture is the whole flame, the bottom half only its
         * bright streaks. A column turned away from the eye is a step darker.
         */
        void paintSheath(Tex tex, int frameT, int seed, boolean innerLayer, Quaternionf q, Vector3f p) {
            NativeImage img = tex.image();
            if (img == null) return;
            byte[] g = GalaxyPixels.sheath(SHEATH_W, SHEATH_H, frameT, seed, innerLayer);
            int[] ramp = innerLayer ? GalaxyPixels.SHEATH_INNER : GalaxyPixels.SHEATH_OUTER;
            float gain = innerLayer ? 1 : 0.8f;
            // The eye in the sheath's own frame (lathe: x = sin, z = cos).
            Vector3f lc = new Quaternionf(q).conjugate().transform(new Vector3f(p).negate());
            double camAz = Math.atan2(lc.x, lc.z);
            for (int x = 0; x < SHEATH_W; x++) {
                double az = (x + 0.5) / SHEATH_W * Math.PI * 2;
                boolean back = Math.cos(az - camAz) < -0.25;
                for (int y = 0; y < SHEATH_H; y++) {
                    int v = g[y * SHEATH_W + x];
                    if (v < 0) {
                        img.setPixelRGBA(x, y, 0);
                        img.setPixelRGBA(x, y + SHEATH_H, 0);
                        continue;
                    }
                    int idx = Math.min(ramp.length - 1, (v & 15) + (back ? 1 : 0));
                    img.setPixelRGBA(x, y, Tex.premul(ramp[idx], gain, 0.6f * gain));
                    img.setPixelRGBA(x, y + SHEATH_H, v >= 16 ? Tex.premul(ramp[idx], 0.55f * gain, 0.6f * 0.55f * gain) : 0);
                }
            }
            tex.texture.upload();
        }

        void drawSheath(MultiBufferSource.BufferSource buffers, Matrix4f m, Tex tex, Ring ring, Matrix4f toWorld, float thin,
                float time, float s) {
            Wobble wobble = (around, y) -> {
                double az = around * Math.PI * 2, k = smooth(0, 1, y / s);
                return (float) (1 + k * (0.16 * Math.sin(az * 3 + y / s * 5 - time * 11) + 0.08 * Math.sin(az * 5 - y / s * 7 + time * 7)));
            };
            VertexConsumer out = buffers.getBuffer(tex.light);
            // The flame: thin where seen face-on, thick and bright along the outline.
            ring.draw(out, m, toWorld, new Vector3f(), (d, row) -> thin + 0.3f * smooth(0.2f, 0.7f, row) + 1.1f * (float) Math.pow(1 - d, 2.2),
                    0, 0.5f, wobble);
            // Its bright streaks on top.
            ring.draw(out, m, toWorld, new Vector3f(), (d, row) -> 1, 0.5f, 1, wobble);
            buffers.endBatch(tex.light);
        }

        private static float smooth(double e0, double e1, double x) {
            double k = Math.max(0, Math.min(1, (x - e0) / (e1 - e0)));
            return (float) (k * k * (3 - 2 * k));
        }

        void impact(Judgement j, MultiBufferSource.BufferSource buffers, Matrix4f m, Camera camera, Vector3f right, Vector3f up,
                float age, List<float[]> boxes, boolean post, int index) {
            Vec3 eye = camera.getPosition();
            float s = star.size;
            Vec3 at = landed;
            if (at == null) return;
            Vector3f c = rel(at, eye);
            // It lands as the server strikes: a low blast, a crack of thunder and the ground giving way, where it hit.
            if (!struck) {
                struck = true;
                ClientLevel level = Minecraft.getInstance().level;
                if (level != null && age < 200) {
                    float pitch = 0.6f / (float) Math.sqrt(s);
                    level.playLocalSound(at.x, at.y + 0.2, at.z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.1f,
                            pitch * 0.9f, false);
                    level.playLocalSound(at.x, at.y + 0.2, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.6f, pitch,
                            false);
                    level.playLocalSound(at.x, at.y + 0.2, at.z, SoundEvents.WARDEN_ATTACK_IMPACT, SoundSource.PLAYERS, 0.9f,
                            pitch * 0.85f, false);
                }
            }
            int seed = star.seed;
            // The scar on the ground.
            if (age < 1700) {
                int bigR = (int) Math.ceil(3 * s * 16);
                if (ground == null) ground = PixelCanvas.obtain(2 * bigR, 2 * bigR);
                int frameT = (int) Math.floor(age / 20) * 20;
                if (ground.frame != frameT) {
                    ground.frame = frameT;
                    byte[] g = GalaxyPixels.impactGround(bigR, frameT, seed, s);
                    System.arraycopy(g, 0, ground.grid.a, 0, g.length);
                    ground.upload(ground.grid, GalaxyPixels.IMPACT_PAL);
                }
                float half = bigR / PixelCanvas.TEXELS_PER_BLOCK;
                ground.quad(buffers, m, new Vector3f(c).add(0, 0.02f, 0), new Vector3f(j.frame.r).mul(half),
                        new Vector3f(j.frame.f).mul(-half), 1);
                buffers.endBatch(ground.type());
            }
            int frameT = (int) Math.floor(age / 20) * 20;
            // A pillar of light shoots up and thins out.
            if (age < 300) {
                float q = age / 300, hh = 7 * s * Math.min(1, age / 50 + 0.15f), r = 0.36f * s * (float) Math.pow(1 - q, 0.7) + 0.05f;
                if (pillar.frame != frameT) {
                    pillar.frame = frameT;
                    pillar.lightGrid(GalaxyPixels.pillar(32, 64, frameT, seed), PILLAR_RAMP);
                }
                Ring.cylinder(16).draw(buffers.getBuffer(pillar.light), m, place(new Vector3f(c).add(0, hh / 2, 0), null, r, hh, r),
                        new Vector3f(), shell(true, Math.min(1, 1.25f - q)), 0, 1, null);
                buffers.endBatch(pillar.light);
            }
            // A shock wall runs out with the ring on the ground, lower and colder as it goes.
            if (age < 450) {
                float q = age / 450, r0 = 0.55f * s, rr = r0 + (3 * s - 0.15f - r0) * (1 - (float) Math.pow(1 - q, 2.4)), hh = 0.9f * s * (1 - q * 0.8f);
                if (wall.frame != frameT) {
                    wall.frame = frameT;
                    wall.lightGrid(GalaxyPixels.wall(96, 16, frameT, seed), WALL_RAMP);
                }
                Ring.cylinder(32).draw(buffers.getBuffer(wall.light), m, place(new Vector3f(c).add(0, hh / 2, 0), null, rr, hh, rr),
                        new Vector3f(), shell(false, 1 - q * q), 0, 1, null);
                buffers.endBatch(wall.light);
            }
            Vector3f pp = new Vector3f(c).add(0, 0.3f * s, 0);
            if (age < 90) glow(buffers, m, pp, right, up, 3.6f * s * (0.6f + age / 150), 0xFFFFFF, 0.6f * (1 - age / 90));
            if (age < 500) glow(buffers, m, pp, right, up, 3.2f * s, 0x7FD8FF, 0.55f * (float) Math.exp(-age / 160));
            if (age < 1200) glow(buffers, m, new Vector3f(c).add(0, 0.05f, 0), right, up, 1.6f * s, 0x8A62F0, 0.4f * (float) Math.exp(-age / 400));
            // Without the screen shock, a wide wash of pale blue light over the landing instead of its flash.
            if (!post && age < 90) {
                float flash = Math.min(0.3f, (1 - age / 90) * 0.16f * s);
                glow(buffers, m, pp, right, up, Math.max(4, pp.length() * 0.7f), 0xB3E0FF, flash);
            }
            // The shake, once, for anyone close.
            if (post && !j.kicked[index]) {
                j.kicked[index] = true;
                float d = pp.length();
                if (d < 20) CameraShakeState.kick(0.1f * s * Math.max(0, 1 - d / 20), 6, 0);
            }
            // Thrown rock, crystal and earth.
            float sq = (float) Math.sqrt(s);
            int n = Math.round(60 * s);
            for (int i = 0; i < n; i++) {
                float r1 = h32(i, seed, 21), r2 = h32(i, seed, 22), r3 = h32(i, seed, 23);
                int kind = r1 < 0.45f ? 0 : r1 < 0.62f ? 1 : r1 < 0.75f ? 2 : 3;
                boolean spark = i % 6 == 0;
                float life = spark ? 280 : 650 + 350 * r3, k = age - (spark ? 0 : 8 * r2);
                if (k < 0 || k > life) continue;
                float kk = k / 1000, an = 6.2832f * h32(i, seed, 24);
                float hv = (spark ? 6 : 1.2f + 2.4f * r2) * sq, vv = (spark ? 8 : 3 + 4.5f * r3) * sq;
                float x = (float) Math.cos(an) * (0.25f * s + hv * kk), z = (float) Math.sin(an) * (0.25f * s + hv * kk);
                float y = 0.15f * s + vv * kk - GRAVITY * kk * kk * 0.5f, sc = 1;
                if (y < 0) {
                    float tl = (vv + (float) Math.sqrt(vv * vv + 2 * GRAVITY * 0.15f * s)) / GRAVITY;
                    x = (float) Math.cos(an) * (0.25f * s + hv * tl);
                    z = (float) Math.sin(an) * (0.25f * s + hv * tl);
                    sc = Math.max(0, 1 - (kk - tl) / 0.25f);
                    y = 0;
                    if (sc <= 0) continue;
                }
                boolean big = h32(i, seed, 25) > 0.88f;
                float base = (spark ? 1 : kind == 1 ? 1.2f + 0.8f * r3 : big ? 3 + 1.5f * r2 : 1.3f + 1.6f * r2) / 16 * sq * sc;
                float sy = kind == 1 ? base * (2.5f + 1.5f * r2) : base;
                float ff = Math.min(1, k / (spark ? life : 420));
                int col = spark ? (ff < 0.5f ? 0xFFFFFF : 0x9EE6FF)
                        : DEBRIS[kind][Math.min(kind == 3 ? 4 : 3, (int) Math.floor(ff * 3.6f + (kind == 3 ? 1 : 0)))];
                Vector3f pos = new Vector3f(c).add(x, y + sy / 2, z);
                if (pos.length() < 2.3f) continue;
                float spin = (y > 0 ? kk : Math.min(kk, 0.6f)) * (8 + 10 * r2) + i;
                Judgement.addBox(boxes, pos, new Vector3f(h32(i, 4, seed) - 0.5f, h32(i, 5, seed) + 0.1f, h32(i, 6, seed) - 0.5f), spin,
                        base, sy, base, col);
            }
        }

        void close() {
            inner.release();
            outer.release();
            pillar.release();
            wall.release();
            if (ground != null) ground.release();
            ground = null;
            if (mark != null) mark.release();
            mark = null;
        }
    }

    @Nullable
    private static float[][] meteorQuads() {
        if (meteorTried) return meteorQuads;
        meteorTried = true;
        try {
            var resource = Minecraft.getInstance().getResourceManager().getResource(METEOR_MESH);
            if (resource.isEmpty()) return null;
            try (var reader = resource.get().openAsReader()) {
                JsonArray quads = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("quads");
                float[][] out = new float[quads.size()][];
                for (int i = 0; i < quads.size(); i++) {
                    var q = quads.get(i).getAsJsonObject();
                    JsonArray v = q.getAsJsonArray("v");
                    float[] f = new float[21];
                    int k = 0;
                    for (JsonElement e : v) f[k++] = e.getAsFloat();
                    f[20] = q.get("s").getAsFloat();
                    out[i] = f;
                }
                meteorQuads = out;
            }
        } catch (Exception error) {
            StardewCraft.LOGGER.error("Could not read {}; the galaxy judgement's stars are drawn without their rock", METEOR_MESH, error);
        }
        return meteorQuads;
    }
}
