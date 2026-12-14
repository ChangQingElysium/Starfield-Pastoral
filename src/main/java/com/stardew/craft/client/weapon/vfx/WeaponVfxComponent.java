package com.stardew.craft.client.weapon.vfx;

/**
 * Shared weapon effect shapes. Each atlas stores frames left to right: the top half is the
 * additive glow with the element ramp baked in, the bottom half the dark backing.
 * Sizes are in effect pixels and must match scripts/generate_weapon_vfx_atlases.py.
 */
public enum WeaponVfxComponent {
    /** Crescent ribbon; u runs from the swing start to its leading end, v from the blade edge inward. */
    ARC("arc", 48, 12, 4),
    /** Tapered spear; u runs from hilt to tip, v across the beam. */
    THRUST("thrust", 32, 8, 4),
    /** Ground shock front; u across the fan angle, v from the outer radius inward. */
    FAN("fan", 64, 16, 4),
    /** Expanding ring band; u wraps around, v from the outer radius inward. */
    RING("ring", 64, 8, 4),
    /** Four-point flash. */
    STAR("star", 16, 16, 4),
    /** Velocity-stretched spark; u runs from tail to head. */
    SPARK("spark", 8, 2, 3),
    /** Top-down ground crack decal. */
    CRACK("crack", 32, 32, 4),
    /** Small sprites: ember, chip, dust and glint, three frames each. */
    MOTE("mote", 4, 4, 12);

    public static final float EFFECT_PIXELS_PER_BLOCK = 16.0F;

    private final String id;
    private final int frameWidth;
    private final int frameHeight;
    private final int frames;

    WeaponVfxComponent(String id, int frameWidth, int frameHeight, int frames) {
        this.id = id;
        this.frameWidth = frameWidth;
        this.frameHeight = frameHeight;
        this.frames = frames;
    }

    public String id() { return id; }
    public int frameWidth() { return frameWidth; }
    public int frameHeight() { return frameHeight; }
    public int frames() { return frames; }
    public int atlasWidth() { return frameWidth * frames; }
    public int atlasHeight() { return frameHeight * 2; }

    /** Atlas rectangle of one frame; the backing row sits directly below the glow row. */
    public Uv uv(int frame, boolean backing) {
        int f = Math.max(0, Math.min(frames - 1, frame));
        float u0 = f / (float) frames;
        float u1 = (f + 1) / (float) frames;
        return backing ? new Uv(u0, 0.5F, u1, 1.0F) : new Uv(u0, 0.0F, u1, 0.5F);
    }

    public record Uv(float u0, float v0, float u1, float v1) {
        public float u(float t) { return u0 + (u1 - u0) * t; }
        public float v(float t) { return v0 + (v1 - v0) * t; }
    }

    /** Kinds packed into {@link #MOTE}; frame = kind * 3 + age step. */
    public enum Mote {
        EMBER, CHIP, DUST, GLINT;

        public int frame(int ageStep) {
            return ordinal() * 3 + Math.max(0, Math.min(2, ageStep));
        }
    }
}
