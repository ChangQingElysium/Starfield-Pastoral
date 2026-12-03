package com.stardew.craft.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

/** Utility.addSmokePuff advances its sprite at 60 frames per second on a 64-pixel tile. */
public final class CoveSmokePuff extends TextureSheetParticle {
    private final double originX;
    private final double originY;
    private final float spinPerFrame;

    public CoveSmokePuff(ClientLevel level, double x, double y, double z, SpriteSet sprites) {
        super(level, x, y, z);
        originX = x;
        originY = y;
        spinPerFrame = (random.nextInt(11) - 5) * (float) Math.PI / 256;
        lifetime = 125;
        hasPhysics = false;
        setColor(.5F, .5F, .5F);
        setAlpha(.75F);
        pickSprite(sprites);
    }

    @Override public void tick() {
        xo = x;
        yo = y;
        zo = z;
        oRoll = roll;
        if (++age >= lifetime) {
            remove();
            return;
        }
        int frames = age * 3;
        setPos(originX + .002 * frames * (frames - 1) / 128, originY + frames * .5 / 64, z);
        roll = frames * spinPerFrame;
        setAlpha(.75F - frames * .002F);
    }

    @Override public float getQuadSize(float partialTick) {
        return (2 + (age + partialTick) * .06F) * 10 / 128;
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
}
