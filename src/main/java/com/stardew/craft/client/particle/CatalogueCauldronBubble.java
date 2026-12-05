package com.stardew.craft.client.particle;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

public final class CatalogueCauldronBubble extends TextureSheetParticle {
    private final float spin;
    private final float fade;

    public CatalogueCauldronBubble(ClientLevel level, double x, double y, double z, double speed, SpriteSet sprites) {
        super(level, x, y, z);
        pickSprite(sprites);
        hasPhysics = false;
        setColor(0.57F, 1, 0.18F);
        alpha = 0.75F;
        // Three original animation frames per game tick, 64 source pixels per tile.
        yd = speed * 3 / 64;
        spin = (float) ((random.nextInt(11) - 5) * 3 * Math.PI / 256);
        // Keep the liquid visible when several camera-facing sprites overlap.
        fade = (float) (0.009 + speed / 55);
        lifetime = (int) Math.ceil(alpha / fade);
        quadSize = 0.085F;
    }

    @Override public void tick() {
        if (++age >= lifetime) {
            remove();
            return;
        }
        xo = x;
        yo = y;
        zo = z;
        oRoll = roll;
        roll += spin;
        move(0, yd, 0);
        alpha -= fade;
        quadSize += 0.00085F;
    }

    @Override public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }
}
