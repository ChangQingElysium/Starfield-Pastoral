package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Where the iron edge lands (铁刃/设计.md, 命中): a thick V-shaped notch, a white rim over steel and dark iron inside
 * ({@link #NOTCH}), white for the first 40 ms, then cooling and closing from its arms; three sparks fly off along the
 * stroke. A crit cuts deeper ({@link #NOTCH_DEEP}) with more sparks and a four-pointed white flash ({@link #STAR}).
 * The charged strike's notch is red-hot; the cold strike's is pale with white sparks. Drawn for a stroke running
 * across, turned for one running up or down.
 */
public final class ForgedHitBurst extends KnifeBoard {
    public enum Kind { CUT, FURY, WEAK }

    /** 0 white, 1 steel, 2 dark iron, 3 yellow-white, 4 orange, 5 red, 6 ice, 7 blue-grey. */
    private static final int[] PAL = {0xFFFFF4, 0xA8AEBE, 0x43465E, 0xFFF0B8, 0xFFB648, 0xC24A22, 0xE2E8F0, 0x7C8498};
    private static final String KEYS = "WSD";
    private static final int MAX = 24;
    private static final List<ForgedHitBurst> ACTIVE = new ArrayList<>();
    private static final String[] NOTCH = {
            "WW.........WW",
            ".WSS.....SSW.",
            "..WSSD.DSSW..",
            "...WSDDDSW...",
            "....WSDSW....",
            ".....WDW.....",
            "......W......"};
    private static final String[] NOTCH_DEEP = {
            "WW...........WW",
            ".WSS.......SSW.",
            "..WSSD...DSSW..",
            "...WSSD.DSSW...",
            "....WSDDDSW....",
            ".....WSDSW.....",
            "......WDW......",
            ".......W......."};
    private static final String[] STAR = {
            "...W...",
            "...W...",
            "..WWW..",
            "WWWWWWW",
            "..WWW..",
            "...W...",
            "...W..."};
    /** Sparks: (u, v) start offsets and their flight per 100 ms, along the stroke. */
    private static final int[][] SPARKS = {{1, 1, 5, 2}, {0, -1, 6, -1}, {2, 0, 4, 3}, {-1, 1, -3, 3}, {1, -2, 5, -3}};

    private final Vec3 origin;
    private final Vector3f cut;
    private final boolean crit;
    private final Kind kind;

    private ForgedHitBurst(Vec3 origin, double start, Vector3f cut, boolean own, boolean crit, Kind kind) {
        super(start, own);
        this.origin = origin;
        this.cut = cut;
        this.crit = crit;
        this.kind = kind;
    }

    public static void spawn(Vec3 origin, double nowMs, Vector3f cut, long seed, boolean own, boolean crit, Kind kind) {
        if (ACTIVE.size() >= MAX) com.stardew.craft.port.PortJava.removeFirst(ACTIVE).close();
        ACTIVE.add(new ForgedHitBurst(origin, nowMs, cut, own, crit, kind));
    }

    public static void clear() {
        ACTIVE.forEach(KnifeBoard::close);
        ACTIVE.clear();
    }

    public static void renderWorld(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera,
            double nowMs, boolean ownInHand) {
        KnifeBoard.renderWorld(ACTIVE, pose, buffers, camera, nowMs, ownInHand);
        buffers.endBatch(SoftFx.Sprite.GLOW.add());
    }

    public static void renderHand(PoseStack pose, MultiBufferSource buffers, Camera camera, double nowMs, float fovScale) {
        KnifeBoard.renderHand(ACTIVE, pose, buffers, camera, nowMs, fovScale);
    }

    @Override
    Vec3 origin() {
        return origin;
    }

    @Override
    Vector3f cut() {
        return cut;
    }

    @Override
    float lifeMs() {
        return crit || kind != Kind.CUT ? 420 : 340;
    }

    @Override
    float scale() {
        return crit || kind != Kind.CUT ? 1.0f : 0.85f;
    }

    @Override
    int[] palette() {
        return PAL;
    }

    @Override
    void light(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f right, Vector3f up, float age) {
        float life = crit || kind == Kind.FURY ? 90 : 45;
        int rgb = kind == Kind.FURY ? 0xE8682A : 0xFFF0B8;
        if (age < life) SoftFx.billboard(buffers.getBuffer(SoftFx.Sprite.GLOW.add()), m, at, right, up, crit ? 0.3f : 0.16f, 0, rgb,
                (crit || kind == Kind.FURY ? 0.32f : 0.18f) * (1 - age / life));
    }

    private boolean turn;
    private int su, sv;

    private void put(PixelGrid g, double u, double v, int i) {
        u *= su;
        v *= sv;
        double x = turn ? v : u, y = turn ? u : v;
        g.put((int) Math.floor(x(x)), (int) Math.floor(y(y)), i);
    }

    /** The colour of key {@code ch} for this kind, {@code cool} steps on. */
    private int tone(char ch, boolean white, int cool) {
        int i = KEYS.indexOf(ch);
        if (white) return kind == Kind.FURY ? 3 : 0;
        if (kind == Kind.FURY) return i == 0 ? (cool == 0 ? 3 : 4) : i == 1 ? (cool < 2 ? 4 : 5) : 5;
        if (kind == Kind.WEAK) return i == 0 ? (cool < 2 ? 0 : 6) : i == 1 ? 6 : 7;
        return i == 0 ? (cool < 2 ? 0 : 1) : i == 1 ? (cool == 0 ? 1 : 7) : 2;
    }

    @Override
    void paint(PixelGrid g, int t, double cx, double cy) {
        turn = Math.abs(cy) > Math.abs(cx);
        su = (turn ? cy : cx) >= 0 ? 1 : -1;
        // the notch opens against the way the blade went on
        sv = (turn ? cx : cy) >= 0 ? -1 : 1;
        boolean white = t < 40;
        int cool = t < 120 ? 0 : t < 230 ? 1 : 2;
        String[] rows = crit ? NOTCH_DEEP : NOTCH;
        int h = rows.length, w = rows[0].length();
        // the arms close in toward the point as it goes
        double reach = t < 200 ? 99 : (w / 2.0) * (1 - (t - 200) / (lifeMs() - 220));
        if (t < lifeMs() - 20) {
            for (int r = 0; r < h; r++) {
                for (int k = 0; k < w; k++) {
                    char ch = rows[r].charAt(k);
                    if (ch == '.') continue;
                    double u = k - (w - 1) / 2.0;
                    if (Math.abs(u) > reach) continue;
                    put(g, u, (h - 1) / 2.0 - r, tone(ch, white, cool));
                }
            }
        }
        if (crit && t < 70) {
            int c = kind == Kind.FURY ? 3 : 0;
            for (int r = 0; r < STAR.length; r++)
                for (int k = 0; k < STAR[r].length(); k++)
                    if (STAR[r].charAt(k) != '.') put(g, k - 3, 3 - r, c);
        }
        // sparks flying off along the stroke
        if (t >= 20 && t < 260) {
            int n = crit ? SPARKS.length : 3;
            double f = (t - 20) / 100.0;
            for (int s = 0; s < n; s++) {
                int[] sp = SPARKS[s];
                double u = sp[0] + sp[2] * f, v = sp[1] + sp[3] * f - 1.5 * f * f;
                int c = kind == Kind.WEAK ? (t < 140 ? 0 : 6) : t < 120 ? 3 : t < 190 ? 4 : 5;
                put(g, u, v, c);
                put(g, u - Math.signum(sp[2]), v - Math.signum(sp[3]) * 0.5, kind == Kind.WEAK ? 6 : 4);
            }
        }
    }
}
