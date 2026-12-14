package com.stardew.craft.client.weapon.glow;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The meowmere's cats in the world, 「分光」: the white cat on the blade is a prism that runs. Presentation only: the
 * server owns every cat, where it flies, what it hits and how it bounces.
 *
 * <p>Each cat is the hand-built 3D cat {@code meow_cat} (喵剑/geo.py): it flies head first along its drawn path, its
 * tail swishing, its paws paddling, an ear flicking now and then; after a bounce it squashes and springs back. Behind
 * it runs a ribbon of the blade's prism light, five rows (cyan, sky, lilac, pink, apricot) with a white sheen near the
 * head, stepping in a slow pixel wave; toward its end the pixels crumble off sideways in a hand-set order. Every so
 * often it sheds a twinkle that stays where it was let go, and it leaves paw prints on the air, left and right by
 * turns; both face the camera, so a cat flying away from the eye still leaves a trail one can read. A soft light round
 * it turns slowly through the prism hues.
 *
 * <p>A shot leaves the blade tip in a four-point flash with a ring of eight prism beads. A bounce lays a ring of prism
 * dashes and a paw print on the face it struck, and throws four twinkles along it. A cat that is gone pounces: it
 * lunges, flashes and shrinks into twinkles.
 *
 * <p>The symphony: prism motes gather at the blade tip; a big white cat (the same model, larger) springs from the tip
 * in an arc to a point ahead and above, stops for a beat lit, and breaks: a prism flashes, five prism lines fan out
 * along the five cats' ways, the big cat shrinks away throwing voxels of all five hues, and the five cats come off the
 * point on their lines, each tinted one hue and dragging a ribbon of that hue alone.
 */
public final class MeowFx {
    private static final DendriteMesh CAT_MESH = new DendriteMesh("meow_cat", "meow_cat_paint", "meow_cat_lit");
    /** Blocks per model unit for a flying cat (about three quarters of a block nose to tail); the big cat is {@link #BIG} times it. */
    private static final float CAT_SC = 0.034f, BIG = 2.4f;
    /** The model point a cat's drawn position stands for: the middle of its head. */
    private static final Vector3f ANCHOR = new Vector3f(0, 4, 3);
    /** The symphony's beats, ms from the cast. */
    static final double GATHER = 90, LEAP = 80, SPLIT = 240, BREAK = 290, GONE = 380, SYMPHONY_LIFE = 1300;
    private static final float RIBBON_PX = 1 / 16f, RIBBON_FULL = 3.4f;
    /** Pentatonic steps the five cats sound at the split, semitones up. */
    private static final int[] CHORD = {0, 2, 4, 7, 9};

    /** The ribbon's pixel wave: hand-set runs of up and down, never a regular period. */
    private static final int[] WAVE = {0, 0, 0, 0, 0, 1, 1, 1, 1, 0, 0, 0, 1, 1, 1, 1, 1, 1, 0, 0, 0, 0, 1, 1, 0, 0, 0, 0, 0, 1,
            1, 1, 0, 0};
    /** Light (L) and base (B) tone of each hue row along the ribbon, hand-drawn so the rows have grain and are never flat. */
    private static final String[] TONE = {
            "LLLBLLLLBLLLLLBBLLLLLBLLLLBLLLLLLBLL",
            "BBLBBBBBBLBBBBBBBLBBBBBLLBBBBBLBBBBB",
            "LBBBBBLBBBBBBBLBBBBBBBBBLBBBBBBBBLBB",
            "BBBBLBBBBBBBLLBBBBBLBBBBBBBBLBBBBBBB",
            "BBLBBBBBBBBBBBBLBBBBBBLBBBBBBBBBBLBB"};
    /** The sheen along the top: present (#) or a gap (.), hand-set. */
    private static final String SHEEN = "####.######.###########..#####.#####";
    /** The ribbon winds round its way in a slow helix, so from behind it reads as a ring of prism: side and up, in pixels. */
    private static final int[][] SWAY = {{0, 3}, {1, 3}, {2, 2}, {3, 1}, {3, 0}, {3, -1}, {2, -2}, {1, -3}, {0, -3}, {-1, -3},
            {-2, -2}, {-3, -1}, {-3, 0}, {-3, 1}, {-2, 2}, {-1, 3}};
    /** Crumbling order: a pixel goes once the fade passes its digit (tenths); rows top to bottom. */
    private static final String[] PEEL = {
            "739148260517394826051739",
            "582706139485271603948527",
            "916384725091638472509163",
            "264951803726495180372649",
            "471629358147162935814716"};
    /** Twinkles riding the ribbon: column (of 40) and how far off its middle, in pixels. */
    private static final int[][] RIBBON_STARS = {{4, 5}, {15, -6}, {23, 4}, {33, -5}};
    /** Twinkles a cat sheds: blocks of travel to the next, then side and up offsets in sixteenths. Hand-set. */
    private static final float[][] SHED = {{0.7f, 3, 2}, {0.9f, -4, -1}, {0.6f, 1, 4}, {1.1f, -2, -3}, {0.8f, 5, 0},
            {0.65f, -5, 3}, {1.0f, 2, -4}};
    private static final float PAW_STEP = 1.6f;
    /** Where the symphony's gathering motes start round the tip: angle (degrees on the view plane) and distance (blocks). */
    private static final float[][] GATHER_FROM = {{20, 0.8f}, {75, 0.6f}, {130, 0.9f}, {170, 0.7f}, {215, 0.85f}, {260, 0.6f},
            {300, 0.95f}, {340, 0.7f}, {105, 1.0f}};
    /**
     * 3D debris, hand-set. Each row: speed along the throw, lift, sideways, size x/y/z in texels, life ms, spin (rad/s),
     * colour (0 the hue, 1 its light, 2 cream fur, 3 warm white). Prism sticks are long and thin; fur bits are cubes.
     */
    private static final float[][] BREAK_KIT = {{2.6f, 1.2f, -0.35f, 1, 1, 3, 760, 9, 0}, {1.8f, 2.0f, 0.4f, 1.5f, 1.5f, 1.5f, 700, 6, 2},
            {3.2f, 0.5f, 0.1f, 1, 1, 2.5f, 820, 11, 1}, {1.2f, 1.7f, -0.55f, 2, 2, 2, 640, 5, 2}};
    /** A cat that hits throws these round its way: angle on the face plane (degrees) instead of sideways. */
    private static final float[][] HIT_KIT = {{1.6f, 1.4f, 20, 1, 1, 3, 620, 10, 0}, {1.3f, 1.9f, 85, 1.5f, 1.5f, 1.5f, 560, 6, 2},
            {1.8f, 1.1f, 150, 1, 1, 2.5f, 640, 12, 1}, {1.2f, 1.6f, 215, 1, 1, 3, 600, 8, 0}, {1.5f, 2.1f, 270, 2, 2, 2, 520, 5, 2},
            {1.7f, 1.3f, 330, 1, 1, 2, 580, 11, 3}};
    /** A bounce flicks three off along the face. */
    private static final float[][] BOUNCE_KIT = {{1.4f, 0.9f, 40, 1, 1, 2.5f, 460, 12, 0}, {1.1f, 1.2f, 160, 1.5f, 1.5f, 1.5f, 420, 7, 2},
            {1.5f, 0.8f, 280, 1, 1, 2, 480, 10, 1}};
    /** A crit claw sheds four along the cut. */
    private static final float[][] CLAW_KIT = {{2.0f, 1.1f, -0.2f, 1, 1, 3, 560, 11, 0}, {1.5f, 1.6f, 0.3f, 1.5f, 1.5f, 1.5f, 520, 6, 2},
            {2.4f, 0.7f, 0.05f, 1, 1, 2.5f, 600, 9, 1}, {1.2f, 1.4f, -0.4f, 1, 1, 2, 500, 13, 3}};
    private static final Vector3f[] AXES = {new Vector3f(1, 0.3f, 0).normalize(), new Vector3f(0.2f, 1, 0.4f).normalize(),
            new Vector3f(0.6f, 0, 1).normalize(), new Vector3f(1, 1, 0.2f).normalize(), new Vector3f(0, 0.5f, 1).normalize(),
            new Vector3f(0.8f, 0.2f, 0.6f).normalize()};

    private static final List<Spark> SPARKS = new ArrayList<>();
    private static final List<Paw> PAWS = new ArrayList<>();
    private static final List<Board> BOARDS = new ArrayList<>();
    private static final List<FxBox.Piece> PIECES = new ArrayList<>();
    private static final List<Symphony> SYMPHONIES = new ArrayList<>();
    private static final Map<Integer, Cat> CATS = new HashMap<>();
    @Nullable private static int[] nodes;
    /** Whether weapon effects are on; with them off only the cats' bodies are drawn (the projectile still needs one). */
    private static boolean full = true;

    private MeowFx() {}

    /** A cat as last drawn. */
    public static final class Cat {
        final int id, owner, hue;
        final double born;
        Vec3 head;
        final Vector3f dir = new Vector3f(0, 0, 1);
        Vec3 vel = Vec3.ZERO;
        List<Vec3> ribbon = List.of();
        List<Float> tex = List.of();
        int bounces;
        double squashAt = -1e9, goneAt;
        boolean gone;
        float travelled, nextShed = 0.4f, nextPaw = 0.5f;
        int shed, paws;

        Cat(int id, int owner, int hue, Vec3 head, double now) {
            this.id = id;
            this.owner = owner;
            this.hue = hue;
            this.head = head;
            this.born = now;
        }
    }

    /** A twinkle left in the air (or thrown along a face): it plays the twinkle frames once. */
    private record Spark(Vec3 at, Vec3 vel, double start, int hue, float px) {}

    /** A paw print: on the air facing the camera, or pressed on a face ({@code r}, {@code u} non-null). */
    private record Paw(Vec3 at, double start, @Nullable Vector3f r, @Nullable Vector3f u, float px, double life) {}

    /** A flat hand-drawn sprite: frames shown in turn, facing the camera or lying on a face. */
    private record Board(Vec3 at, double start, String[][] frames, double frameMs, @Nullable Vector3f r, @Nullable Vector3f u,
            float px, int hue) {}


    /** One symphony: where the big cat springs from and to, and the five lanes. */
    private static final class Symphony {
        final int caster;
        final double start;
        final Vec3 p0, p1, p2;
        final Vector3f right, up, look;
        final Vector3f[] lanes = new Vector3f[5];
        int sounded;
        boolean broke;
        Vec3 lastLeap;
        float leapRun;

        Symphony(int caster, double start, Vec3 p0, Vec3 p1, Vec3 p2, Vector3f right, Vector3f up, Vector3f look) {
            this.caster = caster;
            this.start = start;
            this.p0 = p0;
            this.p1 = p1;
            this.p2 = p2;
            this.right = right;
            this.up = up;
            this.look = look;
            this.lastLeap = p0;
            for (int k = 0; k < 5; k++) {
                // The server fans the five cats eight degrees apart about the look, left to right
                double a = Math.toRadians((k - 2) * 8.0);
                lanes[k] = new Vector3f(look).mul((float) Math.cos(a)).add(new Vector3f(right).mul((float) Math.sin(a))).normalize();
            }
        }

        Vec3 leapAt(double q) {
            double a = (1 - q) * (1 - q), b = 2 * q * (1 - q), c = q * q;
            return new Vec3(p0.x * a + p1.x * b + p2.x * c, p0.y * a + p1.y * b + p2.y * c, p0.z * a + p1.z * b + p2.z * c);
        }
    }

    public static void setFull(boolean on) {
        full = on;
    }

    public static void clear() {
        SPARKS.clear();
        PAWS.clear();
        BOARDS.clear();
        PIECES.clear();
        SYMPHONIES.clear();
        CATS.clear();
    }

    /** The symphony was cast by {@code caster} looking along {@code look} from {@code eye}; {@code fp}: seen from its own eye. */
    public static void symphony(int caster, Vec3 eye, Vec3 look, boolean fp, double now) {
        Vector3f f = new Vector3f((float) look.x, (float) look.y, (float) look.z).normalize();
        Vector3f r = new Vector3f(f).cross(0, 1, 0);
        if (r.lengthSquared() < 1e-4f) r.set(1, 0, 0);
        r.normalize();
        Vector3f u = new Vector3f(r).cross(f).normalize();
        // From the blade tip (low and to the right of the eye) to a point ahead and a little above the line of sight
        Vec3 p0 = fp ? add(eye, f, 0.9f, r, 0.55f, u, -0.35f) : add(eye, f, 0.5f, r, 0.45f, u, -0.5f);
        // Seen from behind (third person) it breaks higher and farther, clear of the caster's head
        Vec3 p2 = fp ? add(eye, f, 2.4f, r, -0.1f, u, 0.3f) : add(eye, f, 3.0f, r, 0.2f, u, 1.1f);
        Vec3 p1 = p0.add(p2).scale(0.5).add(u.x * 0.7 + f.x * 0.2, u.y * 0.7 + f.y * 0.2, u.z * 0.7 + f.z * 0.2);
        SYMPHONIES.removeIf(s -> s.caster == caster);
        SYMPHONIES.add(new Symphony(caster, now, p0, p1, p2, r, u, f));
    }

    /** True while a symphony of {@code owner} has not yet broken: its cats wait inside the big cat. */
    public static boolean holding(int owner, double now) {
        for (Symphony s : SYMPHONIES) if (s.caster == owner && now - s.start < SPLIT) return true;
        return false;
    }

    /** The point a symphony of {@code owner} breaks at, for its cats to come off; null if none is breaking now. */
    @Nullable
    public static Vec3 splitPoint(int owner, double now) {
        for (Symphony s : SYMPHONIES) if (s.caster == owner && now - s.start < SPLIT + 600) return s.p2;
        return null;
    }

    @Nullable
    public static Cat known(int id) {
        return CATS.get(id);
    }

    /** The cat {@code id} is drawn at {@code head} this frame, going {@code vel}. */
    public static Cat cat(int id, int owner, Vec3 head, Vec3 vel, double now) {
        Cat c = CATS.get(id);
        if (c == null) {
            int hue = -1;
            for (Symphony s : SYMPHONIES) {
                if (s.caster != owner || now - s.start > SPLIT + 600) continue;
                Vector3f v = new Vector3f((float) vel.x, (float) vel.y, (float) vel.z).normalize();
                float best = -2;
                for (int k = 0; k < 5; k++) {
                    float d = v.dot(s.lanes[k]);
                    if (d > best) {
                        best = d;
                        hue = k;
                    }
                }
            }
            c = new Cat(id, owner, hue, head, now);
            CATS.put(id, c);
            if (hue < 0 && full) launch(head, now);
        }
        Vec3 step = head.subtract(c.head);
        double len = step.length();
        // Head along its velocity: the drawn steps jitter back now and then as the client corrects, and a cat must not turn round
        if (vel.lengthSqr() > 1e-6) {
            Vec3 n = vel.normalize();
            c.dir.set((float) n.x, (float) n.y, (float) n.z);
        } else if (len > 1e-4) {
            c.dir.set((float) (step.x / len), (float) (step.y / len), (float) (step.z / len));
        }
        if (len < 2 && full) {
            c.travelled += (float) len;
            while (c.travelled >= c.nextShed) {
                float[] sh = SHED[c.shed % SHED.length];
                Vector3f r = side(c.dir), u = new Vector3f(r).cross(c.dir).normalize();
                Vec3 at = add(head, c.dir, -0.25f, r, sh[1] / 16f, u, sh[2] / 16f);
                SPARKS.add(new Spark(at, Vec3.ZERO, now, c.hue >= 0 ? c.hue : c.shed % 5, 1 / 22f));
                c.shed++;
                c.nextShed += sh[0];
            }
            while (c.travelled >= c.nextPaw) {
                Vector3f r = side(c.dir);
                float sd = c.paws % 2 == 0 ? 0.11f : -0.11f;
                PAWS.add(new Paw(add(head, c.dir, -0.35f, r, sd, new Vector3f(0, 1, 0), -0.08f), now, null, null, 1 / 26f, 650));
                c.paws++;
                c.nextPaw += PAW_STEP;
            }
        }
        c.head = head;
        c.vel = vel;
        return c;
    }

    /** Where the cat is and the ribbon behind it, head first ({@code tex} its arc length). */
    public static void ribbon(Cat c, List<Vec3> trail, List<Float> tex) {
        c.ribbon = trail;
        c.tex = tex;
    }

    /** Watches the bounce count; a new bounce squashes the cat and marks the face it struck. */
    public static void bounce(Cat c, int bounces, Vec3 pos, Vec3 vel, double now) {
        if (bounces <= c.bounces) {
            c.bounces = Math.max(c.bounces, bounces);
            return;
        }
        Vec3 dv = vel.subtract(c.vel);
        c.bounces = bounces;
        c.squashAt = now;
        if (!full) return;
        Vector3f n = dv.lengthSqr() < 1e-6 ? new Vector3f(0, 1, 0) : new Vector3f((float) dv.x, (float) dv.y, (float) dv.z).normalize();
        Vector3f r = new Vector3f(n).cross(Math.abs(n.y) > 0.9f ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0)).normalize();
        Vector3f u = new Vector3f(n).cross(r).normalize();
        Vec3 at = pos.add(n.x * 0.02, n.y * 0.02, n.z * 0.02);
        BOARDS.add(new Board(at, now, new String[][] {MeowArt.BOING_1, MeowArt.BOING_2, MeowArt.BOING_3}, 90, r, u, 1 / 16f, 0));
        PAWS.add(new Paw(at.add(n.x * 0.01, n.y * 0.01, n.z * 0.01), now, r, u, 1 / 20f, 900));
        for (int k = 0; k < 4; k++) {
            double a = Math.toRadians(35 + k * 90 + (k % 2) * 20);
            Vec3 v = new Vec3(r.x * Math.cos(a) + u.x * Math.sin(a), r.y * Math.cos(a) + u.y * Math.sin(a), r.z * Math.cos(a) + u.z * Math.sin(a))
                    .scale(1.4).add(n.x * 0.6, n.y * 0.6, n.z * 0.6);
            SPARKS.add(new Spark(at, v, now + k * 15, (bounces + k) % 5, 1 / 20f));
        }
        ringKit(BOUNCE_KIT, at, n, r, u, bounces, now);
        sound(pos, SoundEvents.NOTE_BLOCK_BELL.value(), 0.45f, 1.2f + 0.2f * bounces);
        sound(pos, SoundEvents.AMETHYST_BLOCK_CHIME, 0.5f, 1.5f);
    }

    /** A cat struck something at {@code point}: twinkles burst round it (the board is {@link MeowHitBurst}'s). */
    public static void hit(Vec3 point, double now) {
        for (int k = 0; k < 5; k++) {
            double a = Math.toRadians(k * 72 + 18);
            Vec3 v = new Vec3(Math.cos(a) * 1.3, 0.9 + (k % 2) * 0.6, Math.sin(a) * 1.3);
            SPARKS.add(new Spark(point, v, now + k * 12, k, 1 / 18f));
        }
        Vector3f n = new Vector3f(0, 1, 0), r = new Vector3f(1, 0, 0), u = new Vector3f(0, 0, 1);
        ringKit(HIT_KIT, point, n, r, u, (int) (now / 50), now);
        sound(point, SoundEvents.NOTE_BLOCK_CHIME.value(), 0.45f, 1.8f);
    }

    /** Cats not seen this frame are gone: each pounces and goes to twinkles. */
    public static void sweep(Set<Integer> seen, double now) {
        for (Cat c : CATS.values()) {
            if (c.gone || seen.contains(c.id)) continue;
            c.gone = true;
            c.goneAt = now;
            Vector3f r = side(c.dir), u = new Vector3f(r).cross(c.dir).normalize();
            for (int k = 0; k < 4; k++) {
                double a = Math.toRadians(k * 90 + 45);
                Vec3 v = new Vec3(r.x * Math.cos(a) + u.x * Math.sin(a), r.y * Math.cos(a) + u.y * Math.sin(a), r.z * Math.cos(a) + u.z * Math.sin(a));
                SPARKS.add(new Spark(c.head, v, now + 60 + k * 20, c.hue >= 0 ? c.hue : k, 1 / 20f));
            }
        }
        CATS.values().removeIf(c -> c.gone && now - c.goneAt > 200);
    }

    /** A crit claw: four pieces of prism and fur off the cut, along {@code along}. */
    public static void clawShards(Vec3 at, Vec3 along, long seed, double now) {
        if (!full) return;
        Vec3 side = along.cross(new Vec3(0, 1, 0));
        throwKit(CLAW_KIT, at, along.normalize(), side.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : side.normalize(), (int) Math.floorMod(seed, 5), now,
                (int) Math.floorMod(seed, 6));
    }

    /** Throws a kit thrown along {@code dir} with {@code side} across it. */
    private static void throwKit(float[][] kit, Vec3 at, Vec3 dir, Vec3 side, int hue, double now, int axis) {
        for (int i = 0; i < kit.length; i++) {
            float[] r = kit[i];
            Vec3 vel = dir.scale(r[0]).add(0, r[1], 0).add(side.scale(r[2] * r[0]));
            add(at, vel, r, hue, now + i * 10, axis + i);
        }
    }

    /** Throws a kit round the plane across {@code n} (a hit or a bounce face), {@code r}, {@code u} spanning it. */
    private static void ringKit(float[][] kit, Vec3 at, Vector3f n, Vector3f r, Vector3f u, int hue, double now) {
        for (int i = 0; i < kit.length; i++) {
            float[] k = kit[i];
            double a = Math.toRadians(k[2]);
            Vec3 vel = new Vec3((r.x * Math.cos(a) + u.x * Math.sin(a)) * k[0] + n.x * 0.5, (r.y * Math.cos(a) + u.y * Math.sin(a)) * k[0] + n.y * 0.5
                    + k[1] * 0.5, (r.z * Math.cos(a) + u.z * Math.sin(a)) * k[0] + n.z * 0.5);
            add(at, vel, k, hue + i, now + i * 8, i);
        }
    }

    private static void add(Vec3 at, Vec3 vel, float[] k, int hue, double start, int axis) {
        int h = Math.floorMod(hue, 5);
        int rgb = switch ((int) k[8]) {
            case 0 -> MeowArt.HUE[h];
            case 1 -> MeowArt.HUE_LIGHT[h];
            case 2 -> 0xFDECD6;
            default -> 0xFFF6EC;
        };
        PIECES.add(new FxBox.Piece(at, vel, AXES[Math.floorMod(axis, AXES.length)], k[7], start, k[6], rgb, k[3] / 16f, k[4] / 16f,
                k[5] / 16f, 3.2f));
    }

    private static void launch(Vec3 at, double now) {
        BOARDS.add(new Board(at, now, new String[][] {MeowArt.FLASH, MeowArt.FLASH, MeowArt.STAR_5}, 50, null, null, 1 / 18f, 3));
        BOARDS.add(new Board(at, now + 30, new String[][] {MeowArt.BEADS, MeowArt.BEADS}, 70, null, null, 1 / 16f, 0));
        sound(at, SoundEvents.NOTE_BLOCK_CHIME.value(), 0.4f, 1.6f);
        sound(at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.4f, 1.8f);
    }

    // ------------------------------------------------------------------------------------------------ drawing

    public static void render(PoseStack pose, MultiBufferSource.BufferSource buffers, Camera camera, double now) {
        Vec3 cam = camera.getPosition();
        Vector3f camR = new Vector3f(camera.getLeftVector()).negate(), camU = new Vector3f(camera.getUpVector());
        Matrix4f m = pose.last().pose();
        List<Runnable> glow = new ArrayList<>(), flash = new ArrayList<>();
        VertexConsumer[] out = new VertexConsumer[1];
        Matrix4f[] base = CAT_MESH.pose("idle", 0);
        if (base != null && nodes == null) {
            String[] names = {"cat", "body", "head", "ear_l", "ear_r", "paws", "legs", "tail1", "tail2"};
            int[] found = new int[names.length];
            for (int k = 0; k < names.length; k++) {
                found[k] = -1;
                for (int i = 0; i < CAT_MESH.nodeCount(); i++) if (names[k].equals(CAT_MESH.nodeName(i))) found[k] = i;
            }
            nodes = found;
        }

        // The symphonies first: their big cat, prism, lines and motes
        for (Iterator<Symphony> it = SYMPHONIES.iterator(); it.hasNext();) {
            Symphony s = it.next();
            double t = now - s.start;
            if (t > SYMPHONY_LIFE) {
                it.remove();
                continue;
            }
            if (t >= 0 && full) drawSymphony(buffers, m, cam, camR, camU, s, t, now, base, glow, flash, out);
        }

        // The cats: ribbon, body and light
        for (Cat c : CATS.values()) {
            if (full) drawRibbon(buffers, m, cam, camR, camU, c, now, glow, out);
            if (base == null) continue;
            double age = now - c.born;
            Vector3f f = new Vector3f(c.dir), r = side(f), u = new Vector3f(r).cross(f).normalize();
            Vector3f at = rel(c.head, cam);
            float sc = CAT_SC, lunge = 0;
            int tex = 0;
            if (c.gone) {
                double g = (now - c.goneAt) / 160.0;
                if (g >= 1) continue;
                lunge = (float) (0.18 * Math.sin(Math.min(1, g * 2) * Math.PI / 2));
                sc *= (float) (g < 0.35 ? 1 + 0.25 * g / 0.35 : 1.25 * (1 - (g - 0.35) / 0.65));
                tex = 1;
            }
            // In one's own eye a fresh cat starts small and grows as it gets away
            float dist = at.length();
            sc *= Math.max(0.25f, Math.min(1, dist / 3.5f));
            at.add(new Vector3f(f).mul(lunge));
            drawCat(buffers, m, at, r, u, f, sc, flyPose(base, age), squash(now - c.squashAt), tex, c.hue);
            int hue = c.hue >= 0 ? MeowArt.HUE_LIGHT[c.hue] : cycle(age);
            if (dist > 1.2f && full) glow.add(() -> SoftFx.billboard(out[0], m, at, camR, camU, 0.55f, 0, hue, 0.15f));
        }

        // Twinkles, paws, boards, voxels
        SPARKS.removeIf(sp -> now - sp.start() > 330);
        for (Spark sp : SPARKS) {
            double t = now - sp.start();
            if (t < 0) continue;
            double k = t / 1000;
            Vec3 p = sp.at().add(sp.vel().scale(k * (1 - 0.8 * k))).add(0, sp.vel().lengthSqr() > 0 ? -1.2 * k * k : 0, 0);
            sprite(buffers, m, rel(p, cam), camR, camU, sp.px(), MeowArt.TWINKLE[Math.min(5, (int) (t / 55))], sp.hue());
        }
        PAWS.removeIf(p -> now - p.start() > p.life());
        for (Paw p : PAWS) {
            double t = now - p.start();
            if (t < 0) continue;
            // Pops from the small print, holds, then goes from the bottom rows up
            String[] g = t < 60 ? MeowArt.PAW_SMALL : MeowArt.PAW;
            int keep = t < p.life() * 0.6 ? g.length : (int) Math.ceil(g.length * (1 - (t - p.life() * 0.6) / (p.life() * 0.4)));
            Vector3f c = rel(p.at().add(0, p.r() == null ? t / 1000 * 0.15 : 0, 0), cam);
            Vector3f r = p.r() != null ? p.r() : camR, u = p.u() != null ? p.u() : camU;
            sprite(buffers, m, c, r, u, p.px(), keep >= g.length ? g : java.util.Arrays.copyOf(g, Math.max(0, keep)), 0);
        }
        BOARDS.removeIf(b -> now - b.start() > b.frames().length * b.frameMs());
        for (Board b : BOARDS) {
            double t = now - b.start();
            if (t < 0) continue;
            Vector3f c = rel(b.at(), cam);
            sprite(buffers, m, c, b.r() != null ? b.r() : camR, b.u() != null ? b.u() : camU, b.px(),
                    b.frames()[Math.min(b.frames().length - 1, (int) (t / b.frameMs()))], b.hue());
            if (t < 70) flash.add(() -> SoftFx.billboard(out[0], m, c, camR, camU, 0.4f, 0, 0xFFFFFF, (float) (0.4 * (1 - t / 70))));
        }
        buffers.endBatch(PixelCanvas.squares());
        FxBox.draw(buffers, m, cam, PIECES, now);
        batch(buffers, SoftFx.Sprite.GLOW, glow, out);
        batch(buffers, SoftFx.Sprite.FLASH, flash, out);
    }

    private static void drawSymphony(MultiBufferSource.BufferSource buffers, Matrix4f m, Vec3 cam, Vector3f camR, Vector3f camU,
            Symphony s, double t, double now, @Nullable Matrix4f[] base, List<Runnable> glow, List<Runnable> flash, VertexConsumer[] out) {
        // Sounds on the beats
        if (s.sounded == 0) {
            s.sounded = 1;
            sound(s.p0, SoundEvents.AMETHYST_BLOCK_CHIME, 0.6f, 1.4f);
            sound(s.p0, SoundEvents.CAT_PURR, 0.5f, 1.25f);
        }
        if (s.sounded == 1 && t >= LEAP) {
            s.sounded = 2;
            sound(s.p0, com.stardew.craft.sound.ModSounds.MEOW.get(), 0.8f, 0.9f);
        }
        if (s.sounded == 2 && t >= SPLIT) {
            s.sounded = 3;
            sound(s.p2, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.6f, 1.3f);
        }
        for (int k = 0; k < 5; k++) {
            if (s.sounded == 3 + k && t >= SPLIT + 30 * k) {
                s.sounded++;
                sound(s.p2, SoundEvents.NOTE_BLOCK_CHIME.value(), 0.55f, (float) (0.9 * Math.pow(2, CHORD[k] / 12.0)));
            }
        }

        // The gathering: prism motes close in on the tip, each with a one-pixel tail
        if (t < GATHER) {
            double e = t / GATHER;
            e = e * e;
            for (int i = 0; i < GATHER_FROM.length; i++) {
                double a = Math.toRadians(GATHER_FROM[i][0]);
                float d = GATHER_FROM[i][1] * (float) (1 - e);
                Vector3f off = new Vector3f(s.right).mul((float) Math.cos(a) * d).add(new Vector3f(s.up).mul((float) Math.sin(a) * d));
                Vector3f p = rel(s.p0, cam).add(off);
                PixelCanvas.square(buffers, m, p, camR, camU, 2 / 16f, i % 3 == 0 ? 0xFFFFFF : MeowArt.HUE[i % 5]);
                if (d > 0.05f) {
                    Vector3f tail = new Vector3f(off).normalize().mul(2.2f / 16f);
                    PixelCanvas.square(buffers, m, new Vector3f(p).add(tail), camR, camU, 1.3f / 16f, MeowArt.HUE_LIGHT[i % 5]);
                }
            }
        }
        if (t > 40 && t < 130) {
            Vector3f c = rel(s.p0, cam);
            float a = (float) (t < 90 ? (t - 40) / 50 : 1 - (t - 90) / 40);
            glow.add(() -> SoftFx.billboard(out[0], m, c, camR, camU, 0.45f, 0, 0xF6E6FF, 0.35f * a));
            if (t > 70) sprite(buffers, m, c, camR, camU, 1 / 20f, MeowArt.FLASH, (int) (t / 30) % 5);
        }

        // The leap: the big cat springs from the tip in an arc to the split point, shedding white twinkles
        if (base != null && t >= LEAP && t < GONE) {
            double q = Math.min(1, (t - LEAP) / (SPLIT - LEAP));
            q = q * q * (3 - 2 * q);
            Vec3 at = s.leapAt(q);
            Vector3f tan = rel(s.leapAt(Math.min(1, q + 0.05)), cam).sub(rel(at, cam));
            if (q >= 0.97 || tan.lengthSquared() < 1e-6f) tan.set(s.look);
            tan.normalize();
            // From the last third of the leap it turns to face the caster, and holds so while lit
            float turn = (float) Math.max(0, Math.min(1, (t - LEAP - (SPLIT - LEAP) * 0.6) / ((SPLIT - LEAP) * 0.4 + 30)));
            Vector3f f = new Vector3f(tan).lerp(new Vector3f(s.look).negate(), turn * turn * (3 - 2 * turn)).normalize();
            Vector3f r = side(f), u = new Vector3f(r).cross(f).normalize();
            float grow = (float) Math.min(1, 0.35 + (t - LEAP) / 60 * 0.65);
            float sc = CAT_SC * BIG * grow;
            int tex = 0;
            if (t >= SPLIT && t < BREAK) {
                sc *= 1.08f;
                tex = 1;
            } else if (t >= BREAK) {
                sc *= (float) Math.max(0, 1 - (t - BREAK) / (GONE - BREAK));
                tex = 1;
            }
            if (sc > 0) drawCat(buffers, m, rel(at, cam), r, u, f, sc, leapPose(base, t), 1, tex, -1);
            s.leapRun += (float) at.distanceTo(s.lastLeap);
            s.lastLeap = at;
            while (s.leapRun > 0.22f && t < SPLIT) {
                s.leapRun -= 0.22f;
                SPARKS.add(new Spark(at.add(-f.x * 0.5, -f.y * 0.5 + 0.1, -f.z * 0.5), Vec3.ZERO, now, (int) (t / 40) % 5, 1 / 18f));
            }
            Vector3f c = rel(at, cam);
            glow.add(() -> SoftFx.billboard(out[0], m, c, camR, camU, 0.9f * grow, 0, 0xFFF0FA, 0.16f));
        }

        // The break: the prism flashes, five lines fan out, voxels fly
        if (t >= SPLIT) {
            double bt = t - SPLIT;
            Vector3f c = rel(s.p2, cam);
            if (bt < 140) {
                sprite(buffers, m, c, camR, camU, 1 / 14f, MeowArt.PRISM, 0);
                float a = (float) (1 - bt / 140);
                flash.add(() -> SoftFx.billboard(out[0], m, c, camR, camU, 1.1f, 0, 0xFFFFFF, 0.5f * a));
            }
            if (bt < 420) {
                float a = (float) (1 - bt / 420);
                glow.add(() -> SoftFx.billboard(out[0], m, c, camR, camU, 1.6f, 0, 0xF2DCFF, 0.22f * a));
            }
            if (!s.broke && t >= BREAK) {
                s.broke = true;
                for (int k = 0; k < 5; k++) {
                    Vector3f lane = s.lanes[k];
                    throwKit(BREAK_KIT, s.p2, new Vec3(lane.x, lane.y, lane.z), new Vec3(s.right.x, s.right.y, s.right.z), k, now, k * 4);
                }
            }
            // The five prism lines: out to 3.5 blocks in 80 ms, then going out from the root
            double len = 3.5 * Math.min(1, bt / 80), cutRoot = 3.5 * Math.max(0, (bt - 80) / 320);
            if (cutRoot < len) {
                for (int k = 0; k < 5; k++) {
                    Vector3f lane = s.lanes[k];
                    for (double d = cutRoot; d < len; d += 1 / 16.0) {
                        double fromHead = len - d;
                        int col = fromHead < 0.25 ? 0xFFFFFF : fromHead < 0.9 ? MeowArt.HUE_LIGHT[k] : MeowArt.HUE[k];
                        PixelCanvas.square(buffers, m, new Vector3f(c).add(new Vector3f(lane).mul((float) d)), camR, camU, 1 / 16f, col);
                    }
                }
            }
        }
    }

    /** The flying pose at {@code age} ms: tail swishing, paws paddling, an ear flicking every so often. */
    private static Matrix4f[] flyPose(Matrix4f[] base, double age) {
        Matrix4f[] p = base.clone();
        float a = (float) age;
        Matrix4f head = joint(0, 4, 1).rotateX(0.06f * (float) Math.sin(a / 140)).translate(0, -4, -1);
        set(p, 2, head);
        Matrix4f t1 = joint(0, 5, -8).rotateY(0.35f * (float) Math.sin(a / 170)).rotateX(0.25f * (float) Math.sin(a / 110)).translate(0, -5, 8);
        set(p, 7, t1);
        set(p, 8, new Matrix4f(t1).mul(joint(0, 6, -12).rotateX(0.45f * (float) Math.sin(a / 110 - 0.8)).translate(0, -6, 12)));
        float paddle = 0.4f * (float) Math.sin(a / 70);
        set(p, 5, joint(0, 0, 4).rotateX(paddle).translate(0, 0, -4));
        set(p, 6, joint(0, 0, -8).rotateX(-paddle).translate(0, 0, 8));
        double cyc = age % 900;
        float flick = cyc < 120 ? 0.45f * (float) Math.sin(cyc / 120 * Math.PI) : 0;
        // The ears ride the head
        set(p, 3, new Matrix4f(head).mul(joint(-2.5f, 8, 3).rotateZ(flick).translate(2.5f, -8, -3)));
        set(p, 4, new Matrix4f(head).mul(joint(2.5f, 8, 3).rotateZ(-flick * 0.4f).translate(-2.5f, -8, -3)));
        return p;
    }

    /** The big cat's leap: forepaws reaching, hind legs thrown back, the tail streaming out behind. */
    private static Matrix4f[] leapPose(Matrix4f[] base, double t) {
        Matrix4f[] p = base.clone();
        float k = (float) Math.min(1, (t - LEAP) / 60);
        Matrix4f t1 = joint(0, 5, -8).rotateX(-0.15f * k + 0.1f * (float) Math.sin(t / 60)).translate(0, -5, 8);
        set(p, 7, t1);
        set(p, 8, new Matrix4f(t1).mul(joint(0, 6, -12).rotateX(-0.9f * k).translate(0, -6, 12)));
        set(p, 5, joint(0, 0, 4).rotateX(-0.55f * k).translate(0, 0, -4));
        set(p, 6, joint(0, 0, -8).rotateX(-0.5f * k).translate(0, 0, 8));
        set(p, 3, joint(-2.5f, 8, 3).rotateX(-0.4f * k).translate(2.5f, -8, -3));
        set(p, 4, joint(2.5f, 8, 3).rotateX(-0.4f * k).translate(-2.5f, -8, -3));
        return p;
    }

    /** Squash after a bounce: flat for 60 ms, then overshooting tall, then settled by 220 ms. */
    private static float squash(double since) {
        if (since < 0 || since > 220) return 1;
        if (since < 60) return 1 - 0.3f * (float) (since / 60);
        double k = (since - 60) / 160;
        return 0.7f + 0.3f * (float) k + 0.18f * (float) Math.sin(k * Math.PI);
    }

    private static void drawCat(MultiBufferSource buffers, Matrix4f m, Vector3f at, Vector3f r, Vector3f u, Vector3f f, float sc,
            Matrix4f[] pose, float squash, int tex, int hue) {
        // The anchor (middle of the head) stands at the drawn point; squash about it, flat along up, wide across
        Matrix4f frame = FxMesh.frame(at, r, u, f, sc);
        float wide = 1 + (1 - squash) * 0.7f;
        frame.scale(wide, squash, wide).translate(-ANCHOR.x, -ANCHOR.y, -ANCHOR.z);
        int tint = hue >= 0 ? MeowArt.HUE_LIGHT[hue] : 0xFFFFFF;
        CAT_MESH.draw(buffers, tex, m, frame, pose, i -> true, tint, 255);
    }

    /**
     * The ribbon: every pixel faces the camera and the ribbon's width runs across its way on screen, so seen from
     * behind it is still one band. Rows from {@link #TONE}, the sheen from {@link #SHEEN}, the wave from {@link #WAVE},
     * the crumbling from {@link #PEEL}; a cat of the symphony drags three rows of its own hue.
     */
    private static void drawRibbon(MultiBufferSource buffers, Matrix4f m, Vec3 cam, Vector3f camR, Vector3f camU, Cat c, double now,
            List<Runnable> glow, VertexConsumer[] out) {
        List<Vec3> pts = c.ribbon;
        List<Float> tex = c.tex;
        if (pts.size() < 2 || c.gone && now - c.goneAt > 200) return;
        float headTex = com.stardew.craft.port.PortJava.getFirst(tex), tailTex = com.stardew.craft.port.PortJava.getLast(tex);
        if (headTex - tailTex < 0.05f) return;
        Vector3f q = new Vector3f(), T = new Vector3f(), R = new Vector3f(), U = new Vector3f(), V = new Vector3f();
        Vector3f prevR = null;
        int seg = 0;
        // Start behind the cat, so the ribbon comes from under its tail
        float s = headTex - 0.35f;
        double nextGlow = s;
        while (s > tailTex) {
            while (seg < pts.size() - 2 && s < tex.get(seg + 1)) seg++;
            Vec3 a = pts.get(seg), b = pts.get(seg + 1);
            float ta = tex.get(seg), tb = tex.get(seg + 1);
            float f = ta - tb < 1.0E-5f ? 0 : Math.max(0, Math.min(1, (ta - s) / (ta - tb)));
            double px = a.x + (b.x - a.x) * f, py = a.y + (b.y - a.y) * f, pz = a.z + (b.z - a.z) * f;
            // The helix: no sway at the cat, full a quarter of the way back
            {
                Vector3f tw = new Vector3f((float) (b.x - a.x), (float) (b.y - a.y), (float) (b.z - a.z));
                if (tw.lengthSquared() > 1e-10f) {
                    tw.normalize();
                    Vector3f sx = new Vector3f(tw).cross(0, 1, 0);
                    if (sx.lengthSquared() < 1e-4f) sx.set(camR);
                    sx.normalize();
                    Vector3f sy = new Vector3f(sx).cross(tw).normalize();
                    int[] w = SWAY[Math.floorMod((int) Math.floor(s / RIBBON_PX) / 3, SWAY.length)];
                    float amp = RIBBON_PX * Math.min(1, (headTex - s) / 0.9f);
                    px += (sx.x * w[0] + sy.x * w[1]) * amp;
                    py += (sx.y * w[0] + sy.y * w[1]) * amp;
                    pz += (sx.z * w[0] + sy.z * w[1]) * amp;
                }
            }
            V.set((float) (px - cam.x), (float) (py - cam.y), (float) (pz - cam.z));
            float dist = V.length();
            float pe = RIBBON_PX * Math.max(0.3f, Math.min(1, dist / 3.2f));
            int col = (int) Math.floor(s / RIBBON_PX);
            s -= pe;
            if (dist < 1.0f) continue;
            V.div(dist);
            T.set((float) (b.x - a.x), (float) (b.y - a.y), (float) (b.z - a.z));
            if (T.lengthSquared() < 1.0E-10f) continue;
            T.normalize();
            R.set(T).sub(new Vector3f(V).mul(T.dot(V)));
            float rl = R.length();
            if (rl < 0.12f) {
                R.set(prevR == null ? camR : prevR);
            } else {
                R.div(rl);
                if (prevR != null && rl < 0.3f) R.lerp(prevR, 1 - (rl - 0.12f) / 0.18f).normalize();
            }
            prevR = new Vector3f(R);
            V.cross(R, U).normalize();
            if (U.dot(camU) < 0) U.negate();
            float here = s + pe;
            float k = Math.min(1, (headTex - here) / RIBBON_FULL);
            float fade = Math.max(0, Math.max((k - 0.5f) / 0.5f, 1 - (here - tailTex) / 0.8f));
            float flat = Math.max(0, Math.min(1, (rl - 0.25f) / 0.35f));
            int wave = k < 0.08f ? 0 : Math.round(WAVE[Math.floorMod(col, WAVE.length)] * flat);
            int[] rows = rows(c.hue, k, col);
            float half = rows.length / 2f;
            float vx = (float) (px - cam.x), vy = (float) (py - cam.y), vz = (float) (pz - cam.z);
            // Seen end on (from behind), the ribbon thins to its two middle rows, so the helix reads as a clean ring of
            // prism dots rather than a heap of short bars
            boolean endOn = flat < 0.35f;
            for (int j = 0; j < rows.length; j++) {
                if (rows[j] < 0) continue;
                if (endOn && Math.abs(j - (rows.length - 1) / 2f) > 1) continue;
                float off = (half - j - 1 + wave) * pe + pe / 2;
                String peel = PEEL[Math.min(PEEL.length - 1, j * PEEL.length / rows.length)];
                float thr = (peel.charAt(Math.floorMod(col, peel.length())) - '0') / 10f;
                if (fade > thr) {
                    if (endOn) continue;
                    // Just gone: it drifts out sideways and back a few pixels, then it is gone
                    float over = (fade - thr) / 0.16f;
                    if (over < 1) {
                        float side = (1 + over * 3) * pe * (j < half ? 1 : -1), back = over * 3 * pe;
                        q.set(vx, vy, vz).add(U.x * (off + side) - R.x * back, U.y * (off + side) - R.y * back, U.z * (off + side) - R.z * back);
                        PixelCanvas.square(buffers, m, q, R, U, pe, rows[j]);
                    }
                    continue;
                }
                q.set(vx, vy, vz).add(U.x * off, U.y * off, U.z * off);
                PixelCanvas.square(buffers, m, q, R, U, pe * 1.08f, k < 0.025f ? 0xFFFFFF : rows[j]);
            }
            // Twinkles riding the ribbon from a quarter of the way, while it lasts
            if (c.hue < 0 && !endOn && k > 0.25f && k < 0.85f) {
                int at = Math.floorMod(col, 40);
                for (int[] st : RIBBON_STARS) {
                    if (st[0] != at) continue;
                    int frame = (int) ((now / 70 + st[0]) % 6);
                    Vector3f sp = new Vector3f(vx, vy, vz).add(U.x * st[1] * pe, U.y * st[1] * pe, U.z * st[1] * pe);
                    sprite(buffers, m, sp, camR, camU, pe * 0.8f, MeowArt.TWINKLE[frame], Math.floorMod(col / 40, 5));
                }
            }
            if (k < 0.6f && s + pe <= nextGlow) {
                nextGlow -= 0.6;
                Vector3f gp = new Vector3f(vx, vy, vz);
                int gc = c.hue >= 0 ? MeowArt.HUE_LIGHT[c.hue] : MeowArt.HUE_LIGHT[Math.floorMod(col / 10, 5)];
                float ga = 0.07f * (1 - k / 0.6f);
                glow.add(() -> SoftFx.billboard(out[0], m, gp, camR, camU, 0.4f, 0, gc, ga));
            }
        }
    }

    /** One column of the ribbon, top to bottom; -1 is a gap in the sheen. */
    private static int[] rows(int hue, float k, int col) {
        int ci = Math.floorMod(col, TONE[0].length());
        if (hue >= 0) {
            boolean light = TONE[hue].charAt(ci) == 'L';
            return new int[] {MeowArt.HUE_LIGHT[hue], light ? MeowArt.HUE_LIGHT[hue] : MeowArt.HUE[hue], deeper(MeowArt.HUE[hue])};
        }
        int[] rows = new int[6];
        rows[0] = k < 0.35f && SHEEN.charAt(ci) == '#' ? 0xFFFFFF : -1;
        for (int h = 0; h < 5; h++) rows[h + 1] = TONE[h].charAt(ci) == 'L' ? MeowArt.HUE_LIGHT[h] : MeowArt.HUE[h];
        return rows;
    }

    /** A step deeper of a hue, toward lilac shadow (not grey). */
    private static int deeper(int rgb) {
        int r = (rgb >> 16 & 255) * 82 / 100, g = (rgb >> 8 & 255) * 76 / 100, b = Math.min(255, (rgb & 255) * 92 / 100 + 10);
        return r << 16 | g << 8 | b;
    }

    /** The light round a full-spectrum cat turns slowly through the five hues. */
    private static int cycle(double age) {
        double p = age / 300.0;
        int i = (int) Math.floor(p) % 5;
        float t = (float) (p - Math.floor(p));
        int a = MeowArt.HUE_LIGHT[i], b = MeowArt.HUE_LIGHT[(i + 1) % 5];
        int r = (int) ((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t), g = (int) ((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t),
                bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return r << 16 | g << 8 | bl;
    }

    private static void sprite(MultiBufferSource buffers, Matrix4f m, Vector3f c, Vector3f r, Vector3f u, float p0, String[] g, int hue) {
        // Near the eye a sprite keeps about the size it has three blocks off, so it never fills the screen
        float p = p0 * Math.max(0.3f, Math.min(1, c.length() / 3f));
        Vector3f q = new Vector3f();
        int h = g.length;
        for (int y = 0; y < h; y++) {
            int w = g[y].length();
            for (int x = 0; x < w; x++) {
                char ch = g[y].charAt(x);
                if (ch == '.') continue;
                q.set(c).add(new Vector3f(r).mul((x + 0.5f - w / 2f) * p)).add(new Vector3f(u).mul((h / 2f - y - 0.5f) * p));
                PixelCanvas.square(buffers, m, q, r, u, p, MeowArt.col(ch, hue));
            }
        }
    }

    private static Matrix4f joint(float x, float y, float z) {
        return new Matrix4f().translate(x, y, z);
    }

    private static void set(Matrix4f[] p, int node, Matrix4f local) {
        int i = nodes == null ? -1 : nodes[node];
        if (i >= 0) p[i] = local;
    }

    /** The way to the right of {@code f}, level with the ground where it can be (the mesh's x runs mirrored, so with u = r × f the cat is drawn solid). */
    private static Vector3f side(Vector3f f) {
        Vector3f r = new Vector3f(f).cross(0, 1, 0);
        if (r.lengthSquared() < 1e-4f) r.set(1, 0, 0);
        return r.normalize();
    }

    private static Vec3 add(Vec3 o, Vector3f a, float ka, Vector3f b, float kb, Vector3f c, float kc) {
        return o.add(a.x * ka + b.x * kb + c.x * kc, a.y * ka + b.y * kb + c.y * kc, a.z * ka + b.z * kb + c.z * kc);
    }

    private static void sound(Vec3 at, SoundEvent ev, float vol, float pitch) {
        var level = Minecraft.getInstance().level;
        if (level != null) level.playLocalSound(at.x, at.y, at.z, ev, SoundSource.PLAYERS, vol, pitch, false);
    }

    private static void batch(MultiBufferSource.BufferSource buffers, SoftFx.Sprite sprite, List<Runnable> draws, VertexConsumer[] out) {
        if (draws.isEmpty()) return;
        out[0] = buffers.getBuffer(sprite.add());
        for (Runnable r : draws) r.run();
        buffers.endBatch(sprite.add());
    }

    private static Vector3f rel(Vec3 p, Vec3 cam) {
        return new Vector3f((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z));
    }
}
