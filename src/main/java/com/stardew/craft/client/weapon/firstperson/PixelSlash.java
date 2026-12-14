package com.stardew.craft.client.weapon.firstperson;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stardew.craft.StardewCraft;
import com.stardew.craft.client.weapon.glow.SoftFx;
import static com.stardew.craft.client.weapon.glow.PixelNoise.h32;
import static com.stardew.craft.client.weapon.glow.PixelNoise.vnoise;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;

import com.stardew.craft.port.PortVertex;
/**
 * The one hand-drawn piece of the katana's effects: a pixel comet crescent laid along the
 * path the blade tip actually travelled. Texels sit on a fixed grid in the band (columns along
 * the path, rows inward from the tip), so the pixels stay put while the crescent grows, cools
 * from the tail and breaks into strands. Nine solid colours; the soft heat under it and the
 * glint at the tip are smooth sprites drawn first, so the pixels stay crisp on top.
 */
class PixelSlash implements BladeTrail {
    static final float PPB = 32;
    private static final float STEP_MS = 2;
    private static final float FRAME_MS = 20;
    private static final float BAND = 1.45f;
    private static final float CLEAR_IN = 0.10f, CLEAR_OUT = 0.30f;
    private static final int[] PAL = {0xF4F8A4, 0xF3D076, 0xF1B850, 0xE5A247, 0xD87C3F, 0xCB5522, 0xBF2E16,
            0xA71725, 0x6C0A2D};
    private static int serial;

    final BladeMotion.Clip clip;
    final BladeMotion.SlashStyle style;
    final float cut;
    final List<Vector3f> tips = new ArrayList<>(), dirs = new ArrayList<>();
    private final float[] arc;
    private final float length;
    final float wPx;
    /** Where the band reaches full width, in texels from the head; a subclass may set its own. */
    float headPx;
    final float lenPx;
    private final int cols, rows;
    private final float[] clear;
    private final float[] passTime;
    private final DynamicTexture texture;
    private final ResourceLocation location;
    private final Vector2f screenDirection;
    private float drawnFrame = -1;

    /** Samples the blade over the cut through {@code pose}, which already includes any blend from the previous cut. */
    PixelSlash(BladeMotion.Clip clip, Function<Float, Matrix4f> itemAt, BladeRig.Anchors anchors, boolean mirror) {
        this.clip = clip;
        this.style = clip.slash();
        this.cut = clip.cutEnd() - clip.cutStart();
        int samples = Math.max(2, Math.round(cut / STEP_MS) + 1);
        arc = new float[samples];
        for (int i = 0; i < samples; i++) {
            Matrix4f item = itemAt.apply(clip.cutStart() + cut * i / (samples - 1));
            Vector3f tip = BladeRig.point(item, anchors.tip());
            Vector3f grip = BladeRig.point(item, anchors.grip());
            if (mirror) { tip.x = -tip.x; grip.x = -grip.x; }
            tips.add(tip);
            dirs.add(new Vector3f(tip).sub(grip).normalize());
            if (i > 0) arc[i] = arc[i - 1] + tip.distance(tips.get(i - 1));
        }
        length = arc[samples - 1];
        lenPx = length * PPB;
        wPx = style.width() * PPB;
        headPx = 15.0f * style.width() / 0.46f;
        cols = Math.max(1, (int) Math.ceil(lenPx));
        rows = Math.max(1, (int) Math.ceil(wPx * BAND) + 1);
        passTime = new float[cols];
        clear = new float[cols * rows];
        for (int i = 0; i < cols; i++) {
            float s = Math.min(length, (i + 0.5f) / PPB);
            float tau = timeAtArc(s);
            passTime[i] = tau;
            Vector3f tip = sample(tips, tau), dir = sample(dirs, tau);
            for (int j = 0; j < rows; j++) {
                Vector3f p = new Vector3f(dir).mul(-(j + 0.5f) / PPB).add(tip);
                float r = (float) Math.hypot(p.x / -p.z, p.y / -p.z);
                float k = clamp((r - CLEAR_IN) / (CLEAR_OUT - CLEAR_IN));
                clear[j * cols + i] = 0.45f + 0.55f * k * k * (3 - 2 * k);
            }
        }
        Vector3f first = tips.get(0), end = tips.get(tips.size() - 1);
        Vector2f dir = new Vector2f(end.x / -Math.min(end.z, -0.05f) - first.x / -Math.min(first.z, -0.05f),
                end.y / -Math.min(end.z, -0.05f) - first.y / -Math.min(first.z, -0.05f));
        screenDirection = dir.lengthSquared() < 1.0E-8f ? new Vector2f(-0.8f, -0.6f) : dir.normalize();
        texture = new DynamicTexture(cols, rows, true);
        location = new ResourceLocation(StardewCraft.MODID, "dynamic/katana_slash_" + (serial++));
        Minecraft.getInstance().getTextureManager().register(location, texture);
    }

    /** Longest it can still show anything, in clip milliseconds. */
    @Override
    public float endTime() {
        return clip.cutEnd() + (400 * style.life() + style.linger()) + 40;
    }

    /** Direction the tip crossed the screen, x right and y up. */
    @Override
    public Vector2f screenDirection() {
        return new Vector2f(screenDirection);
    }

    /**
     * Heat under the crescent and the glint riding the tip. Each stretch of the path glows as the
     * tip passes and dies down after; the light dims near the crosshair like the pixels do.
     */
    @Override
    public void renderGlow(PoseStack pose, MultiBufferSource buffers, float t) {
        float tc = t - clip.cutStart();
        if (tc <= 0 || t > endTime()) return;
        Matrix4f m = pose.last().pose();
        float shown = Math.min(tc, cut);
        int n = tips.size();
        int last = Math.min(n - 1, (int) Math.ceil(shown / cut * (n - 1)));
        float outer = 0.07f, inner = rows / PPB * 1.25f * haloInner(), decay = 120 * style.life();
        VertexConsumer halo = buffers.getBuffer(SoftFx.Sprite.HALO.add());
        for (int i = 1; i <= last; i++) {
            float ta = cut * (i - 1) / (n - 1), tb = Math.min(shown, cut * i / (n - 1));
            Vector3f a = sample(tips, ta), b = sample(tips, tb);
            Vector3f da = sample(dirs, ta), db = sample(dirs, tb);
            int ca = heat(tc - ta), cb = heat(tc - tb);
            float aa = glow(tc - ta, decay, a), ab = glow(tc - tb, decay, b);
            band(halo, m, new Vector3f(da).mul(outer).add(a), new Vector3f(da).mul(-inner).add(a), ca, aa,
                    new Vector3f(db).mul(outer).add(b), new Vector3f(db).mul(-inner).add(b), cb, ab);
        }
        float glintEnd = cut + 70;
        if (tc < glintEnd) {
            Vector3f tip = sample(tips, shown);
            float speed = (arcAtTime(shown + 3) - arcAtTime(shown - 3)) / 6;
            float fade = tc < cut ? Math.min(1, tc / 12) : 1 - (tc - cut) / 70;
            float size = Math.min(glintMax(), (0.07f + 2.2f * speed) * (0.7f + 0.3f * style.width() / 0.46f));
            Vector3f right = ViewBasis.right(), up = ViewBasis.up();
            SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, tip, right, up, size * 2.4f, 0,
                    tipColor(), 0.55f * fade);
            SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.STAR.add()), m, tip, right, up, size * 1.6f,
                    tc * 0.004f, starColor(), fade);
        }
    }

    /** The halo's colour {@code age} ms after the tip passed. */
    int heat(float age) {
        return SoftFx.ramp(age / 160, 0xFFD890, 0xFF8A2E, 0xE0441A);
    }

    /** The halo's strength, and how far it reaches into the band, against the katana's. */
    float haloStrength() {
        return 1;
    }

    float haloInner() {
        return 1;
    }

    /** Cap on the tip glint's size; fast windups otherwise blow it up. */
    float glintMax() {
        return Float.MAX_VALUE;
    }

    int tipColor() {
        return 0xFF8A30;
    }

    int starColor() {
        return 0xFFF0C8;
    }

    private float glow(float age, float decay, Vector3f at) {
        float r = (float) Math.hypot(at.x / -at.z, at.y / -at.z);
        float k = clamp((r - CLEAR_IN) / (CLEAR_OUT - CLEAR_IN));
        float clearance = 0.3f + 0.7f * k * k * (3 - 2 * k);
        return 0.6f * haloStrength() * (float) Math.exp(-Math.max(0, age) / decay) * clearance;
    }

    private static void band(VertexConsumer out, Matrix4f m, Vector3f ao, Vector3f ai, int ca, float aa,
            Vector3f bo, Vector3f bi, int cb, float ab) {
        int a = Math.round(aa * 255), b = Math.round(ab * 255);
        if (a == 0 && b == 0) return;
        SoftFx.vertex(out, m, ao.x, ao.y, ao.z, 0.5f, 0, ca >> 16 & 0xFF, ca >> 8 & 0xFF, ca & 0xFF, a);
        SoftFx.vertex(out, m, bo.x, bo.y, bo.z, 0.5f, 0, cb >> 16 & 0xFF, cb >> 8 & 0xFF, cb & 0xFF, b);
        SoftFx.vertex(out, m, bi.x, bi.y, bi.z, 0.5f, 1, cb >> 16 & 0xFF, cb >> 8 & 0xFF, cb & 0xFF, b);
        SoftFx.vertex(out, m, ai.x, ai.y, ai.z, 0.5f, 1, ca >> 16 & 0xFF, ca >> 8 & 0xFF, ca & 0xFF, a);
    }

    @Override
    public void close() {
        Minecraft.getInstance().getTextureManager().release(location);
    }

    /** {@code t} is the clip time; the band is drawn up to where the blade is now. */
    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, float t) {
        float tc = t - clip.cutStart();
        if (tc <= 0 || t > endTime()) return;
        float frame = (float) Math.floor(tc / FRAME_MS) * FRAME_MS + FRAME_MS * 0.5f;
        float head = arcAtTime(Math.min(tc, cut));
        float h = length <= 0 ? 0 : head / length;
        // Colours and cooling advance on 20 ms frames. While the blade is still cutting, the
        // head is repainted every frame so the crescent never lags the steel.
        if (frame != drawnFrame || tc < cut) {
            paint(Math.min(frame, Math.max(tc, 0)), h);
            drawnFrame = frame;
        }
        VertexConsumer out = buffers.getBuffer(RenderType.text(location));
        Matrix4f m = pose.last().pose();
        float shown = Math.min(tc, cut);
        int last = Math.min(tips.size() - 1, (int) Math.ceil(shown / cut * (tips.size() - 1)));
        float band = rows / PPB;
        for (int i = 1; i <= last; i++) {
            float ta = cut * (i - 1) / (tips.size() - 1), tb = Math.min(shown, cut * i / (tips.size() - 1));
            Vector3f a = sample(tips, ta), b = sample(tips, tb);
            Vector3f ai = new Vector3f(sample(dirs, ta)).mul(-band).add(a);
            Vector3f bi = new Vector3f(sample(dirs, tb)).mul(-band).add(b);
            float ua = arcAtTime(ta) * PPB / cols, ub = arcAtTime(tb) * PPB / cols;
            // The text type culls back faces, and a cut sweeping the other way turns the band
            // around, so each quad goes in both windings and whichever faces the eye is drawn.
            vertex(out, m, a, ua, 0);
            vertex(out, m, b, ub, 0);
            vertex(out, m, bi, ub, 1);
            vertex(out, m, ai, ua, 1);
            vertex(out, m, ai, ua, 1);
            vertex(out, m, bi, ub, 1);
            vertex(out, m, b, ub, 0);
            vertex(out, m, a, ua, 0);
        }
    }

    private static void vertex(VertexConsumer out, Matrix4f m, Vector3f p, float u, float v) {
        PortVertex.of(out).addVertex(m, p.x, p.y, p.z).setColor(255, 255, 255, 255).setUv(u, v).setLight(0xF000F0).endVertex();
    }

    private void paint(float t, float h) {
        NativeImage image = texture.getPixels();
        if (image == null) return;
        for (int j = 0; j < rows; j++) {
            for (int i = 0; i < cols; i++) {
                float a = (h * lenPx) - (i + 0.5f);
                float idx = pixel(a, j + 0.5f, t, h, clear[j * cols + i], passTime[i]);
                if (Float.isNaN(idx)) {
                    image.setPixelRGBA(i, j, 0);
                } else {
                    int[] pal = palette();
                    int rgb = pal[Math.min(pal.length - 1, Math.round(idx))];
                    // NativeImage stores ABGR.
                    image.setPixelRGBA(i, j, 0xFF000000 | (rgb & 0xFF) << 16 | (rgb & 0xFF00) | (rgb >> 16 & 0xFF));
                }
            }
        }
        texture.upload();
    }

    /** The colours {@link #pixel} indexes. */
    int[] palette() {
        return PAL;
    }

    /** Palette index or NaN. a: px behind the head, dpx: px in from the tip path, t: ms since the cut began. */
    float pixel(float a, float dpx, float t, float h, float clear, float pass) {
        float length = h * lenPx;
        float w = width(a, length, h);
        if (w <= 0.4f || dpx < 0) return Float.NaN;
        float s = a / length;
        float reach = w * (1 + (0.08f < s && s < 0.85f ? tongue(a) : 0));
        if (dpx >= reach) return Float.NaN;
        float d = dpx / w;
        float tau = t - pass;
        int sd = style.seed() * 101;
        float flow = vnoise(a / 4.0f, dpx / 1.1f, 3 + sd);
        float deep = vnoise(a / 9.0f, dpx / 0.7f, 5 + sd);
        float bright = Math.max(0, 0.56f * (1 - s / 0.62f));
        float base;
        if (dpx < 1.0f) {
            base = 1 + 1.6f * s;
            if (s > 0.6f && ((int) a) % 3 == 0) return Float.NaN;
        } else if (d < bright) {
            base = d < bright * 0.55f ? 1 : 2;
        } else if (d > 1) {
            base = dpx > reach - 1.2f ? 7 : 6;
        } else if (d > 0.74f) {
            base = 6;
        } else {
            base = 4 + (flow > 0.62f ? -1 : flow < 0.3f ? 1 : 0);
            if (d > 0.45f && deep > 0.7f) base = deep > 0.8f ? 7 : 6;
            float curl = curl(a, dpx, length, w);
            if (!Float.isNaN(curl)) base = curl;
        }
        if (dpx >= 1.0f) base += 2.0f * Math.max(0, s - 0.35f);
        if (cut - 15 <= t && t <= cut - 15 + style.peak() && 0.06f < s && s < 0.3f && 1 <= dpx && dpx < 1 + w * 0.2f) {
            base = 0;
        }
        float life0 = style.life();
        float cool = Math.max(0, (tau - 90 * life0 * clear) / (60 * life0 * clear));
        float strand = vnoise(a / 45.0f, dpx / 0.75f, 11 + sd);
        float life = (float) ((150 + 200 * Math.pow(strand, 1.5) + (s < 0.3f ? 90 * (1 - s / 0.3f) : 0)) * life0 * clear);
        // The strongest strands stay on as a maroon scorch line, so the next cut crosses them.
        boolean scorch = strand > 0.62f && dpx >= 1.0f && clear > 0.95f;
        if (scorch) life += style.linger() * (strand - 0.62f) / 0.38f;
        if (tau > life) return Float.NaN;
        float idx = base + cool;
        if (scorch) return Math.min(idx, 8);
        return idx < 8.6f ? idx : Float.NaN;
    }

    float width(float a, float length, float h) {
        if (a < 0 || a > length) return 0;
        float s = a / length;
        float beak = (float) Math.pow(Math.min(1, a / headPx), 0.8);
        float body = s < 0.2f ? 1 : (float) Math.pow((1 - s) / 0.8f, 1.5);
        return wPx * (0.55f + 0.45f * h) * beak * (0.09f + 0.91f * body);
    }

    /** Saw teeth along the inner edge whose tips point at the tail. */
    private float tongue(float a) {
        int i = 0;
        float pos = 6.0f;
        while (pos < a) {
            float period = 11 + 7 * h32(i, 7, style.seed());
            if (a < pos + period) {
                float q = (a - pos) / period;
                float amp = 0.16f + 0.24f * h32(i, 9, style.seed());
                return q < 0.8f ? amp * (float) Math.pow(q / 0.8f, 1.3) : amp * (1 - (q - 0.8f) / 0.2f);
            }
            pos += period;
            i++;
        }
        return 0;
    }

    /** Fire-scroll curl in the belly: an open ring, gap facing the head. */
    private float curl(float a, float dpx, float length, float w) {
        if (length < lenPx * 0.7f || w < 11) return Float.NaN;
        float dx = a - length * 0.3f, dy = dpx - w * 0.55f;
        double r = Math.hypot(dx, dy), ang = Math.atan2(dy, dx);
        if (1.6 < r && r < 2.7 && !(-0.9 < ang && ang < 0.5)) return 5;
        if (r < 1.0) return 6;
        return Float.NaN;
    }

    private float arcAtTime(float tc) {
        float f = clamp(tc / cut) * (arc.length - 1);
        int i = Math.min(arc.length - 2, (int) f);
        return arc[i] + (arc[i + 1] - arc[i]) * (f - i);
    }

    private float timeAtArc(float s) {
        for (int i = 1; i < arc.length; i++) {
            if (arc[i] >= s) {
                float span = arc[i] - arc[i - 1];
                float f = span <= 0 ? 0 : (s - arc[i - 1]) / span;
                return cut * (i - 1 + f) / (arc.length - 1);
            }
        }
        return cut;
    }

    Vector3f sample(List<Vector3f> list, float tc) {
        float f = clamp(tc / cut) * (list.size() - 1);
        int i = Math.min(list.size() - 2, (int) f);
        return new Vector3f(list.get(i)).lerp(list.get(i + 1), f - i);
    }

    private static float clamp(float v) {
        return Math.max(0, Math.min(1, v));
    }
}
