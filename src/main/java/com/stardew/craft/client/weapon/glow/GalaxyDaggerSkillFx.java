package com.stardew.craft.client.weapon.glow;

import static com.stardew.craft.client.weapon.glow.GalaxyDaggerSkillPixels.h32;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.GalaxyDaggerMarkClientState;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * The galaxy dagger's two skills in the world. Presentation only: the server decides every hit,
 * the mark and the leap.
 *
 * <p>The star-rail thrust: each stab leaves a star nail in the target's chest; star lines draw
 * themselves between the nails on a pixel board; once the third is in, the nails pull out and rise
 * to the corners of a triangle in front of the chest, where the star mark engraves itself around
 * them and ticks round as long as the mark holds. When it runs out the nails crack and shatter.
 *
 * <p>The star leap: the caster leaves a silhouette of night where they stood, which holds and then
 * crumbles from the feet up into crystals; a gate closes behind them where they land; the stab sets
 * off a supernova on the wound, a shock ring along the thrust, shards, and a nail pinned in the wound
 * as long as the target is frozen. A marked target's nails dive into the wound first.
 *
 * <p>Mirrors {@code build/work/weapon-vfx-craft/preview/gdagger_stab.html} and
 * {@code gdagger_leap.html}, with the painters in {@link GalaxyDaggerSkillPixels}.
 */
public final class GalaxyDaggerSkillFx {
    private static final ResourceLocation NAIL_TEX = tex("textures/effect/galaxy_nail.png");
    private static final ResourceLocation CRACK_TEX = tex("textures/effect/galaxy_nail_crack.png");
    private static final ResourceLocation NAIL_MESH = tex("effect_mesh/galaxy_nail.json");
    private static final ResourceLocation CRACK_MESH = tex("effect_mesh/galaxy_nail_crack.json");
    private static final ResourceLocation MASK_SHADER = tex("galaxy_ghost_mask");
    private static final ResourceLocation GHOST_SHADER = tex("galaxy_ghost");
    private static final Vector3f DOWN = new Vector3f(0, -1, 0);
    private static final float S = 1 / 32f;

    private static final List<Stab> STABS = new ArrayList<>();
    private static final List<Leap> LEAPS = new ArrayList<>();
    @Nullable private static float[][] nailQuads, crackQuads;
    private static boolean meshTried, shadersFailed;
    @Nullable private static ShaderInstance maskShader, ghostShader;
    @Nullable private static TextureTarget mask;

    private GalaxyDaggerSkillFx() {}

    private static ResourceLocation tex(String path) {
        return new ResourceLocation(StardewCraft.MODID, path);
    }

    // ================================================================ events

    /** A stab of the star-rail thrust by {@code casterId} struck {@code target}; the blade gets there at {@code at} ms. */
    public static void stab(int casterId, Entity target, @Nullable Entity caster, double at) {
        Stab s = null;
        for (Stab o : STABS) {
            if (o.caster == casterId && o.target == target.getId() && o.count < 3 && at - o.lastEmbed() < 600) s = o;
        }
        if (s == null) {
            if (STABS.size() >= 8) STABS.remove(0).close();
            s = new Stab(casterId, target, caster);
            STABS.add(s);
        }
        s.embed[s.count++] = at;
    }

    /** Which stab of the thrust a hit at {@code at} is: how many nails this caster has already left in the target. */
    public static int stabCount(int casterId, int targetId, double at) {
        for (Stab o : STABS) {
            if (o.caster == casterId && o.target == targetId && o.count < 3 && at - o.lastEmbed() < 600) return o.count;
        }
        return 0;
    }

    /** A star leap left {@code from} for {@code to}; {@code now} in ms of game time. */
    public static void leap(int casterId, Vec3 from, Vec3 to, double now) {
        for (Leap l : LEAPS) if (l.caster == casterId && Math.abs(now - l.start) < 60) return;
        if (LEAPS.size() >= 6) LEAPS.remove(0).close();
        LEAPS.add(new Leap(casterId, from, to, now));
    }

    /** The star leap's stab struck {@code target}. Its marked nails dive into the wound. */
    public static void leapHit(int casterId, Entity target, Vec3 point, double now) {
        Leap l = null;
        for (Leap o : LEAPS) if (o.caster == casterId && o.target < 0 && now - o.start < 400) l = o;
        if (l == null) {
            Entity caster = Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getEntity(casterId);
            Vec3 at = caster != null ? caster.position() : point;
            l = new Leap(casterId, null, at, now);
            if (LEAPS.size() >= 6) LEAPS.remove(0).close();
            LEAPS.add(l);
        }
        Stab marked = null;
        for (Stab s : STABS) if (s.target == target.getId() && s.marking(now)) marked = s;
        l.hit(target, point, marked != null);
        if (marked != null) marked.dive(l.start, l.hitP);
    }

    public static void clear() {
        STABS.forEach(Stab::close);
        STABS.clear();
        LEAPS.forEach(Leap::close);
        LEAPS.clear();
    }

    // ================================================================ rendering

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, ClientLevel level,
            double now) {
        Vec3 eye = camera.getPosition();
        STABS.removeIf(s -> {
            boolean done = s.done(now) || s.anchor.distanceToSqr(eye) > 64 * 64;
            if (done) s.close();
            return done;
        });
        LEAPS.removeIf(l -> {
            boolean done = now - l.start > Leap.END || l.to.distanceToSqr(eye) > 64 * 64;
            if (done) l.close();
            return done;
        });
        if (STABS.isEmpty() && LEAPS.isEmpty()) return;
        Matrix4f m = pose.last().pose();
        Vector3f right = new Vector3f(camera.getLeftVector()).negate(), up = new Vector3f(camera.getUpVector());
        float partial = com.stardew.craft.port.net.minecraft.client.DeltaTracker.client().getGameTimeDeltaPartialTick(false);
        Draw d = new Draw(buffers, m, eye, right, up);
        for (Stab s : STABS) s.render(d, level, now, partial);
        for (Leap l : LEAPS) l.render(d, now);
        buffers.endBatch(SoftFx.Sprite.GLOW.add());
        buffers.endBatch();
    }

    /** The departure silhouettes, after the world and before the hand: their mask, then onto the screen. */
    public static void renderPost(Camera camera, Matrix4f view, Matrix4f proj, double now) {
        List<Leap> ghosts = new ArrayList<>();
        for (Leap l : LEAPS) {
            double g = now - l.start;
            if (l.ghost != null && g >= 0 && g < GalaxyDaggerSkillPixels.GHOST_END) ghosts.add(l);
        }
        if (ghosts.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (!shaders(mc)) return;
        var main = mc.getMainRenderTarget();
        int w = main.width, h = main.height, cell = GalaxyDaggerSkillPixels.cell(h);
        int mw = (w + cell - 1) / cell, mh = (h + cell - 1) / cell;
        if (mask == null) mask = new TextureTarget(mw, mh, true, Minecraft.ON_OSX);
        else if (mask.width != mw || mask.height != mh) mask.resize(mw, mh, Minecraft.ON_OSX);
        Vec3 eye = camera.getPosition();

        com.mojang.blaze3d.vertex.PoseStack mv = RenderSystem.getModelViewStack(); // PORT(1.20.1): a PoseStack, not Matrix4fStack
        mv.pushPose();
        mv.last().pose().set(view);
        RenderSystem.applyModelViewMatrix();
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(proj, VertexSorting.DISTANCE_TO_ORIGIN);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(515);
        RenderSystem.depthMask(true);
        for (Leap l : ghosts) {
            mask.setClearColor(0, 0, 0, 0);
            mask.clear(Minecraft.ON_OSX);
            mask.bindWrite(true);
            Vector3f off = rel(l.from, eye);
            maskShader.safeGetUniform("Offset").set(off.x, off.y, off.z);
            maskShader.safeGetUniform("ClipH").set(GalaxyDaggerSkillPixels.ghostCrumbleY((float) (now - l.start)));
            RenderSystem.setShader(() -> maskShader);
            BufferBuilder b = Tesselator.getInstance().getBuilder(); b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            l.ghost.mask(b, off);
            BufferUploader.drawWithShader(b.end());

            main.bindWrite(true);
            float g = (float) (now - l.start);
            ghostShader.setSampler("Mask", mask.getColorTextureId());
            ghostShader.safeGetUniform("ScreenSize").set((float) w, (float) h);
            ghostShader.safeGetUniform("MaskSize").set((float) mw, (float) mh);
            Vector3f r = new Vector3f(camera.getLeftVector()).negate(), u = new Vector3f(camera.getUpVector()),
                    f = new Vector3f(camera.getLookVector());
            ghostShader.safeGetUniform("CamR").set(r.x, r.y, r.z);
            ghostShader.safeGetUniform("CamU").set(u.x, u.y, u.z);
            ghostShader.safeGetUniform("CamF").set(f.x, f.y, f.z);
            ghostShader.safeGetUniform("TanH").set(1 / proj.m00(), 1 / proj.m11());
            ghostShader.safeGetUniform("Ppr").set(h / 2f * proj.m11());
            ghostShader.safeGetUniform("Time").set(g / 1000);
            ghostShader.safeGetUniform("Flash").set(clamp(1 - g / 90));
            RenderSystem.setShader(() -> ghostShader);
            RenderSystem.depthMask(false);
            BufferBuilder q = Tesselator.getInstance().getBuilder(); q.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
            PortVertex.of(q).addVertex(-1, -1, 0).endVertex();
            PortVertex.of(q).addVertex(1, -1, 0).endVertex();
            PortVertex.of(q).addVertex(1, 1, 0).endVertex();
            PortVertex.of(q).addVertex(-1, 1, 0).endVertex();
            BufferUploader.drawWithShader(q.end());
            RenderSystem.depthMask(true);
        }
        RenderSystem.enableCull();
        RenderSystem.restoreProjectionMatrix();
        mv.popPose();
        RenderSystem.applyModelViewMatrix();
    }

    private static boolean shaders(Minecraft mc) {
        if (maskShader != null && ghostShader != null) return true;
        if (shadersFailed) return false;
        try {
            maskShader = new ShaderInstance(mc.getResourceManager(), MASK_SHADER, DefaultVertexFormat.POSITION_COLOR);
            ghostShader = new ShaderInstance(mc.getResourceManager(), GHOST_SHADER, DefaultVertexFormat.POSITION);
            return true;
        } catch (IOException | RuntimeException error) {
            StardewCraft.LOGGER.error("Could not load the galaxy dagger's silhouette shaders; the star leap leaves only crystals", error);
            shadersFailed = true;
            return false;
        }
    }

    // ================================================================ shared pieces

    /** What a frame draws with: the buffers, the camera's matrix and position, its screen axes. */
    private record Draw(MultiBufferSource.BufferSource buffers, Matrix4f m, Vec3 eye, Vector3f right, Vector3f up) {
        Vector3f rel(Vec3 p) {
            return GalaxyDaggerSkillFx.rel(p, eye);
        }

        void glow(Vec3 p, float size, int rgb, float alpha) {
            if (alpha <= 0 || size <= 0) return;
            SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, rel(p), right, up, size / 2, 0, rgb, alpha);
        }

        /** A crystal cube {@code size} blocks wide turned by {@code rot} on the preview's three axes. */
        void cube(Vec3 p, float size, char ch, float rot) {
            if (size <= 0) return;
            box(buffers.getBuffer(PixelCanvas.squares()), m, rel(p), new Quaternionf().rotationXYZ(rot, rot * 1.3f, rot * 0.7f),
                    size, GalaxyDaggerSkillPixels.rgb(ch));
        }

        void cube(Vec3 p, float size, char ch, Quaternionf q) {
            if (size <= 0) return;
            box(buffers.getBuffer(PixelCanvas.squares()), m, rel(p), q, size, GalaxyDaggerSkillPixels.rgb(ch));
        }

        /** A star nail, its tip along {@code q}'s down, {@code scale} blocks a model texel. */
        void nail(Vec3 p, Quaternionf q, float scale, boolean cracked) {
            float[][] quads = cracked ? crackQuads() : nailQuads();
            if (quads == null) return;
            ResourceLocation texture = cracked ? CRACK_TEX : NAIL_TEX;
            VertexConsumer out = buffers.getBuffer(RenderType.text(texture));
            Vector3f c = rel(p), v = new Vector3f();
            float s = scale * 16;
            for (float[] quad : quads) {
                int k = Math.round(quad[20] * 255);
                for (int i = 0; i < 4; i++) {
                    v.set(quad[i * 5], quad[i * 5 + 1], quad[i * 5 + 2]).mul(s);
                    q.transform(v).add(c);
                    PortVertex.of(out).addVertex(m, v.x, v.y, v.z).setColor(k, k, k, 255).setUv(quad[i * 5 + 3], quad[i * 5 + 4]).setLight(0xF000F0).endVertex();
                }
            }
        }
    }

    /** A pixel board one texel {@code texel} blocks, painted with palette keys. */
    private static final class Board {
        final PixelCanvas canvas;
        final int w, h;

        Board(int w, int h) {
            this.w = w;
            this.h = h;
            canvas = PixelCanvas.obtain(w, h);
            canvas.grid.clear();
        }

        void clear() {
            canvas.grid.clear();
        }

        void put(int x, int y, char ch) {
            if (x < 0 || y < 0 || x >= w || y >= h) return;
            canvas.grid.put(x, y, GalaxyDaggerSkillPixels.index(ch));
        }

        /** Uploads and draws the board centred on {@code c}, facing {@code n} with its top toward the sky. */
        void draw(Draw d, Vec3 c, Vector3f n, float texel, boolean top) {
            canvas.upload(canvas.grid, GalaxyDaggerSkillPixels.PAL);
            Vector3f x = new Vector3f(0, 1, 0).cross(n);
            if (x.lengthSquared() < 1e-6f) x.set(1, 0, 0);
            x.normalize();
            Vector3f y = new Vector3f(n).cross(x).normalize();
            canvas.quad(d.buffers, d.m, d.rel(c), x.mul(w * texel / 2), y.mul(-h * texel / 2), 1, top);
        }

        void close() {
            canvas.release();
        }
    }

    private static Vector3f rel(Vec3 p, Vec3 eye) {
        return new Vector3f((float) (p.x - eye.x), (float) (p.y - eye.y), (float) (p.z - eye.z));
    }

    private static Vec3 vec(Vector3f v) {
        return new Vec3(v.x, v.y, v.z);
    }

    private static Quaternionf toward(Vector3f dir) {
        Vector3f d = new Vector3f(dir);
        if (d.lengthSquared() < 1e-8f) d.set(DOWN);
        return new Quaternionf().rotationTo(DOWN, d.normalize());
    }

    private static final float[] FACE_SHADE = {0.86f, 0.86f, 1, 0.62f, 0.76f, 0.76f};

    /** A cube shaded as the preview's: the shade darkens the colour in linear light. */
    private static void box(VertexConsumer out, Matrix4f m, Vector3f c, Quaternionf q, float size, int rgb) {
        float hs = size / 2;
        Vector3f x = q.transform(new Vector3f(hs, 0, 0)), y = q.transform(new Vector3f(0, hs, 0)), z = q.transform(new Vector3f(0, 0, hs));
        Vector3f nx = new Vector3f(x).negate(), ny = new Vector3f(y).negate(), nz = new Vector3f(z).negate();
        face(out, m, c, x, y, z, FACE_SHADE[0], rgb);
        face(out, m, c, nx, y, z, FACE_SHADE[1], rgb);
        face(out, m, c, y, x, z, FACE_SHADE[2], rgb);
        face(out, m, c, ny, x, z, FACE_SHADE[3], rgb);
        face(out, m, c, z, x, y, FACE_SHADE[4], rgb);
        face(out, m, c, nz, x, y, FACE_SHADE[5], rgb);
    }

    private static void face(VertexConsumer out, Matrix4f m, Vector3f c, Vector3f n, Vector3f u, Vector3f v, float shade, int rgb) {
        int r = shaded(rgb >> 16 & 255, shade), g = shaded(rgb >> 8 & 255, shade), b = shaded(rgb & 255, shade);
        float cx = c.x + n.x, cy = c.y + n.y, cz = c.z + n.z;
        float[][] p = {{cx - u.x - v.x, cy - u.y - v.y, cz - u.z - v.z}, {cx + u.x - v.x, cy + u.y - v.y, cz + u.z - v.z},
                {cx + u.x + v.x, cy + u.y + v.y, cz + u.z + v.z}, {cx - u.x + v.x, cy - u.y + v.y, cz - u.z + v.z}};
        // Text culls back faces; both windings so the face shows whichever way it was built.
        int[] order = {0, 1, 2, 3, 3, 2, 1, 0};
        for (int i : order) PortVertex.of(out).addVertex(m, p[i][0], p[i][1], p[i][2]).setColor(r, g, b, 255).setUv(0.5f, 0.5f).setLight(0xF000F0).endVertex();
    }

    private static int shaded(int c, float shade) {
        double lin = Math.pow(c / 255.0, 2.2) * shade;
        return (int) Math.round(Math.pow(lin, 1 / 2.2) * 255);
    }

    private static float clamp(double v) {
        return (float) Math.max(0, Math.min(1, v));
    }

    private static float easeOut(double q) {
        return (float) (1 - Math.pow(1 - clamp(q), 3));
    }

    private static float easeInOut(double q) {
        float t = clamp(q);
        return t < 0.5f ? 4 * t * t * t : (float) (1 - Math.pow(-2 * t + 2, 3) / 2);
    }

    // ================================================================ the star-rail thrust

    /** The stab points on the chest (x right, y up from the feet, in a two-block-tall body) and their thrusts. */
    private static final float[][] HIT = {{-0.14f, 1.36f}, {0.15f, 1.2f}, {-0.02f, 0.98f}};
    private static final float[][] HIT_DIR = norm(new float[][] {{0.25f, -0.2f, -1}, {-0.22f, 0.12f, -1}, {0, 0.2f, -1}});
    private static final float[] STAB_AT = {60, 160, 262};
    private static final float[] LINE_AT = {330, 420, 510};
    private static final float LINE_DRAW = 90, LIFT0 = 640, LIFT1 = 900, MARK_AT = 760, MARK_MS = 3000;
    private static final int CHEST_W = 24, CHEST_H = 28;
    private static final float CHEST_Y = 1.17f;
    private static final int[][] EDGES = {{0, 1}, {1, 2}, {2, 0}};
    private static final char[] CHIPS = {'8', 'a', '7', '6'};

    private static float[][] norm(float[][] v) {
        for (float[] a : v) {
            float l = (float) Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
            for (int i = 0; i < 3; i++) a[i] /= l;
        }
        return v;
    }

    private static final class Stab {
        final int caster, target;
        final double[] embed = {Double.NaN, Double.NaN, Double.NaN};
        int count;
        /** Body scale against the two-block body the preview was made on; how far in front of the middle the chest is. */
        final float s, surf;
        /** The struck side, as a turn from the target's body yaw. */
        final float side;
        Vec3 anchor;
        float fwdYaw;
        double cut = Double.NaN, unmarkedAt = Double.NaN, diveAt = Double.NaN;
        @Nullable Vec3 diveTo;
        final Board chest = new Board(CHEST_W, CHEST_H), mark = new Board(GalaxyDaggerSkillPixels.MARK_N, GalaxyDaggerSkillPixels.MARK_N);

        Stab(int caster, Entity target, @Nullable Entity casterEntity) {
            this.caster = caster;
            this.target = target.getId();
            s = Mth.clamp(target.getBbHeight() / 1.92f, 0.55f, 1.5f);
            float w = target.getBbWidth();
            surf = w / 2 * (w <= 0.7f ? 0.42f : 0.85f);
            anchor = target.position();
            float body = target instanceof LivingEntity l ? l.yBodyRot : target.getYRot();
            Vec3 to = casterEntity != null ? casterEntity.position().subtract(target.position()) : Vec3.directionFromRotation(0, body);
            float toward = to.horizontalDistanceSqr() < 1e-6 ? body : (float) Math.toDegrees(Math.atan2(-to.x, to.z));
            side = toward - body;
            fwdYaw = toward;
        }

        boolean third() {
            return !Double.isNaN(embed[2]);
        }

        double lastEmbed() {
            double t = embed[0];
            for (double e : embed) if (!Double.isNaN(e)) t = Math.max(t, e);
            return t;
        }

        double base() {
            return third() ? embed[2] - STAB_AT[2] : embed[0] - STAB_AT[0];
        }

        double markEnd() {
            double end = third() ? embed[2] + MARK_MS : lastEmbed() + 1050;
            return Double.isNaN(cut) ? end : Math.min(end, cut);
        }

        double crack(int i) {
            return markEnd() - 650 + i * 150;
        }

        /** The mark is up: the leap's stab finds the nails at its corners. */
        boolean marking(double now) {
            return third() && Double.isNaN(diveAt) && now >= base() + LIFT0 && now < markEnd() - 650;
        }

        void dive(double at, Vec3 to) {
            diveAt = at;
            diveTo = to;
        }

        boolean done(double now) {
            if (!Double.isNaN(diveAt)) return now > diveAt + GalaxyDaggerSkillPixels.CONTACT + 20;
            return now > crack(2) + 140 + 540;
        }

        void close() {
            chest.close();
            mark.close();
        }

        void render(Draw d, ClientLevel level, double now, float partial) {
            Entity e = level.getEntity(target);
            if (e != null && e.isAlive()) {
                anchor = e.getPosition(partial);
                float body = e instanceof LivingEntity l ? Mth.rotLerp(partial, l.yBodyRotO, l.yBodyRot) : e.getYRot();
                fwdYaw = body + side;
                if (third() && now > embed[2] + 500 && Double.isNaN(diveAt)) {
                    if (GalaxyDaggerMarkClientState.isMarked(target, level.getGameTime())) unmarkedAt = Double.NaN;
                    else if (Double.isNaN(unmarkedAt)) unmarkedAt = now;
                    else if (now - unmarkedAt > 150 && Double.isNaN(cut)) cut = now + 650;
                }
            } else if (Double.isNaN(cut)) {
                cut = now + 650;
            }
            double a = Math.toRadians(fwdYaw);
            Vector3f fwd = new Vector3f((float) -Math.sin(a), 0, (float) Math.cos(a)), right = new Vector3f(fwd.z, 0, -fwd.x);
            double base = base(), sp = ratchet(now - base - LIFT0);
            float texel = S * s;

            // The mark plane: in front of the chest, facing whoever looks.
            Vector3f toEye = new Vector3f((float) (d.eye.x - anchor.x), 0, (float) (d.eye.z - anchor.z));
            if (toEye.lengthSquared() < 1e-6f) toEye.set(fwd);
            toEye.normalize();
            Vector3f mRight = new Vector3f(toEye.z, 0, -toEye.x);
            Vec3 mc = anchor.add(0, 1.2 * s, 0).add(vec(new Vector3f(toEye).mul(surf + 0.275f * s)));
            boolean[] in = new boolean[3];
            Vec3[] at = new Vec3[3];
            float lk = third() ? easeInOut((now - base - LIFT0) / (LIFT1 - LIFT0)) : 0;
            for (int i = 0; i < 3; i++) {
                if (Double.isNaN(embed[i])) continue;
                double t = now - embed[i], crack = crack(i), shatter = crack + 140;
                Vec3 vert = markVert(mc, mRight, sp, i, texel);
                boolean dived = !Double.isNaN(diveAt) && now >= diveAt;
                if (t < 0) continue;
                if (now >= shatter && !dived) {
                    if (now < shatter + 520) shards(d, vert, (now - shatter) / 1000, i, fwd, right, texel);
                    continue;
                }
                Vec3 p = chestPoint(i, right, fwd);
                Vector3f dir = frameDir(HIT_DIR[i], right, fwd);
                float k = easeOut(t / 35);
                Vec3 bury = p.add(vec(new Vector3f(dir).mul(-0.3f * s * (1 - k))));
                Quaternionf q = toward(dir);
                Vec3 pos = bury;
                float sc = texel * (1 + 0.3f * (1 - clamp(t / 60)));
                if (lk > 0) {
                    double ang = sp + Math.PI / 2 + i * 2.0944;
                    Vector3f out = new Vector3f(mRight).mul((float) Math.cos(ang)).add(0, (float) Math.sin(ang), 0);
                    Quaternionf qo = toward(out).mul(new Quaternionf().rotationAxis((float) ((now - base - LIFT0) / 1000 * 2.2 + i), DOWN));
                    pos = lerp(bury, vert, lk).add(vec(new Vector3f(toEye).mul((float) (0.12 * Math.sin(Math.PI * lk) + 0.03 * lk))));
                    q = new Quaternionf(q).slerp(qo, lk);
                    sc = texel * (1 - 0.25f * lk);
                }
                if (dived) {
                    double kd = clamp((now - diveAt) / GalaxyDaggerSkillPixels.CONTACT);
                    if (kd >= 1) continue;
                    double k2 = kd * kd;
                    Vec3 from = pos;
                    pos = lerp(from, diveTo, k2).add(0, 0.25 * Math.sin(Math.PI * kd), 0);
                    q = toward(rel(diveTo, from));
                    sc = texel * 0.75f;
                    d.cube(lerp(from, diveTo, Math.max(0, k2 - 0.15)), S * 1.2f, '8', (float) kd * 9);
                } else if (now >= crack) {
                    int j = ((int) Math.floor((now - crack) / 35)) % 2 != 0 ? 1 : -1;
                    pos = pos.add(vec(new Vector3f(mRight).mul(j * 0.4f * texel)));
                }
                d.nail(pos, q, sc, !dived && now >= crack);
                in[i] = !dived;
                at[i] = pos;
                d.glow(pos, 0.22f * s, 0x8E7CFF, 0.22f);
                if (t < 200) {
                    float f = (float) (1 - t / 200);
                    d.glow(p, 0.5f * f * s, 0xE4F6FF, 0.5f * f);
                    double st = t / 1000;
                    for (int c = 0; c < 4; c++) {
                        Vector3f v = new Vector3f((float) h32(i, c, 1) - 0.5f, (float) h32(i, c, 2) * 0.8f, 1).normalize().mul(1.6f);
                        Vector3f w = frameDir(new float[] {v.x, v.y, v.z}, right, fwd).mul((float) st);
                        d.cube(p.add(vec(w)).add(0, -st * st * 3, 0), texel * f * 1.5f, CHIPS[c], (float) t / 40);
                    }
                }
            }

            // Star lines on the chest while the nails are in; drawn in from both ends as they pull out.
            float lk0 = third() ? clamp((now - base - LIFT0) / 110) : 0;
            chest.clear();
            if (lk0 < 1 && now >= base + LINE_AT[0]) {
                float cgx = 0, cgy = 0;
                for (int i = 0; i < 3; i++) {
                    cgx += gx(i) / 3;
                    cgy += gy(i) / 3;
                }
                for (int e2 = 0; e2 < 3; e2++) {
                    double t = now - base - LINE_AT[e2];
                    int a0 = EDGES[e2][0], b0 = EDGES[e2][1];
                    if (t < 0 || !in[a0] || !in[b0]) continue;
                    GalaxyDaggerSkillPixels.boardLine(chest::put, gx(a0), gy(a0), gx(b0), gy(b0), t, LINE_DRAW, e2 + 1,
                            (int) Math.floor(Math.max(0, t - LINE_DRAW) / 120), 2, 1 - lk0, cgx, cgy);
                }
                Vec3 c = anchor.add(0, CHEST_Y * s, 0)
                        .add(vec(new Vector3f(fwd).mul(surf + 0.004f)));
                chest.draw(d, c, fwd, texel, false);
            }

            // The star mark: the ring engraves itself, then the triangle's lines join the nails.
            double mt = now - base - MARK_AT, life = markEnd() - base - MARK_AT;
            boolean showMark = third() && mt >= 0 && now < markEnd() && (Double.isNaN(diveAt) || now < diveAt);
            if (showMark) {
                mark.clear();
                GalaxyDaggerSkillPixels.paintMark(mark::put, mt, life, sp);
                int c0 = GalaxyDaggerSkillPixels.MARK_C0;
                double r = GalaxyDaggerSkillPixels.MARK_R;
                for (int e2 = 0; e2 < 3; e2++) {
                    double t = mt - 200 - e2 * 70;
                    int a0 = EDGES[e2][0], b0 = EDGES[e2][1];
                    if (t < 0 || !in[a0] || !in[b0]) continue;
                    double ga = sp + Math.PI / 2 + a0 * 2.0944, gb = sp + Math.PI / 2 + b0 * 2.0944;
                    GalaxyDaggerSkillPixels.boardLine(mark::put, c0 + Math.cos(ga) * r, c0 - Math.sin(ga) * r,
                            c0 + Math.cos(gb) * r, c0 - Math.sin(gb) * r, t, LINE_DRAW, e2 + 4,
                            (int) Math.floor(Math.max(0, t - LINE_DRAW) / 120), 2, 1, c0, c0);
                }
                mark.draw(d, mc, toEye, texel, false);
                d.glow(mc, 0.75f * s, 0x6A4FD8, 0.16f);
            }
        }

        /** A stab point on the chest, in the world. */
        Vec3 chestPoint(int i, Vector3f right, Vector3f fwd) {
            return anchor.add(right.x * HIT[i][0] * s + fwd.x * surf, HIT[i][1] * s, right.z * HIT[i][0] * s + fwd.z * surf);
        }

        /** A direction in the struck frame (x right, y up, z toward the striker) in the world. */
        static Vector3f frameDir(float[] v, Vector3f right, Vector3f fwd) {
            return new Vector3f(right).mul(v[0]).add(0, v[1], 0).add(new Vector3f(fwd).mul(v[2]));
        }

        /** Where stab point {@code i} falls on the chest board, in texels. */
        static float gx(int i) {
            return HIT[i][0] / S + CHEST_W / 2f - 0.5f;
        }

        static float gy(int i) {
            return -(HIT[i][1] - CHEST_Y) / S + CHEST_H / 2f - 0.5f;
        }

        static Vec3 markVert(Vec3 mc, Vector3f mRight, double spin, int i, float texel) {
            double a = spin + Math.PI / 2 + i * 2.0944, r = GalaxyDaggerSkillPixels.MARK_R * texel;
            return mc.add(mRight.x * Math.cos(a) * r, Math.sin(a) * r, mRight.z * Math.cos(a) * r);
        }

        /** A nail breaks into ten crystals that burst, then fall and shrink. */
        void shards(Draw d, Vec3 c0, double st, int i, Vector3f fwd, Vector3f right, float texel) {
            for (int k = 0; k < GalaxyDaggerSkillPixels.SHARD_DIRS.length; k++) {
                double[] v = GalaxyDaggerSkillPixels.SHARD_DIRS[k];
                double sp = 0.9 + 0.5 * h32(i, k, 7);
                Vector3f w = frameDir(new float[] {(float) (v[0] * sp * st), 0, (float) (v[2] * sp * st)}, right, fwd);
                d.cube(c0.add(vec(w)).add(0, v[1] * sp * st - 2.2 * st * st, 0),
                        GalaxyDaggerSkillPixels.SHARD_SIZE[k] * texel * (1 - clamp(st / 0.52) * 0.8f), GalaxyDaggerSkillPixels.SHARD_COL[k],
                        (float) (st * 9 + k));
            }
        }
    }

    private static double ratchet(double t) {
        return GalaxyDaggerSkillPixels.ratchet(t, 180, Math.PI / 24);
    }

    private static Vec3 lerp(Vec3 a, Vec3 b, double k) {
        return a.add(b.subtract(a).scale(k));
    }

    // ================================================================ the star leap

    private static final class Leap {
        static final float END = 1500;
        final int caster;
        final Vec3 from, to;
        final double start;
        /** The leap's way, level. */
        final Vector3f fwd;
        @Nullable final Ghost ghost;
        int target = -1;
        Vec3 hitP = Vec3.ZERO;
        Vector3f stabD;
        boolean big;
        final Board gate = new Board(GalaxyDaggerSkillPixels.GATE_N, GalaxyDaggerSkillPixels.GATE_N);
        final Board nova = new Board(GalaxyDaggerSkillPixels.NOVA_N, GalaxyDaggerSkillPixels.NOVA_N);
        final Board shock = new Board(GalaxyDaggerSkillPixels.SHOCK_N, GalaxyDaggerSkillPixels.SHOCK_N);
        final Board[] pinStars = {new Board(5, 5), new Board(5, 5)};

        Leap(int caster, @Nullable Vec3 from, Vec3 to, double start) {
            this.caster = caster;
            this.from = from == null ? to : from;
            this.to = to;
            this.start = start;
            Vector3f f = rel(to, this.from).mul(1, 0, 1);
            if (f.lengthSquared() < 1e-4f) {
                Entity c = Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getEntity(caster);
                f = c != null ? new Vector3f((float) c.getLookAngle().x, 0, (float) c.getLookAngle().z) : new Vector3f(0, 0, 1);
                if (f.lengthSquared() < 1e-4f) f.set(0, 0, 1);
            }
            fwd = f.normalize();
            stabD = new Vector3f(fwd);
            ghost = from == null ? null : new Ghost(this.from, fwd);
        }

        void hit(Entity e, Vec3 point, boolean marked) {
            target = e.getId();
            big = marked;
            Vector3f d = new Vector3f((float) (e.getX() - to.x), 0, (float) (e.getZ() - to.z));
            if (d.lengthSquared() > 1e-4f) stabD = d.normalize();
            float s = Mth.clamp(e.getBbHeight() / 1.92f, 0.55f, 1.5f), w = e.getBbWidth();
            float surf = w / 2 * (w <= 0.7f ? 0.42f : 0.85f);
            hitP = e.position().add(0, 1.2 * s, 0).add(vec(new Vector3f(stabD).mul(-surf)));
            if (point.distanceToSqr(hitP) > 4) hitP = point;
        }

        void close() {
            gate.close();
            nova.close();
            shock.close();
            for (Board b : pinStars) b.close();
        }

        void render(Draw d, double now) {
            double g = now - start, hit = g - GalaxyDaggerSkillPixels.CONTACT;
            if (ghost != null) ghost.crystals(d, g, new Vector3f(fwd).negate());
            Vector3f n = new Vector3f(target >= 0 ? stabD : fwd);
            Vector3f right = new Vector3f(n.z, 0, -n.x);

            // The gate closing behind the landing, and stars drawn into it.
            if (g >= 0 && g < GalaxyDaggerSkillPixels.GATE_MS) {
                gate.clear();
                GalaxyDaggerSkillPixels.paintGate(gate::put, g);
                Vec3 gp = to.add(0, 1.05, 0).add(vec(new Vector3f(n).mul(-0.55f)));
                gate.draw(d, gp, n, S, false);
                Vector3f gx = new Vector3f(0, 1, 0).cross(n).normalize();
                double[][] stars = GalaxyDaggerSkillPixels.GATE_STARS;
                for (int i = 0; i < stars.length; i++) {
                    double k = clamp((g - i * 12) / 220);
                    if (k <= 0 || k >= 1) continue;
                    double r = 1.1 * (1 - k * k);
                    d.cube(gp.add(vec(new Vector3f(gx).mul((float) (stars[i][0] * r)))).add(0, stars[i][1] * r, 0),
                            S * (float) (1.5 - k), i % 3 != 0 ? '7' : 'a', (float) k * 6);
                }
            }
            if (target < 0 || hit < 0) return;

            // The supernova on the wound, the shock ring along the stab, shards out of the wound.
            Vec3 eyeV = d.eye;
            if (hit < GalaxyDaggerSkillPixels.NOVA_MS) {
                nova.clear();
                GalaxyDaggerSkillPixels.paintNova(nova::put, hit, big);
                Vec3 np = hitP.add(vec(new Vector3f(stabD).mul(-0.05f)));
                nova.draw(d, np, rel(eyeV, np).normalize(), S, true);
            }
            if (hit < GalaxyDaggerSkillPixels.SHOCK_MS) {
                shock.clear();
                GalaxyDaggerSkillPixels.paintShock(shock::put, hit, big, 0);
                Vec3 sp = hitP.add(vec(new Vector3f(stabD).mul(0.1f + 0.9f * easeOut(hit / GalaxyDaggerSkillPixels.SHOCK_MS))));
                shock.draw(d, sp, stabD, S, false);
            }
            if (hit < 520) {
                double st = hit / 1000;
                for (int k = 0; k < GalaxyDaggerSkillPixels.SHARD_DIRS.length; k++) {
                    double[] v = GalaxyDaggerSkillPixels.SHARD_DIRS[k];
                    double sp = 1.6 + 0.8 * h32(k, 1, 77);
                    Vector3f dir = new Vector3f((float) v[0], (float) v[1], (float) (-Math.abs(v[2]) - 0.4)).normalize();
                    Vector3f w = new Vector3f(right).mul(dir.x).add(new Vector3f(stabD).mul(dir.z)).mul((float) (sp * st));
                    d.cube(hitP.add(vec(w)).add(0, dir.y * sp * st - 2.4 * st * st, 0),
                            GalaxyDaggerSkillPixels.SHARD_SIZE[k] * S * (big ? 1.3f : 1) * (1 - clamp(st / 0.52) * 0.8f),
                            GalaxyDaggerSkillPixels.SHARD_COL[k], (float) (st * 11 + k));
                }
                if (hit < 200) d.glow(hitP.add(vec(new Vector3f(stabD).mul(-0.15f))), (big ? 1.6f : 1.2f) * (float) (1 - hit / 260),
                        0xBFEFFF, 0.45f * (float) (1 - hit / 200));
            }

            // A nail pinned in the wound while the target is frozen, two small stars ticking round it.
            float pin = GalaxyDaggerSkillPixels.PIN_MS;
            if (hit < pin) {
                boolean cracked = hit >= pin - 140;
                Vec3 p = hitP.add(vec(new Vector3f(stabD).mul(-0.01f)));
                float jit = cracked ? (((int) Math.floor(hit / 35)) % 2 != 0 ? 1 : -1) * 0.4f * S : 0;
                d.nail(p.add(vec(new Vector3f(right).mul(jit))), toward(stabD), S * (1 + 0.4f * (1 - clamp(hit / 60))), cracked);
                if (hit > 60) {
                    Vector3f toE = rel(eyeV, p).normalize(), r1 = new Vector3f(0, 1, 0).cross(toE).normalize(),
                            u1 = new Vector3f(toE).cross(r1);
                    for (int i = 0; i < 2; i++) {
                        double a = Math.floor(hit / 80) * Math.PI / 6 + i * Math.PI;
                        String[] f = GalaxyDaggerSkillPixels.PIN_STAR[(((int) Math.floor(hit / 160)) + i) % 2];
                        Board b = pinStars[i];
                        b.clear();
                        for (int y = 0; y < 5; y++) {
                            for (int x = 0; x < 5; x++) if (f[y].charAt(x) != '.') b.put(x, y, f[y].charAt(x));
                        }
                        Vec3 c = p.add(vec(new Vector3f(r1).mul((float) (Math.cos(a) * 7 * S)).add(new Vector3f(u1).mul((float) (Math.sin(a) * 7 * S)))
                                .add(new Vector3f(toE).mul(0.04f))));
                        b.draw(d, c, toE, S, false);
                    }
                }
            } else if (hit < pin + 500) {
                double st = (hit - pin) / 1000;
                for (int k = 0; k < GalaxyDaggerSkillPixels.SHARD_DIRS.length; k++) {
                    double[] v = GalaxyDaggerSkillPixels.SHARD_DIRS[k];
                    double sp = 0.9 + 0.5 * h32(k, 2, 7);
                    Vector3f w = new Vector3f(right).mul((float) (v[0] * sp * st)).add(new Vector3f(stabD).mul((float) (-Math.abs(v[2]) * sp * st)));
                    d.cube(hitP.add(vec(w)).add(0, v[1] * sp * st - 2.2 * st * st, 0),
                            GalaxyDaggerSkillPixels.SHARD_SIZE[k] * S * (1 - clamp(st / 0.5) * 0.8f), GalaxyDaggerSkillPixels.SHARD_COL[k],
                            (float) (st * 9 + k));
                }
            }
        }
    }

    /**
     * The departure silhouette: the caster's six body boxes in the lunge, as the preview's
     * {@code GHOST_PARTS}, and the crystals its surface breaks into as the crumble line passes.
     */
    private static final class Ghost {
        /** Player model scale. */
        static final float SCALE = 0.9375f, LEAN = 0.25f;
        final Vec3 origin;
        /** Box corners relative to the feet, eight per part, and each part's six faces' facing codes. */
        final List<float[][]> boxes = new ArrayList<>();
        final List<int[]> facing = new ArrayList<>();
        /** Crystals: x, y, z relative to the feet, size, serial. */
        final List<float[]> voxels = new ArrayList<>();

        Ghost(Vec3 origin, Vector3f fwd) {
            this.origin = origin;
            float theta = (float) Math.atan2(fwd.x, fwd.z);
            Quaternionf yaw = new Quaternionf().rotationY(theta);
            float[] neck = up(0.75f, 0), sh = up(0.625f, 0);
            float[][][] parts = {
                    {{0, 0.75f, 0}, {LEAN, 0, 0}, {0.5f, 0.75f, 0.25f}, {0, 0.375f, 0}},
                    {{0, neck[0], neck[1]}, {0.12f, 0, 0}, {0.5f, 0.5f, 0.5f}, {0, 0.25f, 0}},
                    {{-0.3125f, sh[0], sh[1]}, {-1.35f, 0, 0.08f}, {0.25f, 0.75f, 0.25f}, {-0.0625f, -0.25f, 0}},
                    {{0.3125f, sh[0], sh[1]}, {0.75f, 0, -0.1f}, {0.25f, 0.75f, 0.25f}, {0.0625f, -0.25f, 0}},
                    {{-0.125f, 0.75f, 0}, {-0.5f, 0, 0}, {0.25f, 0.75f, 0.25f}, {0, -0.375f, 0}},
                    {{0.125f, 0.75f, 0}, {0.6f, 0, 0}, {0.25f, 0.75f, 0.25f}, {0, -0.375f, 0}}};
            int k = 0;
            for (float[][] p : parts) {
                Quaternionf q = new Quaternionf(yaw).mul(new Quaternionf().rotationXYZ(p[1][0], p[1][1], p[1][2]));
                Vector3f pivot = yaw.transform(new Vector3f(p[0][0], p[0][1], p[0][2]));
                float[] size = p[2], off = p[3];
                float[][] corners = new float[8][];
                for (int c = 0; c < 8; c++) {
                    Vector3f l = new Vector3f(off[0] + ((c & 1) != 0 ? 1 : -1) * size[0] / 2, off[1] + ((c & 2) != 0 ? 1 : -1) * size[1] / 2,
                            off[2] + ((c & 4) != 0 ? 1 : -1) * size[2] / 2);
                    Vector3f w = q.transform(l).add(pivot).mul(SCALE);
                    corners[c] = new float[] {w.x, w.y, w.z};
                }
                boxes.add(corners);
                int[] codes = new int[6];
                for (int ax = 0; ax < 3; ax++) {
                    for (int sg = 0; sg < 2; sg++) {
                        Vector3f nrm = new Vector3f(ax == 0 ? 1 : 0, ax == 1 ? 1 : 0, ax == 2 ? 1 : 0).mul(sg == 0 ? -1 : 1);
                        q.transform(nrm);
                        codes[ax * 2 + sg] = nrm.y > 0.5f ? 0 : nrm.y < -0.5f ? 1 : Math.abs(nrm.x) > Math.abs(nrm.z) ? 2 : 3;
                    }
                }
                facing.add(codes);
                // Crystals: a point every eighth of a block on each face, about a third kept.
                for (int ax = 0; ax < 3; ax++) {
                    for (int sg : new int[] {-1, 1}) {
                        int u = (ax + 1) % 3, v = (ax + 2) % 3;
                        int nu = Math.round(size[u] * 8), nv = Math.round(size[v] * 8);
                        for (int i = 0; i < nu; i++) {
                            for (int j = 0; j < nv; j++) {
                                k++;
                                if (h32(k, 7, 3) > 0.3) continue;
                                float[] l = new float[3];
                                l[ax] = sg * size[ax] / 2;
                                l[u] = -size[u] / 2 + (i + 0.5f) / 8;
                                l[v] = -size[v] / 2 + (j + 0.5f) / 8;
                                Vector3f w = q.transform(new Vector3f(l[0] + off[0], l[1] + off[1], l[2] + off[2])).add(pivot).mul(SCALE);
                                voxels.add(new float[] {w.x, w.y, w.z, (h32(k, 8, 3) < 0.3 ? 1.5f : 1) / 16 * SCALE, k});
                            }
                        }
                    }
                }
            }
        }

        private static float[] up(float y, float z) {
            return new float[] {(float) (0.75 + y * Math.cos(LEAN) - z * Math.sin(LEAN)), (float) (y * Math.sin(LEAN) + z * Math.cos(LEAN))};
        }

        /** The six boxes into the mask, part by part. */
        void mask(BufferBuilder b, Vector3f off) {
            int[][] faces = {{0, 4, 6, 2}, {1, 3, 7, 5}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 2, 3, 1}, {4, 5, 7, 6}};
            // faces: -x, +x, -y, +y, -z, +z; facing codes are stored as -x, +x, -y, +y, -z, +z too.
            for (int p = 0; p < boxes.size(); p++) {
                float[][] c = boxes.get(p);
                int[] codes = facing.get(p);
                for (int f = 0; f < 6; f++) {
                    int code = (p + 1) * 4 + codes[f];
                    for (int i : faces[f]) PortVertex.of(b).addVertex(c[i][0] + off.x, c[i][1] + off.y, c[i][2] + off.z).setColor(code, 0, 0, 255).endVertex();
                }
            }
        }

        /** The crystals the crumble line has broken off: they drift away from the leap, cool to violet and shrink. */
        void crystals(Draw d, double g, Vector3f away) {
            if (g < 0) return;
            float hold = GalaxyDaggerSkillPixels.GHOST_HOLD, crumble = GalaxyDaggerSkillPixels.GHOST_CRUMBLE,
                    life = GalaxyDaggerSkillPixels.GHOST_CUBE_LIFE, y0 = GalaxyDaggerSkillPixels.GHOST_Y0, y1 = GalaxyDaggerSkillPixels.GHOST_Y1;
            for (float[] v : voxels) {
                double t0 = hold + (v[1] - y0) / (y1 - y0) * crumble, a = g - t0;
                if (a < 0 || a > life) continue;
                int k = (int) v[4];
                double s = a / 1000, q = a / life, rx = h32(k, 1, 9) - 0.5, rz = h32(k, 2, 9) - 0.5;
                Vec3 p = origin.add(v[0] + rx * 1.1 * s + away.x * 0.6 * s, v[1] + (0.35 + 0.5 * h32(k, 3, 9)) * s + 0.4 * s * s,
                        v[2] + rz * 1.1 * s + away.z * 0.6 * s);
                Quaternionf rot = new Quaternionf().rotationXYZ((float) (s * 6 * rx), (float) (s * 5 * rz), (float) (s * 4));
                d.cube(p, v[3] * (float) (q < 0.7 ? 1 : 1 - (q - 0.7) / 0.3), GalaxyDaggerSkillPixels.cubeColor(q, k), rot);
            }
        }
    }

    // ================================================================ the nail model

    @Nullable
    private static float[][] nailQuads() {
        loadMeshes();
        return nailQuads;
    }

    @Nullable
    private static float[][] crackQuads() {
        loadMeshes();
        return crackQuads;
    }

    private static void loadMeshes() {
        if (meshTried) return;
        meshTried = true;
        nailQuads = readMesh(NAIL_MESH);
        crackQuads = readMesh(CRACK_MESH);
    }

    @Nullable
    private static float[][] readMesh(ResourceLocation location) {
        try {
            var resource = Minecraft.getInstance().getResourceManager().getResource(location);
            if (resource.isEmpty()) return null;
            try (var reader = resource.get().openAsReader()) {
                JsonArray quads = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("quads");
                float[][] out = new float[quads.size()][];
                for (int i = 0; i < quads.size(); i++) {
                    var q = quads.get(i).getAsJsonObject();
                    float[] f = new float[21];
                    int k = 0;
                    for (JsonElement e : q.getAsJsonArray("v")) f[k++] = e.getAsFloat();
                    f[20] = q.get("s").getAsFloat();
                    out[i] = f;
                }
                return out;
            }
        } catch (Exception error) {
            StardewCraft.LOGGER.error("Could not read {}; the galaxy dagger's star nails are not drawn", location, error);
            return null;
        }
    }
}
