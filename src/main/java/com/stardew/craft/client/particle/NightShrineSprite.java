package com.stardew.craft.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** Native-pixel billboards from the three LooseSprites/Cursors strips in EvilShrineRight. */
public final class NightShrineSprite extends TextureSheetParticle {
    public enum Kind { FLAME, SMOKE, BAT, DOVE, SPARK }
    private final Kind kind;
    private final SpriteSet sprites;
    private final float spin;

    public NightShrineSprite(ClientLevel level, double x, double y, double z, double vx, double vy, double vz,
                             SpriteSet sprites, Kind kind) {
        super(level, x, y, z);
        this.kind = kind;
        this.sprites = sprites;
        xd = vx;
        yd = vy;
        zd = vz;
        hasPhysics = false;
        friction = 1;
        spin = (random.nextInt(11) - 5) * (float)Math.PI / 256 * 3;
        setSprite(sprites.get(0, 1));
        switch (kind) {
            case SPARK -> { lifetime = 8; quadSize = .125F; }
            case FLAME -> { lifetime = Integer.MAX_VALUE; quadSize = .25F; }
            case DOVE -> { lifetime = 55; quadSize = .75F; }
            case BAT -> { lifetime = 65; quadSize = .40625F; }
            case SMOKE -> {
                lifetime = 125;
                quadSize = .234375F;
                setColor(72 / 255F, 61 / 255F, 139 / 255F);
                setAlpha(.75F);
            }
        }
    }

    @Override public void tick() {
        super.tick();
        if (kind == Kind.SPARK) {
            quadSize += .03125F;
            xd -= .014;
        } else if (kind == Kind.SMOKE) {
            xd -= .018 / 64;
            oRoll = roll;
            roll += spin;
            setAlpha(Math.max(0, .75F - age * .006F));
            quadSize = (3 + age * .03F) * 10 / 128;
        } else if (kind == Kind.DOVE) {
            setSprite(sprites.get((age / 2) % 6,5));
        } else {
            int frames = kind == Kind.FLAME ? 7 : 4;
            setSprite(sprites.get(age % frames, frames - 1));
        }
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
}
