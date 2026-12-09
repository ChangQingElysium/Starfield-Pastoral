package com.stardew.craft.client.weapon.firstperson;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Keyframed first-person blade motion. Keys live in hand-camera space (+x right, +y up,
 * -z forward, in blocks) and place the palm, an aim point for the blade and the direction
 * its edge faces. The forearm and wrist follow from those three, so a key reads as where
 * the hand and blade are on screen rather than as joint angles.
 */
public final class BladeMotion {
    public record Pose(Vector3f palm, Vector3f aim, Vector3f edge) {
        public Pose lerp(Pose to, float f) {
            return new Pose(new Vector3f(palm).lerp(to.palm, f), new Vector3f(aim).lerp(to.aim, f),
                    new Vector3f(edge).lerp(to.edge, f));
        }
    }

    /** One channel of three values through the keys: non-uniform Catmull-Rom, eased at both ends. */
    static final class Track {
        private final float[] times;
        private final float[][] values;
        private final float[][] slopes;

        Track(float[] times, float[][] values) {
            this.times = times;
            this.values = values;
            slopes = new float[times.length][3];
            for (int i = 1; i < times.length - 1; i++) {
                float span = times[i + 1] - times[i - 1];
                for (int c = 0; c < 3; c++) slopes[i][c] = (values[i + 1][c] - values[i - 1][c]) / span;
            }
        }

        Vector3f sample(float t) {
            if (t <= times[0]) return vec(values[0]);
            int last = times.length - 1;
            if (t >= times[last]) return vec(values[last]);
            int i = 1;
            while (t > times[i]) i++;
            float h = times[i] - times[i - 1], s = (t - times[i - 1]) / h, s2 = s * s, s3 = s2 * s;
            float a = 2 * s3 - 3 * s2 + 1, b = (s3 - 2 * s2 + s) * h, c = -2 * s3 + 3 * s2, d = (s3 - s2) * h;
            float[] p = values[i - 1], q = values[i], m = slopes[i - 1], n = slopes[i];
            return new Vector3f(a * p[0] + b * m[0] + c * q[0] + d * n[0],
                    a * p[1] + b * m[1] + c * q[1] + d * n[1],
                    a * p[2] + b * m[2] + c * q[2] + d * n[2]);
        }
    }

    /**
     * The trail one cut leaves; widths in blocks, times in milliseconds. {@code style} picks the
     * painter: "lava" (the katana's crescent, the default), "steel" (the knife's light-only
     * crescent), "needle" (a thrust's spear of light and its puncture star), "bone" (the femur's fan),
     * "fang" (the dragontooth cutlass's fanged band), "breath" (its thrust, drawn in the world), "frost"
     * (the yeti tooth's faceted ice band), "bite" (the shiv's fang thrust and bite) or "claw" (its rake).
     * {@code tear}, when given, is the way a bite tears on screen, x right and y down. "galaxy" (the galaxy
     * sword's rift of night sky) also reads {@code tracks}, the dashed orbits inside it, and {@code meteors},
     * the short streaks that cross it.
     */
    public record SlashStyle(String style, float width, int seed, float life, float peak, float linger, int embers,
            @Nullable float[] tear, int tracks, int meteors) {
        /** The infinity blade's cut: the galaxy rift in the void palette, with a gold glint. */
        public boolean infinity() {
            return "infinity".equals(style);
        }

        /** The infinity blade's skill cut: space torn open along the edge, closing to a gold seam. */
        public boolean torn() {
            return "tear".equals(style);
        }

        public boolean galaxy() {
            return "galaxy".equals(style);
        }

        public boolean starneedle() {
            return "starneedle".equals(style);
        }

        public boolean starline() {
            return "starline".equals(style);
        }

        public boolean seam() {
            return "seam".equals(style);
        }

        public boolean seamneedle() {
            return "seamneedle".equals(style);
        }

        public boolean bite() {
            return "bite".equals(style);
        }

        public boolean claw() {
            return "claw".equals(style);
        }

        public boolean needle() {
            return "needle".equals(style);
        }

        public boolean steel() {
            return "steel".equals(style);
        }

        public boolean bone() {
            return "bone".equals(style);
        }

        public boolean fang() {
            return "fang".equals(style);
        }

        public boolean frost() {
            return "frost".equals(style);
        }

        /** The cutlass thrust's breath, laid in the world by {@code BreathRibbon} instead of the hand. */
        public boolean breath() {
            return "breath".equals(style);
        }
    }

    /**
     * One blow of a clip that lands several, each with its own contact, cut, hit-stop and trail;
     * {@code mark} names what it carves into the target, or is empty.
     */
    public record Strike(float contact, float cutStart, float cutEnd, float hitStop, @Nullable SlashStyle slash,
                         String mark) {}

    /**
     * {@code slash} is null for a clip that cuts nothing, such as a skill's ignition. A clip with
     * {@code strikes} lands each of them; its own contact, cut and trail are the first strike's.
     */
    public record Clip(String name, float length, float contact, float cutStart, float cutEnd,
                       float hitStop, float critHitStop, @Nullable SlashStyle slash,
                       Track palm, Track aim, Track edge, List<Strike> strikes) {
        public Pose sample(float t) {
            return new Pose(palm.sample(t), aim.sample(t), edge.sample(t));
        }

        /** The same motion seen as a single strike, for building that strike's trail. */
        public Clip strike(Strike strike) {
            return new Clip(name, length, strike.contact(), strike.cutStart(), strike.cutEnd(), strike.hitStop(),
                    strike.hitStop(), strike.slash(), palm, aim, edge, List.of());
        }
    }

    public final Vector3f shoulder;
    public final float armLength;
    public final float itemScale;
    /** Where the fist closes on the sprite, as a fraction from pommel to tip. */
    public final float grip;
    public final Pose rest;
    public final float comboResetMs;
    public final float blendMs;
    public final List<Clip> clips;
    private final Map<String, Clip> skills;

    private BladeMotion(Vector3f shoulder, float armLength, float itemScale, float grip, Pose rest,
                        float comboResetMs, float blendMs, List<Clip> clips, Map<String, Clip> skills) {
        this.shoulder = shoulder;
        this.armLength = armLength;
        this.itemScale = itemScale;
        this.grip = grip;
        this.rest = rest;
        this.comboResetMs = comboResetMs;
        this.blendMs = blendMs;
        this.clips = List.copyOf(clips);
        this.skills = Map.copyOf(skills);
    }

    /** The first-person clip for a skill, or null to keep the hand at rest while it runs. */
    @Nullable
    public Clip skill(String name) {
        return skills.get(name);
    }

    public static BladeMotion parse(JsonObject json) {
        JsonObject rig = json.getAsJsonObject("rig");
        JsonObject rest = json.getAsJsonObject("rest");
        List<Clip> clips = new ArrayList<>();
        for (var element : json.getAsJsonArray("clips")) clips.add(clip(element.getAsJsonObject()));
        if (clips.isEmpty()) throw new IllegalArgumentException("No clips");
        Map<String, Clip> skills = new HashMap<>();
        if (json.has("skills")) {
            for (var element : json.getAsJsonArray("skills")) {
                Clip clip = clip(element.getAsJsonObject());
                skills.put(clip.name(), clip);
            }
        }
        Pose restPose = new Pose(vec(floats(rest.getAsJsonArray("palm"))), vec(floats(rest.getAsJsonArray("tip"))),
                vec(floats(rest.getAsJsonArray("edge"))));
        return new BladeMotion(vec(floats(rig.getAsJsonArray("shoulder"))), rig.get("arm_length").getAsFloat(),
                rig.get("item_scale").getAsFloat(), rig.has("grip") ? rig.get("grip").getAsFloat() : 0.22f, restPose, json.get("combo_reset_ms").getAsFloat(),
                json.get("blend_ms").getAsFloat(), clips, skills);
    }

    private static Clip clip(JsonObject clip) {
        JsonArray keys = clip.getAsJsonArray("keys");
        float[] times = new float[keys.size()];
        float[][] palm = new float[keys.size()][], aim = new float[keys.size()][], edge = new float[keys.size()][];
        for (int i = 0; i < keys.size(); i++) {
            JsonObject key = keys.get(i).getAsJsonObject();
            times[i] = key.get("t").getAsFloat();
            if (i > 0 && times[i] <= times[i - 1]) {
                throw new IllegalArgumentException("Keys must be in increasing time: " + clip.get("name"));
            }
            palm[i] = floats(key.getAsJsonArray("palm"));
            aim[i] = floats(key.getAsJsonArray("tip"));
            edge[i] = floats(key.getAsJsonArray("edge"));
        }
        List<Strike> strikes = new ArrayList<>();
        if (clip.has("strikes")) {
            for (var element : clip.getAsJsonArray("strikes")) {
                JsonObject strike = element.getAsJsonObject();
                JsonArray cut = strike.getAsJsonArray("cut");
                strikes.add(new Strike(strike.get("contact").getAsFloat(), cut.get(0).getAsFloat(),
                        cut.get(1).getAsFloat(), strike.has("hitstop") ? strike.get("hitstop").getAsFloat() : 0,
                        style(strike), strike.has("mark") ? strike.get("mark").getAsString() : ""));
            }
        }
        Strike first = strikes.isEmpty() ? null : strikes.getFirst();
        JsonArray cut = clip.has("cut") ? clip.getAsJsonArray("cut") : null;
        JsonArray stop = clip.has("hitstop") ? clip.getAsJsonArray("hitstop") : null;
        float contact = clip.has("contact") ? clip.get("contact").getAsFloat() : first != null ? first.contact() : 0;
        float cutStart = cut != null ? cut.get(0).getAsFloat() : first != null ? first.cutStart() : contact;
        float cutEnd = cut != null ? cut.get(1).getAsFloat() : first != null ? first.cutEnd() : contact;
        float hitStop = stop != null ? stop.get(0).getAsFloat() : first != null ? first.hitStop() : 0;
        float critStop = stop != null ? stop.get(1).getAsFloat() : first != null ? first.hitStop() : 0;
        return new Clip(clip.get("name").getAsString(), clip.get("length").getAsFloat(), contact, cutStart, cutEnd,
                hitStop, critStop, first != null ? first.slash() : style(clip),
                new Track(times, palm), new Track(times, aim), new Track(times, edge), List.copyOf(strikes));
    }

    /** The trail of a clip or strike; a needle needs no crescent fields, the others default to a plain cut. */
    @Nullable
    private static SlashStyle style(JsonObject owner) {
        if (!owner.has("slash")) return null;
        JsonObject slash = owner.getAsJsonObject("slash");
        return new SlashStyle(slash.has("style") ? slash.get("style").getAsString() : "lava",
                slash.has("width") ? slash.get("width").getAsFloat() : 0.4f,
                slash.has("seed") ? slash.get("seed").getAsInt() : 1,
                slash.has("life") ? slash.get("life").getAsFloat() : 1,
                slash.has("peak") ? slash.get("peak").getAsFloat() : 0,
                slash.has("linger") ? slash.get("linger").getAsFloat() : 0,
                slash.has("embers") ? slash.get("embers").getAsInt() : 0,
                slash.has("tear") ? new float[] {slash.getAsJsonArray("tear").get(0).getAsFloat(),
                        slash.getAsJsonArray("tear").get(1).getAsFloat()} : null,
                slash.has("tracks") ? slash.get("tracks").getAsInt() : 2,
                slash.has("meteors") ? slash.get("meteors").getAsInt() : 1);
    }

    private static float[] floats(JsonArray array) {
        if (array.size() != 3) throw new IllegalArgumentException("Expected three values");
        return new float[]{array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat()};
    }

    private static Vector3f vec(float[] v) {
        return new Vector3f(v[0], v[1], v[2]);
    }
}
